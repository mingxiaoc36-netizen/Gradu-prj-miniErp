package com.warehouse.ai.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 模型一次补全的返回结果。
 *
 * <p>当模型决定调用工具时，content 为 null 而 toolCalls 非空；当模型给出最终回答时
 * 反之。两种结果由对话编排层分别处理。</p>
 */
@Data
public class ChatResult {

    /** 最终回答文本，纯工具调用轮次为 null */
    private String content;

    /** 模型请求的工具调用列表，最终回答轮次为空 */
    private List<ToolCall> toolCalls = new ArrayList<>();
}
