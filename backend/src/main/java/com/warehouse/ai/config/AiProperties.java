package com.warehouse.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * AI 助手配置项（阶段五），绑定 application.yml 的 {@code ai} 前缀。
 *
 * <p>关键点：apiKey 通过 {@code ${DEEPSEEK_API_KEY:}} 环境变量占位符注入，
 * 不写入任何版本库文件。{@link #isUsable()} 判断 enabled 且 apiKey 非空，
 * 未配置 key 时 AI 入口自动降级，基础进销存业务不受影响。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    /** 总开关，可临时关闭 AI 能力 */
    private boolean enabled = true;

    /** OpenAI 兼容接口根地址，DeepSeek 默认为 https://api.deepseek.com */
    private String baseUrl = "https://api.deepseek.com";

    /** 密钥，来自环境变量 DEEPSEEK_API_KEY，缺省为空字符串 */
    private String apiKey = "";

    /** 模型名，DeepSeek 用 deepseek-chat */
    private String model = "deepseek-chat";

    /** 提示词版本号，随 system prompt 变更递增，写入审计表 */
    private String promptVersion = "v1";

    /** 单次模型调用超时（毫秒） */
    private long timeout = 30000;

    /** 端到端对话总超时（毫秒），覆盖多轮工具调用 */
    private long totalTimeout = 60000;

    /** 工具调用轮数上限，防止模型陷入死循环 */
    private int maxRounds = 3;

    /** 是否可用：enabled 且已配置密钥 */
    public boolean isUsable() {
        return enabled && StringUtils.hasText(apiKey);
    }
}
