package com.warehouse.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 单次工具调用的前端展示痕迹。
 *
 * <p>argumentsSummary / resultSummary 都是脱敏、截断后的摘要，
 * 完整入参与结果只进审计表，避免把大段数据堆到页面上。</p>
 */
@Data
public class ToolCallTrace {

    /** 工具名，如 analyzeInventoryRisk */
    private String toolName;

    /** 入参摘要（截断） */
    private String argumentsSummary;

    /** 结果摘要（截断） */
    private String resultSummary;

    /** 成功时的结构化数据（如采购建议列表），供前端渲染 */
    private Object data;

    /** 执行状态：SUCCESS / PERMISSION_DENIED / PARAM_ERROR / ERROR */
    private String status;

    /** 耗时（毫秒） */
    private long durationMs;

    /** 结果数据时点 */
    private LocalDateTime dataAsOf;

    /** 规则版本 */
    private String ruleVersion;
}
