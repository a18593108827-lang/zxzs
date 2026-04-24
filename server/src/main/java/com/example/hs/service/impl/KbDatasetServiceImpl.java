package com.example.hs.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.ResultCode;
import com.example.hs.dto.request.CreateDatasetRequest;
import com.example.hs.dto.request.UpdateDatasetRequest;
import com.example.hs.dto.response.DatasetPickVO;
import com.example.hs.entity.KbDataset;
import com.example.hs.entity.KbFile;
import com.example.hs.entity.KbFolder;
import com.example.hs.exception.BusinessException;
import com.example.hs.repository.KbDatasetMapper;
import com.example.hs.repository.KbFileMapper;
import com.example.hs.repository.KbFolderMapper;
import com.example.hs.service.KbDatasetService;
import com.example.hs.service.MilvusService;
import com.example.hs.service.MinioStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 知识库数据集服务实现类
 */
@Service
@RequiredArgsConstructor
public class KbDatasetServiceImpl implements KbDatasetService {

    private final KbDatasetMapper kbDatasetMapper;
    private final KbFolderMapper kbFolderMapper;
    private final KbFileMapper kbFileMapper;
    private final MinioStorageService minioStorageService;
    private final MilvusService milvusService;

    /**
     * 创建新的知识库数据集
     *
     * @param request 创建请求参数
     * @return 创建后的数据集实体
     */
    @Override
    public KbDataset create(CreateDatasetRequest request) {
        Long userId = currentUserId();
        // 校验文件夹是否存在且属于当前用户
        checkFolder(userId, request.getFolderId());
        // 校验同一文件夹下名称是否重复
        checkNameDuplicated(userId, request.getFolderId(), request.getName(), null);
        
        KbDataset dataset = new KbDataset();
        dataset.setFolderId(request.getFolderId());
        dataset.setName(request.getName());
        dataset.setDescription(request.getDescription());
        dataset.setUserId(userId);
        kbDatasetMapper.insert(dataset);
        return dataset;
    }

    /**
     * 更新知识库数据集信息
     *
     * @param id      数据集ID
     * @param request 更新请求参数
     * @return 更新后的数据集实体
     */
    @Override
    public KbDataset update(Long id, UpdateDatasetRequest request) {
        Long userId = currentUserId();
        // 加载并校验数据集所有权
        KbDataset dataset = loadOwn(id, userId);
        // 校验同一文件夹下名称是否重复（排除自身）
        checkNameDuplicated(userId, dataset.getFolderId(), request.getName(), id);
        
        dataset.setName(request.getName());
        dataset.setDescription(request.getDescription());
        kbDatasetMapper.updateById(dataset);
        return dataset;
    }

    /**
     * 删除知识库数据集及其关联文件
     *
     * @param id 数据集ID
     */
    @Override
    @Transactional
    public void delete(Long id) {
        Long userId = currentUserId();
        // 加载并校验数据集所有权
        KbDataset dataset = loadOwn(id, userId);
        
        // 查询该数据集下的所有文件
        List<KbFile> files = kbFileMapper.selectList(Wrappers.<KbFile>lambdaQuery()
                .eq(KbFile::getDatasetId, id));
        
        // 删除MinIO中的对象存储文件和数据库记录
        for (KbFile f : files) {
            minioStorageService.remove(f.getObjectKey());
            kbFileMapper.deleteById(f.getId());
        }
        
        // 删除Milvus向量数据
        milvusService.deleteByDataset(id);
        // 删除数据集记录
        kbDatasetMapper.deleteById(dataset.getId());
    }

    /**
     * 获取单个知识库数据集详情
     *
     * @param id 数据集ID
     * @return 数据集实体
     */
    @Override
    public KbDataset get(Long id) {
        return loadOwn(id, currentUserId());
    }

