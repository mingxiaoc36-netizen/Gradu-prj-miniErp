package com.warehouse.ai.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * AI 对话请求。
 *
 * <p>history 是当前页面内最近若干轮问答（不含工具调用痕迹），用于多轮澄清；
 * 后端只透传 user/assistant 两种角色，不保存到数据库（方案 §9 首版不存跨会话历史）。</p>
 */
@Data
public class ChatRequest {

    /** 用户本次输入的问题 */
    @NotBlank(message = "问题不能为空")
    private String message;

    /** 当前页面内的历史消息，可选，供多轮澄清 */
    private List<HistoryMessage> history;
}
