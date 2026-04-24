package com.example.hs.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.example.hs.common.Result;
import com.example.hs.common.ResultCode;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Sa-Token 异常全局处理器
 * 用于统一处理 Sa-Token 相关的认证和授权异常
 */
@Order(Ordered.HIGHEST_PRECEDENCE) // 多个异常处理拦截器 优先级最高
@RestControllerAdvice
public class SaTokenExceptionHandler {

    /**
     * 处理未登录异常
     *
     * @param e 未登录异常对象
     * @return 统一响应结果
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<Void> handleNotLogin(NotLoginException e) {
        return Result.fail(ResultCode.UNAUTHORIZED, "not login: " + e.getType());
    }

    /**
     * 处理角色校验失败异常
     *
     * @param e 角色校验失败异常对象
     * @return 统一响应结果
     */
    @ExceptionHandler(NotRoleException.class)
    public Result<Void> handleNotRole(NotRoleException e) {
        return Result.fail(ResultCode.FORBIDDEN, "role required: " + e.getRole());
    }

    /**
     * 处理权限校验失败异常
     *
     * @param e 权限校验失败异常对象
     * @return 统一响应结果
     */
    @ExceptionHandler(NotPermissionException.class)
    public Result<Void> handleNotPermission(NotPermissionException e) {
        return Result.fail(ResultCode.FORBIDDEN, "permission required: " + e.getPermission());
    }
}
