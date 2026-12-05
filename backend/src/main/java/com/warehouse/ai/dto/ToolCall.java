package com.warehouse.ai.dto;

import lombok.Data;

/**
 * 模型发起的一次工具调用：携带工具名与参数 JSON 字符串。
 *
 * <p>arguments 是模型生成的 JSON 文本，由服务端解析并按白名单校验后才执行，
 * 绝不直接信任模型传参（方案 §8）。</p>
 */
@Data
public class ToolCall {

    /** 工具调用 ID，回填 tool 消息时用于对应 */
    private String id;

    /** 函数名，即工具名，如 analyzeInventoryRisk */
    private String name;

    /** 参数字符串（JSON），如 {"keyword":"平板"} */
    private String arguments;
}
