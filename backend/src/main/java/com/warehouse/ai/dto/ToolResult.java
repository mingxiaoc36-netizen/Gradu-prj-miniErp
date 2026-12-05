package com.warehouse.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工具执行结果：既包含回传给模型的结构化内容，也包含供审计用的口径信息。
 *
 * <p>content 是给模型看的 JSON 字符串（结构化数据 + 口径说明）；
 * dataAsOf / ruleVersion 供 {@code ai_operation_log} 落库，实现"每个数字可追溯到时点与规则"。</p>
 */
@Data
public class ToolResult {

    /** 是否执行成功；失败时 errorCode/errorMessage 有值 */
    private boolean ok;

    /** 成功时回传给模型的 JSON 字符串 */
    private String content;

    /** 成功时的结构化数据（如采购建议列表），供前端渲染，可为 null */
    private Object data;

    /** 失败错误码：invalid_param / error（权限拒绝由编排层单独处理，不走到工具内） */
    private String errorCode;

    /** 失败时的可读说明 */
    private String errorMessage;

    /** 结果反映的数据时点，供审计 */
    private LocalDateTime dataAsOf;

    /** 规则版本号，供审计 */
    private String ruleVersion;

    public static ToolResult success(String content) {
        ToolResult r = new ToolResult();
        r.ok = true;
        r.content = content;
        return r;
    }

    public static ToolResult success(String content, LocalDateTime asOf, String ruleVersion) {
        ToolResult r = success(content);
        r.dataAsOf = asOf;
        r.ruleVersion = ruleVersion;
        return r;
    }

    public static ToolResult success(String content, Object data, LocalDateTime asOf, String ruleVersion) {
        ToolResult r = success(content, asOf, ruleVersion);
        r.data = data;
        return r;
    }

    public static ToolResult paramError(String message) {
        ToolResult r = new ToolResult();
        r.ok = false;
        r.errorCode = "invalid_param";
        r.errorMessage = message;
        return r;
    }

    public static ToolResult error(String message) {
        ToolResult r = new ToolResult();
        r.ok = false;
        r.errorCode = "error";
        r.errorMessage = message;
        return r;
    }
}
