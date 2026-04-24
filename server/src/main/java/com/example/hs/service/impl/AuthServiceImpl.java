package com.example.hs.service.impl;

import cn.dev33.satoken.stp.SaTokenInfo;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.ResultCode;
import com.example.hs.dto.request.LoginRequest;
import com.example.hs.dto.request.RegisterRequest;
import com.example.hs.dto.response.LoginResponse;
import com.example.hs.entity.User;
import com.example.hs.exception.BusinessException;
import com.example.hs.repository.UserMapper;
import com.example.hs.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 认证服务实现类
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 用户登录
     *
     * @param request 登录请求参数
     * @return 登录响应信息
     */
    @Override
    public LoginResponse login(LoginRequest request) {
        // 根据用户名查询用户
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, request.getUsername()));
        
        // 校验用户是否存在及密码是否正确
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }
        
        // 校验账号状态是否禁用
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用");
        }
        
        // 执行Sa-Token登录并设置会话信息
        StpUtil.login(user.getId());
        StpUtil.getSession().set("username", user.getUsername());
        StpUtil.getSession().set("role", user.getRole());
        
        // 获取Token信息并构建响应
        SaTokenInfo info = StpUtil.getTokenInfo();
        return LoginResponse.builder()
                .token(info.getTokenValue())
                .tokenName(info.getTokenName())
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .build();
    }

    @Override
    public LoginResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        User exists = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (exists != null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "用户名已存在");
        }

        User u = new User();
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(request.getPassword()));
        u.setNickname(request.getNickname());
        u.setRole("user");
        u.setStatus(1);
        u.setPlanId(0);
        userMapper.insert(u);

        StpUtil.login(u.getId());
        StpUtil.getSession().set("username", u.getUsername());
        StpUtil.getSession().set("role", u.getRole());

        SaTokenInfo info = StpUtil.getTokenInfo();
        return LoginResponse.builder()
                .token(info.getTokenValue())
                .tokenName(info.getTokenName())
                .userId(u.getId())
                .username(u.getUsername())
                .role(u.getRole())
                .build();
    }

    /**
     * 用户登出
     */
    @Override
    public void logout() {
        StpUtil.logout();
    }

    /**
     * 获取当前登录用户信息
     *
     * @return 当前用户登录响应信息
     */
    @Override
    public LoginResponse currentUser() {
        // 检查是否已登录
        StpUtil.checkLogin();
        
        // 获取当前登录用户ID并查询用户详情
        Long userId = Long.parseLong(StpUtil.getLoginId().toString());
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户不存在");
        }
        
        // 获取Token信息并构建响应
        SaTokenInfo info = StpUtil.getTokenInfo();
        return LoginResponse.builder()
                .token(info.getTokenValue())
                .tokenName(info.getTokenName())
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .build();
    }
}
