package com.example.hs.common;

import lombok.Getter;

/**
 * 统一响应结果状态码枚举
 */
@Getter
public enum ResultCode {
    /**
     * 请求成功
     */
    SUCCESS(200, "成功"),
    /**
     * 请求参数错误
     */
    BAD_REQUEST(400, "请求错误"),
    /**
     * 未授权
     */
    UNAUTHORIZED(401, "未授权"),
    /**
     * 禁止访问
     */
    FORBIDDEN(403, "禁止访问"),
    /**
     * 资源未找到
     */
    NOT_FOUND(404, "资源未找到"),
    /**
     * 请求方法不允许
     */
    METHOD_NOT_ALLOWED(405, "请求方法不允许"),
    /**
     * 参数无效
     */
    PARAM_INVALID(422, "参数无效"),
    /**
     * 业务错误
     */
    BUSINESS_ERROR(1000, "业务错误"),
    /**
     * 系统内部错误
     */
    SYSTEM_ERROR(500, "系统错误");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
