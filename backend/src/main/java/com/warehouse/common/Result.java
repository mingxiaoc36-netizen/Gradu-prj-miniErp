package com.warehouse.common;

import lombok.Data;

/**
 * 全局统一响应封装，所有 Controller 接口都返回该类型，便于前端按固定结构解析。
 *
 * <p>三个字段含义：
 * code —— 业务状态码（200 成功，400 参数/业务错误，403 无权限，500 系统异常）；
 * message —— 提示信息，成功为 "success"，失败为可读的错误描述；
 * data —— 泛型业务数据，无数据时为 null。</p>
 *
 * <p>提供 ok/fail 静态工厂方法统一构造，避免各处 new 对象后手工赋值码值。</p>
 */
@Data
public class Result<T> {

    private int code;
    private String message;
    private T data;

    /** 成功响应：code=200，携带业务数据 */
    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 200;
        r.message = "success";
        r.data = data;
        return r;
    }

    /** 成功但无返回数据 */
    public static <T> Result<T> ok() {
        return ok(null);
    }

    /** 失败响应：默认业务错误码 400 */
    public static <T> Result<T> fail(String message) {
        return fail(400, message);
    }

    /** 失败响应：可指定错误码与提示信息，供全局异常处理器复用 */
    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        return r;
    }
}
