package com.example.hs.exception;

import com.example.hs.common.ResultCode;
import lombok.Getter;

/**
 * 业务异常类
 * 用于封装业务逻辑中产生的异常信息，包含错误码和错误消息
 */
@Getter
public class BusinessException extends RuntimeException {
    /**
     * 错误码
     */
    private final int code;

    /**
     * 构造业务异常
     *
     * @param message 错误消息
     */
    public BusinessException(String message) {
        super(message);
        this.code = ResultCode.BUSINESS_ERROR.getCode();
    }

    /**
     * 构造业务异常
     *
     * @param rc 结果代码枚举，包含错误码和默认消息
     */
    public BusinessException(ResultCode rc) {
        super(rc.getMessage());
        this.code = rc.getCode();
    }

    /**
     * 构造业务异常
     *
     * @param rc      结果代码枚举，提供错误码
     * @param message 自定义错误消息
     */
    public BusinessException(ResultCode rc, String message) {
        super(message);
        this.code = rc.getCode();
    }

    /**
     * 构造业务异常
     *
     * @param code    错误码
     * @param message 错误消息
     */
    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
