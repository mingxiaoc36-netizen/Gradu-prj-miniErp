package com.warehouse.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.ai.config.AiProperties;
import com.warehouse.ai.dto.AiModelConfigUpdate;
import com.warehouse.ai.dto.AiModelConfigView;
import com.warehouse.ai.model.AiEndpoint;
import com.warehouse.analytics.entity.SysConfig;
import com.warehouse.analytics.mapper.SysConfigMapper;
import com.warehouse.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 大模型配置服务：把 AI 助手的连接参数（开关、地址、模型、密钥、超时、轮数）
 * 持久化到 {@code sys_config} 表，使运行期可在"系统设置 → 大模型配置"页面手动
 * 添加或更换模型而无需重启。
 *
 * <p>取值优先级：数据库 {@code ai.*} 键 → {@link AiProperties}（application.yml 与
 * 环境变量 DEEPSEEK_API_KEY 提供的默认值）。首次启动库中无任何 {@code ai.*} 记录时，
 * 行为与改造前完全一致；一旦在页面保存，数据库配置即接管。</p>
 *
 * <p>刻意不做本地缓存：与统计口径基座一致，改配置后下一次对话请求立即生效，
 * 便于演示"切换模型/密钥"的即时效果。</p>
 */
@Service
@RequiredArgsConstructor
public class AiModelConfigService {

    public static final String KEY_ENABLED = "ai.enabled";
    public static final String KEY_BASE_URL = "ai.base_url";
    public static final String KEY_API_KEY = "ai.api_key";
    public static final String KEY_MODEL = "ai.model";
    public static final String KEY_TIMEOUT = "ai.timeout";
    public static final String KEY_MAX_ROUNDS = "ai.max_rounds";

    /** 配置键统一以 ai. 开头，便于把 AI 相关配置与统计口径键区分 */
    private static final String KEY_PREFIX = "ai.";

    private final SysConfigMapper configMapper;
    private final AiProperties properties;

    // ---------------------------------------------------------------- 生效值读取

    public boolean isEnabled() {
        String v = get(KEY_ENABLED);
        return StringUtils.hasText(v) ? Boolean.parseBoolean(v.trim()) : properties.isEnabled();
    }

    public String getBaseUrl() {
        return firstNonBlank(get(KEY_BASE_URL), properties.getBaseUrl());
    }

    public String getApiKey() {
        return firstNonBlank(get(KEY_API_KEY), properties.getApiKey());
    }

    public String getModel() {
        return firstNonBlank(get(KEY_MODEL), properties.getModel());
    }

    public long getTimeout() {
        String v = get(KEY_TIMEOUT);
        if (StringUtils.hasText(v)) {
            try {
                return Long.parseLong(v.trim());
            } catch (NumberFormatException ignored) {
                // 配置值非法时回退默认，避免一个脏值拖垮整个对话
            }
        }
        return properties.getTimeout();
    }

