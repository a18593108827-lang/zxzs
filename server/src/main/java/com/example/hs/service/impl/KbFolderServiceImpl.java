package com.example.hs.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.ResultCode;
import com.example.hs.dto.request.CreateFolderRequest;
import com.example.hs.dto.request.MoveFolderRequest;
import com.example.hs.dto.request.UpdateFolderRequest;
import com.example.hs.dto.response.FolderNode;
import com.example.hs.entity.KbFolder;
import com.example.hs.exception.BusinessException;
import com.example.hs.repository.KbFolderMapper;
import com.example.hs.service.KbFolderService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 知识库文件夹服务实现类
 */
@Service
@RequiredArgsConstructor
public class KbFolderServiceImpl implements KbFolderService {

    private final KbFolderMapper kbFolderMapper;

    /**
     * 创建文件夹
     *
     * @param request 创建请求参数
     * @return 创建的文件夹实体
     */
    @Override
    public KbFolder create(CreateFolderRequest request) {
        Long userId = currentUserId();
        // 如果父ID为空，则默认为根目录（0）
        Long parentId = request.getParentId() == null ? 0L : request.getParentId();

        // 校验父文件夹是否存在且属于当前用户
        checkParent(userId, parentId);
        // 校验同级目录下是否存在同名文件夹
        checkNameDuplicated(userId, parentId, request.getName(), null);

        KbFolder folder = new KbFolder();
        folder.setName(request.getName());
        folder.setParentId(parentId);
        folder.setUserId(userId);
        // 如果排序值为空，默认为0
        folder.setSort(request.getSort() == null ? 0 : request.getSort());
        kbFolderMapper.insert(folder);
        return folder;
    }

    /**
     * 更新文件夹信息
     *
     * @param id      文件夹ID
     * @param request 更新请求参数
     * @return 更新后的文件夹实体
     */
    @Override
    public KbFolder update(Long id, UpdateFolderRequest request) {
        Long userId = currentUserId();
        // 加载并校验文件夹所有权
        KbFolder folder = loadOwn(id, userId);

        // 校验新名称在同级目录下是否重复（排除自身）
        checkNameDuplicated(userId, folder.getParentId(), request.getName(), id);

        folder.setName(request.getName());
        if (request.getSort() != null) {
            folder.setSort(request.getSort());
        }
        kbFolderMapper.updateById(folder);
        return folder;
    }

