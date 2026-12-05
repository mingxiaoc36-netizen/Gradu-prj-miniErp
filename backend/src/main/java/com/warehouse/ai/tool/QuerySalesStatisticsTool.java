package com.warehouse.ai.tool;

import com.warehouse.ai.dto.ToolResult;
import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.OverviewData;
import com.warehouse.analytics.service.AnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 销售统计工具：对应经营统计看板的销售/采购总量与结构（方案 §7.2 工具 2）。
 *
 * <p>需要 dashboard 权限。参数先做白名单与边界校验（日期跨度 ≤366 天、排行 ≤20），
 * 校验不过返回 paramError 让模型向用户澄清，而非中断整个对话。</p>
 */
@Component
@RequiredArgsConstructor
public class QuerySalesStatisticsTool extends AbstractAiTool {

    private static final int MAX_SPAN = 366;
    private static final int MAX_LIMIT = 20;

    private final AnalyticsService analyticsService;

    @Override
    public String name() {
        return "querySalesStatistics";
    }

    @Override
    public String description() {
        return "统计已完成采购与销售的金额、单量、日均、商品销量/销售额排行、分类占比与按日趋势。"
                + "只统计已完成的单据，区间左闭右开。";
    }

    @Override
    public String requiredPermission() {
        return "dashboard";
    }

    @Override
    public Map<String, Object> parametersSchema() {
        return schema(Map.of(
                "startDate", prop("string", "统计起点日期 yyyy-MM-dd，留空默认终点前 30 天"),
                "endDate", prop("string", "统计终点日期 yyyy-MM-dd（不含当日），留空默认今天"),
                "limit", prop("integer", "排行条数，1~20，默认 10")));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        LocalDate start;
        LocalDate end;
        try {
            String s = str(args, "startDate");
            String e = str(args, "endDate");
            start = (s == null || s.isEmpty()) ? null : LocalDate.parse(s);
            end = (e == null || e.isEmpty()) ? null : LocalDate.parse(e);
        } catch (DateTimeParseException ex) {
            return ToolResult.paramError("日期格式应为 yyyy-MM-dd");
        }

        Integer limit = intOf(args, "limit");
        if (limit == null) {
            limit = 10;
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            return ToolResult.paramError("排行条数需在 1~20 之间");
        }
        if (start != null && end != null) {
            if (!end.isAfter(start)) {
                return ToolResult.paramError("结束日期必须晚于开始日期");
            }
            if (end.toEpochDay() - start.toEpochDay() > MAX_SPAN) {
                return ToolResult.paramError("统计区间不能超过 " + MAX_SPAN + " 天");
            }
        }

        AnalyticsResponse<OverviewData> resp = analyticsService.overview(start, end, limit);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("asOf", resp.getAsOf().toString());
        payload.put("period", resp.getPeriod());
        payload.put("ruleVersion", resp.getRuleVersion());
        payload.put("data", resp.getData());
        return ToolResult.success(toJson(payload), resp.getAsOf(), resp.getRuleVersion());
    }
}
