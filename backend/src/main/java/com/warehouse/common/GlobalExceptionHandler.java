package com.warehouse.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器，通过 {@link RestControllerAdvice} 统一拦截 Controller 抛出的异常，
 * 把各类异常转换为前端可识别的 {@link Result} 结构，避免 Controller 内散布 try-catch。
 *
 * <p>按异常类型分别处理：
 * BusinessException → 业务错误原样回传 code/message；
 * MethodArgumentNotValidException → 取首个字段校验错误提示，按 400 返回；
 * AccessDeniedException → 权限不足按 403 返回；
 * 其余 Exception → 记录日志并按 500 返回，屏蔽内部细节。</p>
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：直接返回 Service 抛出的状态码与提示 */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        return Result.fail(e.getCode(), e.getMessage());
    }

    /** 参数校验异常：只取第一个字段的错误信息，返回 400 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        FieldError error = e.getBindingResult().getFieldError();
        String msg = error != null ? error.getDefaultMessage() : "参数校验失败";
        return Result.fail(400, msg);
    }

    /** 权限拒绝异常（Spring Security 方法级权限注解触发）：返回 403 */
    @ExceptionHandler(AccessDeniedException.class)
    public Result<Void> handleAccessDenied(AccessDeniedException e) {
        return Result.fail(403, "没有操作权限");
    }

    /** 兜底异常：记录完整堆栈便于排查，返回 500 系统异常 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.fail(500, "系统异常：" + e.getMessage());
    }
}
