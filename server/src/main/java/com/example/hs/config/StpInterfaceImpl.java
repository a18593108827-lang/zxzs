package com.example.hs.config;

import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 权限认证接口实现类
 * 用于获取用户的权限列表和角色列表
 */
@Component
public class StpInterfaceImpl implements StpInterface {

    /**
     * 获取指定用户的权限列表
     *
     * @param loginId   用户ID
     * @param loginType 登录类型
     * @return 权限列表，当前返回空列表
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return Collections.emptyList();
    }

    /**
     * 获取指定用户的角色列表
     * 从会话中获取 "role" 属性作为用户角色
     *
     * @param loginId   用户ID
     * @param loginType 登录类型
     * @return 角色列表，如果会话中不存在角色则返回空列表
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Object role = StpUtil.getSession().get("role");
        return role == null ? Collections.emptyList() : List.of(role.toString());
    }
}