    /**
     * 根据文件夹ID列出知识库数据集
     *
     * @param folderId 文件夹ID，若为null则默认为0
     * @return 数据集列表
     */
    @Override
    public List<DatasetPickVO> listMine(String keyword) {
        Long userId = currentUserId();
        List<KbDataset> datasets = kbDatasetMapper.selectList(Wrappers.<KbDataset>lambdaQuery()
                .eq(KbDataset::getUserId, userId)
                .like(keyword != null && !keyword.isBlank(), KbDataset::getName, keyword)
                .orderByDesc(KbDataset::getId));
        if (datasets.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> folderIds = new HashSet<>();
        List<Long> datasetIds = new ArrayList<>();
        for (KbDataset d : datasets) {
            if (d.getFolderId() != null) {
                folderIds.add(d.getFolderId());
            }
            datasetIds.add(d.getId());
        }
        Map<Long, KbFolder> allFolderMap = new HashMap<>();
        List<KbFolder> userFolders = kbFolderMapper.selectList(Wrappers.<KbFolder>lambdaQuery()
                .eq(KbFolder::getUserId, userId));
        for (KbFolder f : userFolders) {
            allFolderMap.put(f.getId(), f);
        }
        Map<Long, String> folderPathMap = new HashMap<>();
        for (Long fid : folderIds) {
            folderPathMap.put(fid, buildFolderPath(fid, allFolderMap));
        }
        Map<Long, Long> fileCountMap = new HashMap<>();
        List<KbFile> files = kbFileMapper.selectList(Wrappers.<KbFile>lambdaQuery()
                .select(KbFile::getId, KbFile::getDatasetId)
                .in(KbFile::getDatasetId, datasetIds));
        for (KbFile f : files) {
            fileCountMap.merge(f.getDatasetId(), 1L, Long::sum);
        }
        List<DatasetPickVO> list = new ArrayList<>(datasets.size());
        for (KbDataset d : datasets) {
            DatasetPickVO vo = new DatasetPickVO();
            vo.setId(d.getId());
            vo.setName(d.getName());
            vo.setDescription(d.getDescription());
            vo.setFolderId(d.getFolderId());
            vo.setFolderName(folderPathMap.getOrDefault(d.getFolderId(), ""));
            vo.setFileCount(fileCountMap.getOrDefault(d.getId(), 0L));
            list.add(vo);
        }
        return list;
    }

    @Override
    public List<Long> validateOwnership(List<Long> datasetIds) {
        if (datasetIds == null || datasetIds.isEmpty()) {
            return Collections.emptyList();
        }
        Long userId = currentUserId();
        List<KbDataset> rows = kbDatasetMapper.selectList(Wrappers.<KbDataset>lambdaQuery()
                .select(KbDataset::getId)
                .eq(KbDataset::getUserId, userId)
                .in(KbDataset::getId, datasetIds));
        List<Long> valid = new ArrayList<>(rows.size());
        for (KbDataset d : rows) {
            valid.add(d.getId());
        }
        return valid;
    }

    @Override
    public List<KbDataset> listByFolder(Long folderId) {
        Long userId = currentUserId();
        Long fid = folderId == null ? 0L : folderId;
        return kbDatasetMapper.selectList(Wrappers.<KbDataset>lambdaQuery()
                .eq(KbDataset::getUserId, userId)
                .eq(KbDataset::getFolderId, fid)
                .orderByDesc(KbDataset::getId));
    }

    /**
     * 构建文件夹完整路径，如 "一年级 / 上册"
     */
    private String buildFolderPath(Long folderId, Map<Long, KbFolder> folderMap) {
        List<String> names = new ArrayList<>();
        Long cur = folderId;
        Set<Long> visited = new HashSet<>();
        while (cur != null && cur > 0 && visited.add(cur)) {
            KbFolder f = folderMap.get(cur);
            if (f == null) {
                break;
            }
            names.add(0, f.getName());
            cur = f.getParentId();
        }
        return String.join(" / ", names);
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
     * 加载数据集并校验所有权
     *
     * @param id     数据集ID
     * @param userId 用户ID
     * @return 数据集实体
     * @throws BusinessException 当数据集不存在或不属于当前用户时抛出
     */
    private KbDataset loadOwn(Long id, Long userId) {
        KbDataset dataset = kbDatasetMapper.selectById(id);
        if (dataset == null || !dataset.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "知识库不存在");
        }
        return dataset;
    }

    /**
     * 校验文件夹是否存在且属于当前用户
     *
     * @param userId   用户ID
     * @param folderId 文件夹ID
     * @throws BusinessException 当文件夹ID为空、文件夹不存在或不属于当前用户时抛出
     */
    private void checkFolder(Long userId, Long folderId) {
        if (folderId == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "所属文件夹不能为空");
        }
        KbFolder folder = kbFolderMapper.selectById(folderId);
        if (folder == null || !folder.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "所属文件夹不存在");
        }
    }

    /**
     * 校验同一文件夹下数据集名称是否重复
     *
     * @param userId    用户ID
     * @param folderId  文件夹ID
     * @param name      数据集名称
     * @param excludeId 需要排除的数据集ID（用于更新场景）
     * @throws BusinessException 当名称重复时抛出
     */
    private void checkNameDuplicated(Long userId, Long folderId, String name, Long excludeId) {
        Long count = kbDatasetMapper.selectCount(Wrappers.<KbDataset>lambdaQuery()
                .eq(KbDataset::getUserId, userId)
                .eq(KbDataset::getFolderId, folderId)
                .eq(KbDataset::getName, name)
                .ne(excludeId != null, KbDataset::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "同文件夹下已存在同名知识库");
        }
    }
}
