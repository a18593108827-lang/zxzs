package com.example.hs.common;

import lombok.Data;

/**
 * 通用返回结果类
 * @param <T> 数据类型
 */
@Data
public class Result<T> {
    /**
     * 状态码
     */
    private int code;
    
    /**
     * 返回消息
     */
    private String message;
    
    /**
     * 返回数据
     */
    private T data;
    
    /**
     * 时间戳
     */
    private long timestamp = System.currentTimeMillis();

    /**
     * 成功返回，无数据
     * @param <T> 数据类型
     * @return 结果对象
     */
    public static <T> Result<T> success() {
        return build(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), null);
    }

    /**
     * 成功返回，带数据
     * @param data 返回数据
     * @param <T> 数据类型
     * @return 结果对象
     */
    public static <T> Result<T> success(T data) {
        return build(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data);
    }

    /**
     * 失败返回，使用预定义错误码
     * @param rc 错误码枚举
     * @param <T> 数据类型
     * @return 结果对象
     */
    public static <T> Result<T> fail(ResultCode rc) {
        return build(rc.getCode(), rc.getMessage(), null);
    }

    /**
     * 失败返回，使用预定义错误码并自定义消息
     * @param rc 错误码枚举
     * @param message 自定义消息
     * @param <T> 数据类型
     * @return 结果对象
     */
    public static <T> Result<T> fail(ResultCode rc, String message) {
        return build(rc.getCode(), message, null);
    }

    /**
     * 失败返回，自定义状态码和消息
     * @param code 状态码
     * @param message 消息
     * @param <T> 数据类型
     * @return 结果对象
     */
    public static <T> Result<T> fail(int code, String message) {
        return build(code, message, null);
    }

    /**
     * 构建结果对象
     * @param code 状态码
     * @param message 消息
     * @param data 数据
     * @param <T> 数据类型
     * @return 结果对象
     */
    private static <T> Result<T> build(int code, String message, T data) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.data = data;
        return r;
    }
}
