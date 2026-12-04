package com.warehouse.analytics.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.analytics.entity.SysConfig;
import com.warehouse.analytics.mapper.SysConfigMapper;
import com.warehouse.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 统计口径基座（对应方案 S1）：集中读取可靠数据起点与规则版本，供后续各统计服务引用。
 *
 * <p>不做本地缓存是刻意的：答辩演示需要现场改 reliable_data_start 后立刻看到
 * "观测不足"判定翻转，缓存会让配置改动延迟生效。单行查询开销可忽略。</p>
 */
@Service
@RequiredArgsConstructor
public class AnalyticsConfigService {

    /** 统计时区，方案要求固定 Asia/Shanghai，不随服务器时区漂移 */
    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /** 可靠数据起点：早于此日期的流水不参与需求推断 */
    public static final String KEY_RELIABLE_START = "analytics.reliable_data_start";

    /** 规则版本号：口径常量变更时递增，随分析结果返回以便追溯 */
    public static final String KEY_RULE_VERSION = "analytics.rule_version";

    private final SysConfigMapper configMapper;

    /**
     * 读取可靠数据起点（观测起点下限）。
     *
     * <p>缺失时直接报错而不是默认取"今天"——默认今天会把所有商品都判成观测不足，
     * 表面上"没有错误"，实际让整个风险分析失去意义。</p>
     */
    public LocalDate getReliableDataStart() {
        String value = get(KEY_RELIABLE_START);
        if (!StringUtils.hasText(value)) {
            throw new BusinessException("统计配置缺失：" + KEY_RELIABLE_START + "，请在系统配置中设置");
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new BusinessException("统计配置格式错误：" + KEY_RELIABLE_START + " 应为 yyyy-MM-dd");
        }
    }

    /** 读取规则版本号；缺失时按 v1 处理，由调用方在 warnings 中提示 */
    public String getRuleVersion() {
        String value = get(KEY_RULE_VERSION);
        return StringUtils.hasText(value) ? value.trim() : "v1";
    }

    /** 规则版本是否来自显式配置 */
    public boolean hasRuleVersion() {
        return StringUtils.hasText(get(KEY_RULE_VERSION));
    }

    private String get(String key) {
        SysConfig config = configMapper.selectOne(
                Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
        return config == null ? null : config.getConfigValue();
    }
}