    /**
     * 移动文件夹
     *
     * @param id      文件夹ID
     * @param request 移动请求参数
     * @return 移动后的文件夹实体
     */
    @Override
    public KbFolder move(Long id, MoveFolderRequest request) {
        Long userId = currentUserId();
        KbFolder folder = loadOwn(id, userId);
        Long targetParentId = request.getParentId();

        // 如果目标父节点与当前父节点相同，则无需操作
        if (Objects.equals(folder.getParentId(), targetParentId)) {
            return folder;
        }
        // 不能将文件夹移动到自身
        if (Objects.equals(id, targetParentId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能将文件夹移动到自身");
        }

        // 校验目标父文件夹是否存在且属于当前用户
        checkParent(userId, targetParentId);

        // 校验是否将文件夹移动到自己的子节点下（防止循环引用）
        if (targetParentId > 0 && isDescendant(userId, id, targetParentId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能将文件夹移动到其子级下");
        }

        // 校验在目标父节点下是否存在同名文件夹
        checkNameDuplicated(userId, targetParentId, folder.getName(), id);

        folder.setParentId(targetParentId);
        kbFolderMapper.updateById(folder);
        return folder;
    }

    /**
     * 删除文件夹及其所有子文件夹
     *
     * @param id 文件夹ID
     */
    @Override
    public void delete(Long id) {
        Long userId = currentUserId();
        KbFolder folder = loadOwn(id, userId);

        // 收集当前文件夹及所有子文件夹的ID
        List<Long> ids = collectSubtreeIds(userId, folder.getId());
        // 批量删除
        kbFolderMapper.deleteByIds(ids);
    }

    /**
     * 获取当前用户的文件夹树结构
     *
     * @return 文件夹树节点列表
     */
    @Override
    public List<FolderNode> tree() {
        Long userId = currentUserId();
        // 查询当前用户的所有文件夹，按排序值和ID升序排列
        List<KbFolder> all = kbFolderMapper.selectList(Wrappers.<KbFolder>lambdaQuery()
                .eq(KbFolder::getUserId, userId)
                .orderByAsc(KbFolder::getSort)
                .orderByAsc(KbFolder::getId));

        // 按父ID分组
        Map<Long, List<KbFolder>> byParent = all.stream()
                .collect(Collectors.groupingBy(KbFolder::getParentId));

        // 从根节点（parentId=0）开始构建递归树
        return buildChildren(byParent, 0L);
    }

    /**
     * 根据父ID获取子文件夹列表
     *
     * @param parentId 父文件夹ID
     * @return 子文件夹列表
     */
    @Override
    public List<KbFolder> listByParent(Long parentId) {
        Long userId = currentUserId();
        Long pid = parentId == null ? 0L : parentId;
        return kbFolderMapper.selectList(Wrappers.<KbFolder>lambdaQuery()
                .eq(KbFolder::getUserId, userId)
                .eq(KbFolder::getParentId, pid)
                .orderByAsc(KbFolder::getSort)
                .orderByAsc(KbFolder::getId));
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
     * 加载文件夹并校验所有权
     *
     * @param id     文件夹ID
     * @param userId 用户ID
     * @return 文件夹实体
     * @throws BusinessException 如果文件夹不存在或不属于当前用户
     */
    private KbFolder loadOwn(Long id, Long userId) {
        KbFolder folder = kbFolderMapper.selectById(id);
        if (folder == null || !folder.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "文件夹不存在");
        }
        return folder;
    }

    /**
     * 校验父文件夹是否存在且属于当前用户
     *
     * @param userId   用户ID
     * @param parentId 父文件夹ID
     * @throws BusinessException 如果父文件夹无效
     */
    private void checkParent(Long userId, Long parentId) {
        // 根节点（0或null）无需校验
        if (parentId == null || parentId == 0L) {
            return;
        }
        KbFolder parent = kbFolderMapper.selectById(parentId);
        if (parent == null || !parent.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "父级文件夹不存在");
        }
    }

    /**
     * 校验同级目录下名称是否重复
     *
     * @param userId    用户ID
     * @param parentId  父文件夹ID
     * @param name      文件夹名称
     * @param excludeId 需要排除的文件夹ID（用于更新时排除自身）
     * @throws BusinessException 如果存在同名文件夹
     */
    private void checkNameDuplicated(Long userId, Long parentId, String name, Long excludeId) {
        Long count = kbFolderMapper.selectCount(Wrappers.<KbFolder>lambdaQuery()
                .eq(KbFolder::getUserId, userId)
                .eq(KbFolder::getParentId, parentId)
                .eq(KbFolder::getName, name)
                .ne(excludeId != null, KbFolder::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "同级下已存在同名文件夹");
        }
    }

    /**
     * 判断 nodeId 是否是 ancestorId 的后代节点
     *
     * @param userId     用户ID
     * @param ancestorId 祖先节点ID
     * @param nodeId     待检查节点ID
     * @return true 如果是后代节点，否则 false
     */
    private boolean isDescendant(Long userId, Long ancestorId, Long nodeId) {
        Long current = nodeId;
        Set<Long> visited = new HashSet<>();
        // 向上遍历父节点直到根节点
        while (current != null && current > 0L) {
            // 防止循环引用导致死循环
            if (!visited.add(current)) {
                return false;
            }
            KbFolder node = kbFolderMapper.selectById(current);
            if (node == null || !node.getUserId().equals(userId)) {
                return false;
            }
            // 如果当前节点的父节点是祖先节点，则说明是后代
            if (Objects.equals(node.getParentId(), ancestorId)) {
                return true;
            }
            current = node.getParentId();
        }
        return false;
    }

    /**
     * 收集指定根节点下的所有子节点ID（包括根节点本身）
     *
     * @param userId 用户ID
     * @param rootId 根节点ID
     * @return 子节点ID列表
     */
    private List<Long> collectSubtreeIds(Long userId, Long rootId) {
        // 获取用户所有文件夹以构建内存中的树结构，避免多次数据库查询
        List<KbFolder> all = kbFolderMapper.selectList(Wrappers.<KbFolder>lambdaQuery()
                .eq(KbFolder::getUserId, userId));
        
        // 构建父ID到子ID列表的映射
        Map<Long, List<Long>> childMap = new java.util.HashMap<>();
        for (KbFolder f : all) {
            childMap.computeIfAbsent(f.getParentId(), k -> new ArrayList<>()).add(f.getId());
        }

        // 使用栈进行深度优先搜索（DFS）收集ID
        List<Long> result = new ArrayList<>();
        ArrayList<Long> stack = new ArrayList<>();
        stack.add(rootId);
        while (!stack.isEmpty()) {
            Long cur = stack.remove(stack.size() - 1);
            result.add(cur);
            List<Long> children = childMap.get(cur);
            if (children != null) {
                stack.addAll(children);
            }
        }
        return result;
    }

    /**
     * 递归构建文件夹树节点
     *
     * @param byParent 按父ID分组的文件夹映射
     * @param parentId 当前父ID
     * @return 文件夹节点列表
     */
    private List<FolderNode> buildChildren(Map<Long, List<KbFolder>> byParent, Long parentId) {
        List<KbFolder> children = byParent.getOrDefault(parentId, List.of());
        List<FolderNode> nodes = new ArrayList<>();
        for (KbFolder f : children) {
            FolderNode node = new FolderNode();
            node.setId(f.getId());
            node.setName(f.getName());
            node.setParentId(f.getParentId());
            node.setSort(f.getSort());
            node.setCreatedAt(f.getCreatedAt());
            node.setUpdatedAt(f.getUpdatedAt());
            // 递归构建子节点
            node.setChildren(buildChildren(byParent, f.getId()));
            nodes.add(node);
        }
        // 对子节点进行排序：先按sort排序，再按id排序
        nodes.sort(Comparator.comparing(FolderNode::getSort, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(FolderNode::getId));
        return nodes;
    }
}
