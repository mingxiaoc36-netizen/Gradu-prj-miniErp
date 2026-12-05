package com.warehouse.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * AI 对话响应：最终回答 + 本次对话中所有工具调用的痕迹。
 *
 * <p>工具痕迹一并返回给前端展示，既满足可审计要求，也是答辩时展示
 * Function Calling 过程的直接材料（方案 §15）。</p>
 */
@Data
public class ChatResponse {

    /** 本次对话的请求标识，与审计表 request_id 对应 */
    private String requestId;

    /** 模型的最终回答文本 */
    private String answer;

    /** 本次对话发生的所有工具调用痕迹（含成功与失败） */
    private List<ToolCallTrace> toolCalls = new ArrayList<>();

    /** 最近一次工具结果的数据时点，供前端口径条展示 */
    private LocalDateTime asOf;

    /** 最近一次工具结果的规则版本 */
    private String ruleVersion;
}