    public int getMaxRounds() {
        String v = get(KEY_MAX_ROUNDS);
        if (StringUtils.hasText(v)) {
            try {
                return Integer.parseInt(v.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return properties.getMaxRounds();
    }

    /** 是否可用：开关打开且已配置密钥 */
    public boolean isUsable() {
        return isEnabled() && StringUtils.hasText(getApiKey());
    }

    // ---------------------------------------------------------------- 读写视图

    /** 返回当前生效配置的读取视图，密钥只给脱敏尾号 */
    public AiModelConfigView getConfig() {
        AiModelConfigView v = new AiModelConfigView();
        v.setEnabled(isEnabled());
        v.setBaseUrl(getBaseUrl());
        v.setModel(getModel());
        v.setTimeout(getTimeout());
        v.setMaxRounds(getMaxRounds());
        String key = getApiKey();
        v.setHasKey(StringUtils.hasText(key));
        v.setApiKeyMasked(mask(key));
        v.setUsable(isUsable());
        v.setConfigured(hasAnyDbRow());
        return v;
    }

    /** 保存配置：仅写入请求中非空的字段，其余保持原值；密钥留空表示不修改 */
    @Transactional
    public AiModelConfigView update(AiModelConfigUpdate req) {
        validate(req);
        if (req.getEnabled() != null) {
            save(KEY_ENABLED, String.valueOf(req.getEnabled()), "BOOLEAN", "AI 助手总开关");
        }
        if (StringUtils.hasText(req.getBaseUrl())) {
            save(KEY_BASE_URL, req.getBaseUrl().trim(), "STRING", "大模型接口根地址（OpenAI 兼容）");
        }
        if (StringUtils.hasText(req.getModel())) {
            save(KEY_MODEL, req.getModel().trim(), "STRING", "大模型名称");
        }
        if (Boolean.TRUE.equals(req.getClearKey())) {
            delete(KEY_API_KEY);
        } else if (StringUtils.hasText(req.getApiKey())) {
            save(KEY_API_KEY, req.getApiKey().trim(), "STRING", "大模型 API 密钥");
        }
        if (req.getTimeout() != null) {
            save(KEY_TIMEOUT, String.valueOf(req.getTimeout()), "INT", "单次模型调用超时（毫秒）");
        }
        if (req.getMaxRounds() != null) {
            save(KEY_MAX_ROUNDS, String.valueOf(req.getMaxRounds()), "INT", "工具调用轮数上限");
        }
        return getConfig();
    }

    /**
     * 把"表单未保存值 + 当前生效值"合并成一次测试用的连接端点。
     * 用于"测试连接"：先用还没保存的地址/密钥试连通，通过后再点保存。
     */
    public AiEndpoint resolveEndpoint(AiModelConfigUpdate req) {
        return new AiEndpoint(
                StringUtils.hasText(req.getBaseUrl()) ? req.getBaseUrl().trim() : getBaseUrl(),
                StringUtils.hasText(req.getModel()) ? req.getModel().trim() : getModel(),
                StringUtils.hasText(req.getApiKey()) ? req.getApiKey().trim() : getApiKey(),
                req.getTimeout() != null ? req.getTimeout() : getTimeout());
    }

    // ---------------------------------------------------------------- 校验与工具

    private void validate(AiModelConfigUpdate req) {
        if (StringUtils.hasText(req.getBaseUrl())
                && !(req.getBaseUrl().startsWith("http://") || req.getBaseUrl().startsWith("https://"))) {
            throw new BusinessException("接口地址必须以 http:// 或 https:// 开头");
        }
        if (req.getTimeout() != null && req.getTimeout() < 1000) {
            throw new BusinessException("单次调用超时不能小于 1000 毫秒");
        }
        if (req.getMaxRounds() != null && (req.getMaxRounds() < 1 || req.getMaxRounds() > 20)) {
            throw new BusinessException("工具调用轮数需在 1~20 之间");
        }
    }

    private String get(String key) {
        SysConfig config = configMapper.selectOne(
                Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
        return config == null ? null : config.getConfigValue();
    }

    /** 按配置键 upsert：存在则改值并刷新更新时间，不存在则插入 */
    private void save(String key, String value, String valueType, String remark) {
        SysConfig config = configMapper.selectOne(
                Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
        if (config == null) {
            config = new SysConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setValueType(valueType);
            config.setRemark(remark);
            configMapper.insert(config);
        } else {
            config.setConfigValue(value);
            config.setValueType(valueType);
            config.setRemark(remark);
            config.setUpdatedAt(LocalDateTime.now());
            configMapper.updateById(config);
        }
    }

    /** 按配置键删除：用于"清除密钥"——删掉后取值回退到环境变量（通常为空即停用） */
    private void delete(String key) {
        configMapper.delete(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
    }

    private boolean hasAnyDbRow() {
        return configMapper.selectCount(
                Wrappers.<SysConfig>lambdaQuery().likeRight(SysConfig::getConfigKey, KEY_PREFIX)) > 0;
    }

    private String firstNonBlank(String dbValue, String fallback) {
        return StringUtils.hasText(dbValue) ? dbValue.trim() : fallback;
    }

    /** 密钥脱敏：只保留末四位，前段一律 ****，避免页面与日志泄露明文 */
    private String mask(String key) {
        if (!StringUtils.hasText(key)) {
            return null;
        }
        if (key.length() <= 6) {
            return "******";
        }
        return "****" + key.substring(key.length() - 4);
    }
}
