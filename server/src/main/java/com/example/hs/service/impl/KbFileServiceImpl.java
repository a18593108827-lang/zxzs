package com.example.hs.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.ResultCode;
import com.example.hs.config.KbProperties;
import com.example.hs.entity.KbDataset;
import com.example.hs.entity.KbFile;
import com.example.hs.exception.BusinessException;
import com.example.hs.repository.KbDatasetMapper;
import com.example.hs.repository.KbFileMapper;
import com.example.hs.service.EmbeddingService;
import com.example.hs.service.KbFileService;
import com.example.hs.service.MilvusService;
import com.example.hs.service.MinioStorageService;
import com.example.hs.util.PdfTextExtractor;
import com.example.hs.util.TextSplitter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 知识库文件服务实现类
 * 负责处理文件的上传、解析、向量化存储及删除等操作
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KbFileServiceImpl implements KbFileService {

    /**
     * 向量嵌入批处理大小
     */
    private static final int EMBEDDING_BATCH = 16;

    private final KbFileMapper kbFileMapper;
    private final KbDatasetMapper kbDatasetMapper;
    private final MinioStorageService minioStorageService;
    private final EmbeddingService embeddingService;
    private final MilvusService milvusService;
    private final KbProperties kbProperties;

    /**
     * 上传文件到知识库
     *
     * @param datasetId 数据集ID
     * @param file      上传的文件
     * @return 保存后的文件实体
     */
    @Override
    public KbFile upload(Long datasetId, MultipartFile file) {
        // 获取当前用户ID并验证数据集权限
        Long userId = currentUserId();
        KbDataset dataset = loadDataset(datasetId, userId);

        // 校验文件是否为空
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件不能为空");
        }
        
        // 获取原始文件名并进行类型校验
        String originalName = file.getOriginalFilename() == null ? "unknown" : file.getOriginalFilename();
        if (!PdfTextExtractor.isSupported(originalName)) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "不支持的文件类型，仅支持: " + String.join(", ", PdfTextExtractor.SUPPORTED_EXTENSIONS));
        }

        // 构建MinIO对象存储键并上传文件
        String objectKey = buildObjectKey(userId, datasetId, originalName);
        try (InputStream in = file.getInputStream()) {
            minioStorageService.upload(objectKey, in, file.getSize(), file.getContentType());
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "文件上传失败: " + e.getMessage());
        }

        // 创建文件记录并插入数据库，初始状态为处理中
        KbFile kbFile = new KbFile();
        kbFile.setDatasetId(dataset.getId());
        kbFile.setUserId(userId);
        kbFile.setFilename(originalName);
        kbFile.setObjectKey(objectKey);
        kbFile.setMime(file.getContentType());
        kbFile.setSize(file.getSize());
        kbFile.setChunkCount(0);
        kbFile.setStatus("PROCESSING");
        kbFileMapper.insert(kbFile);

        // 异步或同步处理文件内容（解析、分块、向量化）
        try {
            processFile(kbFile);
        } catch (Exception e) {
            log.error("文件处理失败", e);
            // 处理失败时更新状态和错误信息
            kbFile.setStatus("FAILED");
            kbFile.setErrorMsg(truncate(e.getMessage(), 1000));
            kbFileMapper.updateById(kbFile);
            return kbFile;
        }
        return kbFile;
    }

    /**
     * 处理文件：提取文本、分块、生成向量并存储到Milvus
     *
     * @param kbFile 文件实体
     * @throws Exception 处理过程中的异常
     */
    private void processFile(KbFile kbFile) throws Exception {
        // 从MinIO下载文件并提取文本内容
        String text;
        try (InputStream in = minioStorageService.download(kbFile.getObjectKey())) {
            text = PdfTextExtractor.extract(in);
        }
        
        // 对文本进行分块处理
        List<String> chunks = TextSplitter.split(text,
                kbProperties.getChunkSize(),
                kbProperties.getChunkOverlap());
        
        // 如果没有分块内容，直接标记为就绪
        if (chunks.isEmpty()) {
            kbFile.setChunkCount(0);
            kbFile.setStatus("READY");
            kbFileMapper.updateById(kbFile);
            return;
        }
        
        // 分批生成向量并存入Milvus
        for (int i = 0; i < chunks.size(); i += EMBEDDING_BATCH) {
            List<String> batch = chunks.subList(i, Math.min(chunks.size(), i + EMBEDDING_BATCH));
            List<float[]> vectors = embeddingService.embed(batch);
            milvusService.insert(kbFile.getDatasetId(), kbFile.getId(), new ArrayList<>(batch), vectors);
        }
        
        // 更新文件状态为就绪，记录分块数量
        kbFile.setChunkCount(chunks.size());
        kbFile.setStatus("READY");
        kbFile.setErrorMsg(null);
        kbFileMapper.updateById(kbFile);
    }

    /**
     * 删除文件及其关联的向量数据
     *
     * @param id 文件ID
     */
    @Override
    public void delete(Long id) {
        Long userId = currentUserId();
        KbFile kbFile = kbFileMapper.selectById(id);
        
        // 校验文件是否存在及权限
        if (kbFile == null || !kbFile.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文件不存在");
        }
        
        // 删除Milvus中的向量数据
        milvusService.deleteByFile(id);
        // 删除MinIO中的文件对象
        minioStorageService.remove(kbFile.getObjectKey());
        // 删除数据库记录
        kbFileMapper.deleteById(id);
    }

    /**
     * 根据数据集ID列出所有文件
     *
     * @param datasetId 数据集ID
     * @return 文件列表
     */
    @Override
    public List<KbFile> listByDataset(Long datasetId) {
        Long userId = currentUserId();
        // 验证数据集权限
        loadDataset(datasetId, userId);
        // 查询该数据集下的所有文件，按ID倒序排列
        return kbFileMapper.selectList(Wrappers.<KbFile>lambdaQuery()
                .eq(KbFile::getDatasetId, datasetId)
                .orderByDesc(KbFile::getId));
    }

    /**
     * 获取当前登录用户ID
     *
     * @return 用户ID
     */
    private Long currentUserId() {
        return Long.parseLong(StpUtil.getLoginId().toString());
    }

    /**
     * 加载数据集并校验用户权限
     *
     * @param id     数据集ID
     * @param userId 用户ID
     * @return 数据集实体
     */
    private KbDataset loadDataset(Long id, Long userId) {
        KbDataset dataset = kbDatasetMapper.selectById(id);
        if (dataset == null || !dataset.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "知识库不存在");
        }
        return dataset;
    }

    /**
     * 构建MinIO存储对象键
     * 格式: kb/{userId}/{datasetId}/{date}/{uuid}{ext}
     *
     * @param userId   用户ID
     * @param datasetId 数据集ID
     * @param filename 原始文件名
     * @return 对象键
     */
    private String buildObjectKey(Long userId, Long datasetId, String filename) {
        String date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String ext = "";
        int dot = filename.lastIndexOf('.');
        if (dot >= 0) {
            ext = filename.substring(dot);
        }
        return String.format("kb/%d/%d/%s/%s%s", userId, datasetId, date, UUID.randomUUID().toString().replace("-", ""), ext);
    }

    /**
     * 截断字符串
     *
     * @param s   原始字符串
     * @param max 最大长度
     * @return 截断后的字符串
     */
    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
