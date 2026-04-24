package com.example.hs.exception;

import com.example.hs.common.Result;
import com.example.hs.common.ResultCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器
 * 用于统一处理系统中抛出的各类异常，并返回标准化的 Result 响应
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务逻辑异常
     *
     * @param e 业务异常对象
     * @return 标准化失败结果，包含业务错误码和消息
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("business exception: {}", e.getMessage());
        return Result.fail(e.getCode(), e.getMessage());
    }

    /**
     * 处理参数校验异常 (@Valid/@Validated)
     *
     * @param e 方法参数校验异常
     * @return 标准化失败结果，包含所有字段校验错误信息
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return Result.fail(ResultCode.PARAM_INVALID, msg);
    }

    /**
     * 处理绑定异常 (通常用于 GET 请求参数绑定失败)
     *
     * @param e 绑定异常对象
     * @return 标准化失败结果，包含字段默认错误消息
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBind(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return Result.fail(ResultCode.PARAM_INVALID, msg);
    }

    /**
     * 处理约束违反异常 (通常用于单个参数校验失败)
     *
     * @param e 约束违反异常对象
     * @return 标准化失败结果，包含约束违反消息
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraint(ConstraintViolationException e) {
        String msg = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.joining("; "));
        return Result.fail(ResultCode.PARAM_INVALID, msg);
    }

    /**
     * 处理缺少请求参数异常
     *
     * @param e 缺少请求参数异常对象
     * @return 标准化失败结果，提示缺失的参数名
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        return Result.fail(ResultCode.PARAM_INVALID, "missing param: " + e.getParameterName());
    }

    /**
     * 处理参数类型不匹配异常
     *
     * @param e 参数类型不匹配异常对象
     * @return 标准化失败结果，提示类型不匹配的参数名
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.fail(ResultCode.PARAM_INVALID, "param type mismatch: " + e.getName());
    }

    /**
     * 处理请求体不可读异常 (如 JSON 格式错误)
     *
     * @param e HTTP 消息不可读异常对象
     * @return 标准化失败结果，提示请求体无效
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleNotReadable(HttpMessageNotReadableException e) {
        return Result.fail(ResultCode.BAD_REQUEST, "request body invalid");
    }

    /**
     * 处理不支持的 HTTP 请求方法异常
     *
     * @param e 请求方法不支持异常对象
     * @return 标准化失败结果，包含具体错误消息
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return Result.fail(ResultCode.METHOD_NOT_ALLOWED, e.getMessage());
    }

    /**
     * 处理资源未找到异常 (404)
     *
     * @param e 无 handler 找到异常对象
     * @return 标准化失败结果，状态码为 NOT_FOUND
     */
    @ExceptionHandler(NoHandlerFoundException.class)
    public Result<Void> handleNotFound(NoHandlerFoundException e) {
        return Result.fail(ResultCode.NOT_FOUND);
    }

    /**
     * 处理其他未捕获的系统异常
     *
     * @param e 通用异常对象
     * @return 标准化失败结果，记录错误日志并返回系统错误信息
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("system error", e);
        return Result.fail(ResultCode.SYSTEM_ERROR, e.getMessage());
    }
}
