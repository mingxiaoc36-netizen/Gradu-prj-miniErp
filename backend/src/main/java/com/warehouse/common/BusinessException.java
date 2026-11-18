package com.warehouse.common;

import lombok.Getter;

/**
 * 业务异常，由 Service 层在规则校验失败时主动抛出（如库存不足、单据状态不允许操作）。
 *
 * <p>与系统运行时异常区分：它携带可展示给用户的 code 与 message，
 * 由 {@link GlobalExceptionHandler} 捕获后转成统一的 {@link Result} 友好响应，避免堆栈信息泄露到前端。</p>
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    /** 默认业务错误码 400 */
    public BusinessException(String message) {
        super(message);
        this.code = 400;
    }

    /** 可指定错误码，如 401 未登录、403 无权限 */
    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
