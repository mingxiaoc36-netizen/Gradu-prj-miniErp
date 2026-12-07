package com.warehouse.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 审计日志列表视图（方案 §9）。
 *
 * <p>在审计实体基础上补充操作人用户名与姓名，便于"系统设置 → AI 调用日志"直接展示，
 * 避免前端再按 userId 逐个回查用户表。</p>
 */
@Data
public class AiOperationLogView {

    private Long id;
    private String requestId;
    private String toolCallId;
    private Long userId;
    private String username;
    private String realName;
    private Long warehouseId;
    private String modelName;
    private String promptVersion;
    private String toolName;
    private String requestParamsSummary;
    private String responseSummary;
    private LocalDateTime dataAsOf;
    private String ruleVersion;
    private String executionStatus;
    private String errorCode;
    private Long durationMs;
    private LocalDateTime createdAt;
}
