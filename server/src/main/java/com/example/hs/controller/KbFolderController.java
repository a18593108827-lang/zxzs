package com.example.hs.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.example.hs.common.Result;
import com.example.hs.dto.request.CreateFolderRequest;
import com.example.hs.dto.request.MoveFolderRequest;
import com.example.hs.dto.request.UpdateFolderRequest;
import com.example.hs.dto.response.FolderNode;
import com.example.hs.entity.KbFolder;
import com.example.hs.service.KbFolderService;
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
 * 知识库文件夹控制器
 */
@RestController
@RequestMapping("/api/kb/folders")
@RequiredArgsConstructor
@SaCheckLogin
public class KbFolderController {

    private final KbFolderService kbFolderService;

    /**
     * 创建文件夹
     *
     * @param request 创建请求参数
     * @return 创建的文件夹信息
     */
    @PostMapping
    public Result<KbFolder> create(@RequestBody @Valid CreateFolderRequest request) {
        return Result.success(kbFolderService.create(request));
    }

    /**
     * 更新文件夹
     *
     * @param id      文件夹ID
     * @param request 更新请求参数
     * @return 更新后的文件夹信息
     */
    @PutMapping("/{id}")
    public Result<KbFolder> update(@PathVariable Long id,
                                   @RequestBody @Valid UpdateFolderRequest request) {
        return Result.success(kbFolderService.update(id, request));
    }

    /**
     * 移动文件夹
     *
     * @param id      文件夹ID
     * @param request 移动请求参数
     * @return 移动后的文件夹信息
     */
    @PutMapping("/{id}/move")
    public Result<KbFolder> move(@PathVariable Long id,
                                 @RequestBody @Valid MoveFolderRequest request) {
        return Result.success(kbFolderService.move(id, request));
    }

    /**
     * 删除文件夹
     *
     * @param id 文件夹ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        kbFolderService.delete(id);
        return Result.success();
    }

    /**
     * 获取文件夹树结构
     *
     * @return 文件夹树节点列表
     */
    @GetMapping("/tree")
    public Result<List<FolderNode>> tree() {
        return Result.success(kbFolderService.tree());
    }

    /**
     * 根据父级ID获取文件夹列表
     *
     * @param parentId 父级文件夹ID，默认为0（根目录）
     * @return 文件夹列表
     */
    @GetMapping
    public Result<List<KbFolder>> list(@RequestParam(defaultValue = "0") Long parentId) {
        return Result.success(kbFolderService.listByParent(parentId));
    }
}
