package com.warehouse.ai.dto;

import lombok.Data;

/**
 * 大模型配置的更新请求（PUT /api/ai/config 与 POST /api/ai/config/test 共用）。
 *
 * <p>全部字段可选：为 null 表示不修改该字段。其中 {@code apiKey} 留空（null 或空白）
 * 表示保留现有密钥，避免前端把脱敏值回传覆盖真实密钥。</p>
 */
@Data
public class AiModelConfigUpdate {

    /** 总开关（可选） */
    private Boolean enabled;

    /** 接口根地址（可选，需以 http:// 或 https:// 开头） */
    private String baseUrl;

    /** 模型名（可选） */
    private String model;

    /** API 密钥（可选，留空表示不修改；与 clearKey 二选一） */
    private String apiKey;

    /** 是否清除已保存的密钥（可选，true 时删除 ai.api_key 配置行） */
    private Boolean clearKey;

    /** 单次调用超时毫秒（可选） */
    private Long timeout;

    /** 工具调用轮数上限（可选，1~20） */
    private Integer maxRounds;
}
