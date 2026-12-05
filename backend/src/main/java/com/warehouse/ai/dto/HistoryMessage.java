package com.warehouse.ai.dto;

import lombok.Data;

/**
 * 对话历史中的一条消息，仅 user / assistant 两种角色。
 */
@Data
public class HistoryMessage {

    /** 角色：user 或 assistant */
    private String role;

    /** 消息内容 */
    private String content;
}
