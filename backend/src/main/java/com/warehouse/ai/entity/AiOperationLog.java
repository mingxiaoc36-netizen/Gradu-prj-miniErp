package com.warehouse.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 工具调用审计记录（对应方案 §9）。
 *
 * <p>一次模型工具调用写一行，核心是可追溯性：谁（userId）、什么时候（createdAt）、
 * 问了什么（requestParamsSummary）、模型给了什么（responseSummary）、数据反映的是
 * 哪个时点（dataAsOf）、用的是哪套口径（ruleVersion）、结果如何（executionStatus）。</p>
 */
@Data
@TableName("ai_operation_log")
public class AiOperationLog {

    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 一次对话的请求标识，同一对话的多条工具调用共享 */
    private String requestId;

    /** 单次工具调用的标识，与 request_id 组成唯一约束 */
    private String toolCallId;

    /** 触发用户 ID */
    private Long userId;

    /** 仓库 ID，首版固定默认仓库 1 */
    private Long warehouseId;

    /** 模型名，如 deepseek-chat */
    private String modelName;

    /** system prompt 版本号 */
    private String promptVersion;

    /** 工具名，如 analyzeInventoryRisk */
    private String toolName;

    /** 脱敏后的入参摘要 */
    private String requestParamsSummary;

    /** 脱敏后的结果摘要 */
    private String responseSummary;

    /** 结果反映的数据时点（工具返回的 asOf） */
    private LocalDateTime dataAsOf;

    /** 规则版本号（工具返回的 ruleVersion） */
    private String ruleVersion;

    /** 执行状态：SUCCESS / PERMISSION_DENIED / PARAM_ERROR / ERROR / TIMEOUT */
    private String executionStatus;

    /** 失败时的错误码或异常类型 */
    private String errorCode;

    /** 耗时（毫秒） */
    private Long durationMs;

    /** 记录时间，取数据库当前时间 */
    private LocalDateTime createdAt;
}
