package com.warehouse.ai.dto;

import lombok.Data;

/**
 * 大模型配置的读取视图（GET /api/ai/config 返回）。
 *
 * <p>apiKey 出于安全不回传明文，只回传 {@code hasKey}（是否已配置）与
 * {@code apiKeyMasked}（脱敏尾号），前端据以提示"已配置密钥，留空保存不覆盖"。</p>
 */
@Data
public class AiModelConfigView {

    /** 总开关 */
    private boolean enabled;

    /** OpenAI 兼容接口根地址 */
    private String baseUrl;

    /** 模型名 */
    private String model;

    /** 单次模型调用超时（毫秒） */
    private long timeout;

    /** 工具调用轮数上限 */
    private int maxRounds;

    /** 是否已配置 API 密钥 */
    private boolean hasKey;

    /** 脱敏后的密钥尾号（如 ****abcd），未配置为 null */
    private String apiKeyMasked;

    /** 是否可用：enabled 且已配置密钥 */
    private boolean usable;

    /** 是否已在数据库保存过 ai.* 配置（区分"数据库配置"与"默认/环境变量"两种来源） */
    private boolean configured;
}
