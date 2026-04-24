package com.example.hs.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.example.hs.common.Result;
import com.example.hs.dto.request.CreateDatasetRequest;
import com.example.hs.dto.request.UpdateDatasetRequest;
import com.example.hs.dto.response.DatasetPickVO;
import com.example.hs.entity.KbDataset;
import com.example.hs.service.KbDatasetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 知识库数据集控制器
 * 提供数据集的增删改查接口
 */
@RestController
@RequestMapping("/api/kb/datasets")
@RequiredArgsConstructor
@SaCheckLogin
public class KbDatasetController {

    private final KbDatasetService kbDatasetService;

    /**
     * 创建数据集
     *
     * @param request 创建请求参数
     * @return 创建后的数据集信息
     */
    @PostMapping
    public Result<KbDataset> create(@RequestBody @Valid CreateDatasetRequest request) {
        return Result.success(kbDatasetService.create(request));
    }

    /**
     * 更新数据集
     *
     * @param id      数据集ID
     * @param request 更新请求参数
     * @return 更新后的数据集信息
     */
    @PutMapping("/{id}")
    public Result<KbDataset> update(@PathVariable Long id,
                                    @RequestBody @Valid UpdateDatasetRequest request) {
        return Result.success(kbDatasetService.update(id, request));
    }

    /**
     * 删除数据集
     *
     * @param id 数据集ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        kbDatasetService.delete(id);
        return Result.success();
    }

    /**
     * 获取数据集详情
     *
     * @param id 数据集ID
     * @return 数据集详细信息
     */
    @GetMapping("/{id}")
    public Result<KbDataset> get(@PathVariable Long id) {
        return Result.success(kbDatasetService.get(id));
    }

    /**
     * 根据文件夹ID查询数据集列表
     *
     * @param folderId 文件夹ID
     * @return 数据集列表
     */
    @GetMapping
    public Result<List<KbDataset>> list(@RequestParam Long folderId) {
        return Result.success(kbDatasetService.listByFolder(folderId));
    }

    /**
     * 获取当前用户全部知识库（供对话场景选择使用）
     *
     * @param keyword 可选名称关键字
     * @return 知识库列表（含所属文件夹名称与文件数）
     */
    @GetMapping("/mine")
    public Result<List<DatasetPickVO>> listMine(@RequestParam(required = false) String keyword) {
        return Result.success(kbDatasetService.listMine(keyword));
    }
}
