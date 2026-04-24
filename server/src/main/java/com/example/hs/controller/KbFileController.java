package com.example.hs.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.example.hs.common.Result;
import com.example.hs.entity.KbFile;
import com.example.hs.service.KbFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 知识库文件控制器
 * 提供知识库文件的上传、删除和列表查询功能
 */
@RestController
@RequestMapping("/api/kb/files")
@RequiredArgsConstructor
@SaCheckLogin
public class KbFileController {

    private final KbFileService kbFileService;

    /**
     * 上传文件到指定数据集
     *
     * @param datasetId 数据集ID
     * @param file      上传的文件
     * @return 上传后的文件信息
     */
    @PostMapping("/upload")
    public Result<KbFile> upload(@RequestParam Long datasetId,
                                 @RequestParam("file") MultipartFile file) {
        return Result.success(kbFileService.upload(datasetId, file));
    }

    /**
     * 删除指定ID的文件
     *
     * @param id 文件ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        kbFileService.delete(id);
        return Result.success();
    }

    /**
     * 获取指定数据集下的文件列表
     *
     * @param datasetId 数据集ID
     * @return 文件列表
     */
    @GetMapping
    public Result<List<KbFile>> list(@RequestParam Long datasetId) {
        return Result.success(kbFileService.listByDataset(datasetId));
    }
}
