package com.warehouse.analytics.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 统计分析的统一响应包装（方案 S1）。
 *
 * <p>每个统计结果都必须带齐四件套：分析时点 asOf、统计区间 period、
 * 规则版本 ruleVersion、口径提示 warnings。前端不显示这些信息就违反了
 * 方案"展示统计周期、单位和数据时点"的验收要求。</p>
 *
 * @param <T> 具体数据体，如 OverviewData / InventoryRiskData
 */
@Data
public class AnalyticsResponse<T> {

    /** 快照时点，表示本次结果反映的是这一时刻的数据 */
    private LocalDateTime asOf;

    /** 统计区间（左闭右开），与 asOf 一起构成可复算的前提 */
    private Period period;

    /** 规则版本号，口径常量变更时递增 */
    private String ruleVersion;

    /** 业务数据 */
    private T data;

    /** 口径提示：默认值、数据不足、无对比基准等需要用户知情的情况 */
    private List<String> warnings;

    public static <T> AnalyticsResponse<T> of(LocalDateTime asOf, Period period,
                                              String ruleVersion, T data, List<String> warnings) {
        AnalyticsResponse<T> r = new AnalyticsResponse<>();
        r.asOf = asOf;
        r.period = period;
        r.ruleVersion = ruleVersion;
        r.data = data;
        r.warnings = warnings;
        return r;
    }

    /**
     * 统计区间。方案规定左闭右开 [start 00:00, end 00:00)，
     * 因此结束日的单据不计入——前端展示时需明确写成"至 end 前一日"。
     */
    @Data
    public static class Period {

        /** 区间起点（含） */
        private LocalDate start;

        /** 区间终点（不含） */
        private LocalDate end;

        /** 区间自然日天数，用于日均与环比分母 */
        private int days;

        public static Period of(LocalDate start, LocalDate end) {
            Period p = new Period();
            p.start = start;
            p.end = end;
            p.days = (int) (end.toEpochDay() - start.toEpochDay());
            return p;
        }
    }
}
