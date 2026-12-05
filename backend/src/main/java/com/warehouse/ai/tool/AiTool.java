package com.warehouse.ai.tool;

import com.warehouse.ai.dto.ToolResult;

import java.util.Map;

/**
 * AI 只读工具的统一契约（方案 §7.2、§8）。
 *
 * <p>一个工具 = 名字 + 描述 + 所需权限 + 参数 JSON Schema + 执行方法。
 * 模型只负责"选哪个工具、传什么参数"，服务端据此做权限与参数校验后才真正执行，
 * 因此工具是「大模型能力」与「业务数据」之间唯一受控的通道。</p>
 */
public interface AiTool {

    /** 工具名，模型据以发起 tool_calls，如 analyzeInventoryRisk */
    String name();

    /** 工具用途描述，写入 system 侧的工具定义，帮助模型正确选择 */
    String description();

    /** 使用该工具所需的权限码，与对应普通页面一致（inventory / dashboard） */
    String requiredPermission();

    /** 参数 JSON Schema（type=object + properties），用于约束模型传参 */
    Map<String, Object> parametersSchema();

    /**
     * 执行工具。入参来自模型 tool_calls 的 arguments 反序列化结果，
     * 工具内部必须做白名单参数校验，非法参数返回 {@link ToolResult#paramError}。
     */
    ToolResult execute(Map<String, Object> args);
}
