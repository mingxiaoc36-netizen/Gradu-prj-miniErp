package com.warehouse.analytics.service;

import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.OverviewData;
import com.warehouse.analytics.mapper.AnalyticsMapper;
import com.warehouse.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 经营总量与结构统计（方案 S2）。
 *
 * <p>口径集中在这里，不散落到 Controller 或前端：只统计 COMPLETED、
 * 按 completed_at 归入 [start, end)、金额逐行两位后求和、数量按单位分组。</p>
 *
 * <p>快照一致性：整个方法在只读事务内执行，MySQL 的 REPEATABLE READ 能保证
 * 多次查询看到同一份快照。H2 的隔离实现与 InnoDB 不完全一致，因此这里
 * 尽量把查询合并到一次调用内完成，并且不做任何写操作。</p>
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    /** 首版单仓库：统计范围由服务端确定，不接受前端传入仓库 ID */
    private static final long WAREHOUSE_ID = 1L;

    /** 区间最大跨度，方案限定 366 天 */
    private static final int MAX_SPAN_DAYS = 366;

    /** 默认统计窗口天数（含零销量日） */
    private static final int DEFAULT_WINDOW_DAYS = 30;

    /** 排行默认与最大条数 */
    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 20;

    private final AnalyticsMapper analyticsMapper;
    private final AnalyticsConfigService configService;

    /**
     * 经营统计总览：采购/销售汇总、日序列、商品排行、分类占比、上下游 TOP。
     *
     * @param startDate 区间起点（含），为空则取 endDate 前 30 天
     * @param endDate   区间终点（不含），为空则取今天
     * @param limit     排行条数，1~20，默认 10
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnalyticsResponse<OverviewData> overview(LocalDate startDate, LocalDate endDate, Integer limit) {
        LocalDateTime asOf = LocalDateTime.now(AnalyticsConfigService.ZONE);
        LocalDate end = endDate != null ? endDate : asOf.toLocalDate();
        LocalDate start = startDate != null ? startDate : end.minusDays(DEFAULT_WINDOW_DAYS);
        validatePeriod(start, end);

        int topN = limit == null ? DEFAULT_LIMIT : Math.min(Math.max(limit, 1), MAX_LIMIT);
        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = end.atStartOfDay();

        List<String> warnings = new ArrayList<>();
        if (!configService.hasRuleVersion()) {
            warnings.add("未配置统计规则版本（analytics.rule_version），已按 v1 处理");
        }

        OverviewData data = new OverviewData();
        data.setSales(buildSummary(true, from, to, start, end, warnings));
        data.setPurchase(buildSummary(false, from, to, start, end, warnings));
        data.setDaily(buildDaily(from, to, start, end));
        data.setTopProductsByQuantity(toRankItems(
                analyticsMapper.topProductsByQuantity(WAREHOUSE_ID, from, to, topN)));
        data.setTopProductsByAmount(toRankItems(
                analyticsMapper.topProductsByAmount(WAREHOUSE_ID, from, to, topN)));
        data.setCategoryShare(buildCategoryShare(from, to));
        data.setSupplierTop(toRankItems(analyticsMapper.supplierTop(WAREHOUSE_ID, from, to, topN)));
        data.setCustomerTop(toRankItems(analyticsMapper.customerTop(WAREHOUSE_ID, from, to, topN)));

        if (data.getSales().getOrderCount() == 0 && data.getPurchase().getOrderCount() == 0) {
            warnings.add("所选区间内没有已完成的采购或销售单据，图表将为空");
        }

        return AnalyticsResponse.of(asOf, AnalyticsResponse.Period.of(start, end),
                configService.getRuleVersion(), data, warnings);
    }

    /**
     * 汇总某侧（采购或销售）的金额、单量、单均与环比。
     *
     * <p>环比的上期取相同长度的前一段区间；上期为 0 时不给 100% 或 ∞，
     * 而是标记 hasBaseline=false 并提示，避免把"从零开始"读成"暴涨"。</p>
     */
    private OverviewData.PartySummary buildSummary(boolean sales, LocalDateTime from, LocalDateTime to,
                                                   LocalDate start, LocalDate end, List<String> warnings) {
        Map<String, Object> current = sales
                ? analyticsMapper.salesSummary(WAREHOUSE_ID, from, to)
                : analyticsMapper.purchaseSummary(WAREHOUSE_ID, from, to);

        long days = Math.max(1, end.toEpochDay() - start.toEpochDay());
        LocalDate prevStart = start.minusDays(days);
        Map<String, Object> previous = sales
                ? analyticsMapper.salesSummary(WAREHOUSE_ID, prevStart.atStartOfDay(), from)
                : analyticsMapper.purchaseSummary(WAREHOUSE_ID, prevStart.atStartOfDay(), from);

        BigDecimal amount = dec(current, "amount");
        long count = num(current, "orderCount");

        OverviewData.PartySummary summary = new OverviewData.PartySummary();
        summary.setAmount(scale(amount));
        summary.setOrderCount(count);
        summary.setAvgOrderAmount(count == 0 ? null
                : amount.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP));
        summary.setDailyAvgAmount(scale(amount.divide(BigDecimal.valueOf(days), 4, RoundingMode.HALF_UP)));

        BigDecimal prevAmount = dec(previous, "amount");
        if (prevAmount.compareTo(BigDecimal.ZERO) == 0) {
            summary.setHasBaseline(false);
            summary.setMomRate(null);
            if (count > 0) {
                warnings.add((sales ? "销售" : "采购") + "上期（" + prevStart + " 至 " + start
                        + " 前一日）无已完成单据，本期环比无对比基准");
            }
        } else {
            summary.setHasBaseline(true);
            summary.setMomRate(amount.subtract(prevAmount)
                    .divide(prevAmount, 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP));
        }

        List<Map<String, Object>> unitRows = sales
                ? analyticsMapper.salesQuantityByUnit(WAREHOUSE_ID, from, to)
                : analyticsMapper.purchaseQuantityByUnit(WAREHOUSE_ID, from, to);
        List<OverviewData.UnitQuantity> quantities = new ArrayList<>();
        for (Map<String, Object> row : unitRows) {
            OverviewData.UnitQuantity q = new OverviewData.UnitQuantity();
            q.setUnitName(str(row, "unitName"));
            q.setQuantity(scale(dec(row, "quantity")));
            quantities.add(q);
        }
        summary.setQuantityByUnit(quantities);
        return summary;
    }

    /** 按日补齐序列：区间内每一天都要有点，无单据的日期填 0，图表才不会跳日 */
    private List<OverviewData.DailyPoint> buildDaily(LocalDateTime from, LocalDateTime to,
                                                     LocalDate start, LocalDate end) {
        Map<LocalDate, OverviewData.DailyPoint> points = new LinkedHashMap<>();
        for (LocalDate d = start; d.isBefore(end); d = d.plusDays(1)) {
            OverviewData.DailyPoint p = new OverviewData.DailyPoint();
            p.setDate(d);
            p.setSalesAmount(BigDecimal.ZERO.setScale(2));
            p.setPurchaseAmount(BigDecimal.ZERO.setScale(2));
            points.put(d, p);
        }
        for (Map<String, Object> row : analyticsMapper.salesDaily(WAREHOUSE_ID, from, to)) {
            OverviewData.DailyPoint p = points.get(toLocalDate(row.get("d")));
            if (p != null) {
                p.setSalesAmount(scale(dec(row, "amount")));
                p.setSalesOrderCount(num(row, "orderCount"));
            }
        }
        for (Map<String, Object> row : analyticsMapper.purchaseDaily(WAREHOUSE_ID, from, to)) {
            OverviewData.DailyPoint p = points.get(toLocalDate(row.get("d")));
            if (p != null) {
                p.setPurchaseAmount(scale(dec(row, "amount")));
            }
        }
        return new ArrayList<>(points.values());
    }

    /** 分类占比：分母为区间销售总额，占比保留两位百分比 */
    private List<OverviewData.ShareItem> buildCategoryShare(LocalDateTime from, LocalDateTime to) {
        List<Map<String, Object>> rows = analyticsMapper.categoryShare(WAREHOUSE_ID, from, to);
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> row : rows) {
            total = total.add(dec(row, "amount"));
        }
        List<OverviewData.ShareItem> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            OverviewData.ShareItem item = new OverviewData.ShareItem();
            BigDecimal amount = dec(row, "amount");
            item.setName(str(row, "name"));
            item.setAmount(scale(amount));
            item.setShare(total.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO.setScale(2)
                    : amount.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP));
            list.add(item);
        }
        return list;
    }

    /** 把聚合行转成排行项，字段名兼容商品、供应商、客户三种来源 */
    private List<OverviewData.RankItem> toRankItems(List<Map<String, Object>> rows) {
        List<OverviewData.RankItem> list = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            OverviewData.RankItem item = new OverviewData.RankItem();
            Object id = first(row, "productId", "supplierId", "customerId");
            item.setId(id instanceof Number n ? n.longValue() : null);
            item.setCode(str(row, firstKey(row, "productCode", "supplierCode", "customerCode")));
            item.setName(str(row, firstKey(row, "productName", "supplierName", "customerName")));
            item.setUnitName(str(row, "unitName"));
            item.setQuantity(scale(dec(row, "quantity")));
            item.setAmount(scale(dec(row, "amount")));
            list.add(item);
        }
        return list;
    }

    private void validatePeriod(LocalDate start, LocalDate end) {
        if (end.isBefore(start) || end.isEqual(start)) {
            throw new BusinessException("统计结束日期必须晚于开始日期");
        }
        if (end.toEpochDay() - start.toEpochDay() > MAX_SPAN_DAYS) {
            throw new BusinessException("统计区间不能超过 " + MAX_SPAN_DAYS + " 天");
        }
    }

    // 以下取值方法统一委托给 AnalyticsValues，与风险诊断服务共用同一套
    // 列名兼容与精度规则，避免两处口径出现细微差异

    private Object raw(Map<String, Object> row, String key) {
        return AnalyticsValues.raw(row, key);
    }

    private BigDecimal dec(Map<String, Object> row, String key) {
        return AnalyticsValues.dec(row, key);
    }

    private long num(Map<String, Object> row, String key) {
        return AnalyticsValues.num(row, key);
    }

    private String str(Map<String, Object> row, String key) {
        return AnalyticsValues.str(row, key);
    }

    private Object first(Map<String, Object> row, String... keys) {
        for (String k : keys) {
            Object v = raw(row, k);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private String firstKey(Map<String, Object> row, String... keys) {
        for (String k : keys) {
            if (raw(row, k) != null) {
                return k;
            }
        }
        return keys[0];
    }

    private LocalDate toLocalDate(Object v) {
        if (v instanceof Date d) {
            return d.toLocalDate();
        }
        if (v instanceof LocalDate d) {
            return d;
        }
        return LocalDate.parse(v.toString().substring(0, 10));
    }

    private BigDecimal scale(BigDecimal v) {
        return AnalyticsValues.money(v);
    }
}
