package com.warehouse.analytics.service;

import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.InventoryRiskData;
import com.warehouse.analytics.mapper.AnalyticsMapper;
import com.warehouse.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 库存状态与风险诊断（方案 S3，对应 §7.3）。
 *
 * <p>三层结论：
 * <ol>
 *   <li>水位：当前库存 Q 与安全库存 S 的直接比较（静态，不含时间维度）</li>
 *   <li>动销：30 天销量 U、日均 d、可售天数、距最后出库天数、观测是否充分</li>
 *   <li>投影：按提前期 L 与在途到货，逐 24 小时推演预计库存，得出首次低于安全线与首次缺货的位置</li>
 * </ol>
 *
 * <p>精度处理：日均销量 d = U/30 往往除不尽，若直接用四舍五入后的 d 参与
 * 缺口比较，会在边界上把"刚好够"判成"缺"或反之。因此投影全程用
 * "数量 × 30" 的整数尺度运算（bScaled = P − U，比较用 bScaled ≤ 30S），
 * 只在输出时除以 30 并保留 3 位。</p>
 */
@Service
@RequiredArgsConstructor
public class InventoryRiskService {

    private static final long WAREHOUSE_ID = 1L;

    /** 需求观测窗口，分母固定 30 天且含零销量日 */
    private static final int WINDOW_DAYS = 30;

    /** 补货覆盖周期 T */
    private static final int COVER_PERIOD_T = 7;

    /** 无采购样本时的默认提前期 */
    private static final int DEFAULT_LEAD_TIME = 5;

    /** 提前期样本回溯窗口 */
    private static final int LEAD_TIME_LOOKBACK_DAYS = 90;

    /** 滞销默认阈值与上限 */
    private static final int DEFAULT_SLOW_DAYS = 60;
    private static final int MAX_SLOW_DAYS = 180;

    /** 投影用的尺度常量：所有量都乘以 30，避免 d 的舍入误差 */
    private static final BigDecimal THIRTY = new BigDecimal("30");

    public static final String LEVEL_HIGH = "HIGH";
    public static final String LEVEL_MEDIUM = "MEDIUM";
    public static final String LEVEL_LOW = "LOW";
    public static final String LEVEL_INSUFFICIENT = "DATA_INSUFFICIENT";

    private final AnalyticsMapper analyticsMapper;
    private final AnalyticsConfigService configService;

    /**
     * 库存风险诊断。
     *
     * @param keyword       可选，按商品编码或名称模糊匹配
     * @param onlyLowStock  可选，为 true 时只返回 Q ≤ S 的商品
     * @param slowMovingDays 可选，滞销阈值天数，默认 60，上限 180
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnalyticsResponse<InventoryRiskData> inventoryRisk(String keyword, Boolean onlyLowStock,
                                                              Integer slowMovingDays) {
        LocalDateTime asOf = LocalDateTime.now(AnalyticsConfigService.ZONE);
        LocalDate today = asOf.toLocalDate();
        LocalDate reliableStart = configService.getReliableDataStart();
        LocalDate windowStart = today.minusDays(WINDOW_DAYS);

        int slowDays = slowMovingDays == null ? DEFAULT_SLOW_DAYS
                : Math.min(Math.max(slowMovingDays, 1), MAX_SLOW_DAYS);

        List<String> warnings = new ArrayList<>();
        if (!configService.hasRuleVersion()) {
            warnings.add("未配置统计规则版本（analytics.rule_version），已按 v1 处理");
        }

        // 一次快照内取齐全部原料，后续计算不碰数据库
        List<Map<String, Object>> baseRows = analyticsMapper.riskBaseRows(WAREHOUSE_ID);
        Map<Long, BigDecimal> unitSales = toQuantityMap(
                analyticsMapper.salesQuantityInWindow(WAREHOUSE_ID, windowStart.atStartOfDay(),
                        today.atStartOfDay()));
        Map<Long, LocalDateTime> lastSales = toTimeMap(analyticsMapper.lastSaleByProduct(WAREHOUSE_ID));
        Map<Long, List<Double>> leadSamples = toLeadSamples(
                analyticsMapper.leadTimeSamples(WAREHOUSE_ID,
                        today.minusDays(LEAD_TIME_LOOKBACK_DAYS).atStartOfDay()));
        Map<Long, List<Map<String, Object>>> openPurchases = toGroup(analyticsMapper.openPurchaseRows(WAREHOUSE_ID));

        List<InventoryRiskData.RiskItem> items = new ArrayList<>();
        for (Map<String, Object> row : baseRows) {
            InventoryRiskData.RiskItem item = buildItem(row, asOf, today, reliableStart, windowStart,
                    unitSales, lastSales, leadSamples, openPurchases, slowDays);
            if (!matches(item, keyword, onlyLowStock)) {
                continue;
            }
            items.add(item);
        }

        items.sort(Comparator.comparingInt((InventoryRiskData.RiskItem i) -> levelOrder(i.getRiskLevel()))
                .thenComparing(InventoryRiskData.RiskItem::getProductId));

        InventoryRiskData data = new InventoryRiskData();
        data.setReliableDataStart(reliableStart);
        data.setSlowMovingDays(slowDays);
        data.setItems(items);
        data.setLowStock(items.stream().filter(InventoryRiskData.RiskItem::isLowStock).toList());
        data.setSlowMoving(items.stream()
                .filter(i -> i.isObservable() && i.getDaysSinceLastSale() != null
                        && i.getDaysSinceLastSale() >= slowDays)
                .toList());
        data.setInsufficient(items.stream().filter(i -> !i.isObservable()).toList());

        InventoryRiskData.Summary summary = new InventoryRiskData.Summary();
        summary.setHigh(count(items, LEVEL_HIGH));
        summary.setMedium(count(items, LEVEL_MEDIUM));
        summary.setLow(count(items, LEVEL_LOW));
        summary.setInsufficient(count(items, LEVEL_INSUFFICIENT));
        summary.setSlowMoving(data.getSlowMoving().size());
        data.setSummary(summary);

        if (items.isEmpty()) {
            warnings.add("没有匹配的库存记录");
        }

        return AnalyticsResponse.of(asOf, AnalyticsResponse.Period.of(windowStart, today),
                configService.getRuleVersion(), data, warnings);
    }

    // ---------------------------------------------------------------- 单商品诊断

    private InventoryRiskData.RiskItem buildItem(Map<String, Object> row, LocalDateTime asOf, LocalDate today,
                                                 LocalDate reliableStart, LocalDate windowStart,
                                                 Map<Long, BigDecimal> unitSales,
                                                 Map<Long, LocalDateTime> lastSales,
                                                 Map<Long, List<Double>> leadSamples,
                                                 Map<Long, List<Map<String, Object>>> openPurchases,
                                                 int slowDays) {
        Long productId = AnalyticsValues.num(row, "productId") == 0 ? null
                : (long) AnalyticsValues.num(row, "productId");
        BigDecimal q = AnalyticsValues.quantity(AnalyticsValues.dec(row, "quantity"));
        BigDecimal s = AnalyticsValues.quantity(AnalyticsValues.dec(row, "minimumQuantity"));
        BigDecimal u = AnalyticsValues.quantity(unitSales.getOrDefault(productId, BigDecimal.ZERO));

        InventoryRiskData.RiskItem item = new InventoryRiskData.RiskItem();
        item.setProductId(productId);
        item.setProductCode(AnalyticsValues.str(row, "productCode"));
        item.setProductName(AnalyticsValues.str(row, "productName"));
        item.setUnitName(AnalyticsValues.str(row, "unitName"));
        item.setQuantity(q);
        item.setMinimumQuantity(s);
        item.setLowStock(q.compareTo(s) <= 0);
        item.setUnitSales(u);
        item.setWarnings(new ArrayList<>());
        item.setRiskReasons(new ArrayList<>());
        item.setOverdueInTransit(new ArrayList<>());
        item.setBeyondHorizonInTransit(new ArrayList<>());
        item.setMissingDateInTransit(new ArrayList<>());

        // 观测充分性：起点取商品上架时间与可靠数据起点的较晚者
        LocalDateTime createdAt = AnalyticsValues.dateTime(row, "productCreatedAt");
        LocalDate createdDate = createdAt == null ? reliableStart : createdAt.toLocalDate();
        LocalDate observeStart = createdDate.isAfter(reliableStart) ? createdDate : reliableStart;
        long observedDays = Math.max(0, ChronoUnit.DAYS.between(observeStart, today));
        item.setObserveStart(observeStart);
        item.setObservedDays(observedDays);
        item.setObservable(observedDays >= WINDOW_DAYS);

        // 动销：d 仅用于展示，边界判断走 ×30 尺度
        BigDecimal d = u.divide(BigDecimal.valueOf(WINDOW_DAYS), 6, RoundingMode.HALF_UP);
        item.setDailySales(d.setScale(4, RoundingMode.HALF_UP));
        item.setCoverDays(u.compareTo(BigDecimal.ZERO) > 0
                ? q.multiply(BigDecimal.valueOf(WINDOW_DAYS)).divide(u, 2, RoundingMode.HALF_UP)
                : null);

        LocalDateTime lastSaleAt = lastSales.get(productId);
        item.setLastSaleAt(lastSaleAt);
        long daysSince = lastSaleAt == null
                ? observedDays
                : Math.max(0, ChronoUnit.DAYS.between(lastSaleAt.toLocalDate(), today));
        item.setDaysSinceLastSale(daysSince);

        // 提前期
        List<Double> samples = leadSamples.getOrDefault(productId, List.of());
        item.setLeadTimeSamples(samples.size());
        if (samples.isEmpty()) {
            item.setLeadTime(DEFAULT_LEAD_TIME);
            item.setLeadTimeSource("DEFAULT");
            item.getWarnings().add("无可用采购样本，提前期按默认 " + DEFAULT_LEAD_TIME + " 天计算");
        } else {
            double avg = samples.stream().mapToDouble(Double::doubleValue).average().orElse(DEFAULT_LEAD_TIME);
            item.setLeadTime(Math.max(1, (int) Math.ceil(avg)));
            item.setLeadTimeSource("SAMPLE");
        }
        item.setHorizon(item.getLeadTime() + COVER_PERIOD_T);

        // 在途分类与到货桶
        Map<Integer, BigDecimal> arrivals = new HashMap<>();
        BigDecimal inTransit = BigDecimal.ZERO;
        for (Map<String, Object> po : openPurchases.getOrDefault(productId, List.of())) {
            InventoryRiskData.TransitInfo info = new InventoryRiskData.TransitInfo();
            info.setOrderId((long) AnalyticsValues.num(po, "orderId"));
            info.setOrderNo(AnalyticsValues.str(po, "orderNo"));
            info.setQuantity(AnalyticsValues.quantity(AnalyticsValues.dec(po, "quantity")));
            LocalDate expected = AnalyticsValues.date(po, "expectedArrivalDate");
            info.setExpectedArrivalDate(expected);

            if (expected == null) {
                info.setArrivalBucket(null);
                item.getMissingDateInTransit().add(info);
            } else if (expected.isBefore(today)) {
                info.setArrivalBucket(null);
                item.getOverdueInTransit().add(info);
            } else {
                int bucket = arrivalBucket(asOf, expected);
                info.setArrivalBucket(bucket);
                if (bucket > item.getHorizon()) {
                    item.getBeyondHorizonInTransit().add(info);
                } else {
                    inTransit = inTransit.add(info.getQuantity());
                    arrivals.merge(bucket, info.getQuantity(), BigDecimal::add);
                }
            }
        }
        item.setInTransit(AnalyticsValues.quantity(inTransit));
        if (!item.getOverdueInTransit().isEmpty()) {
            item.getWarnings().add(item.getOverdueInTransit().size()
                    + " 张在途采购已逾期（超过预计到货日仍未入库），不抵扣建议量，需催交");
        }
        if (!item.getBeyondHorizonInTransit().isEmpty()) {
            item.getWarnings().add(item.getBeyondHorizonInTransit().size()
                    + " 张在途采购预计到货超出覆盖期，本期不抵扣");
        }

        // 逐日投影
        project(item, q, s, u, arrivals);

        // 风险等级
        grade(item, q, s, u, slowDays);
        return item;
    }

    /**
     * 逐 24 小时投影。全程用 ×30 尺度，避免 d = U/30 的舍入影响边界判定。
     *
     * <p>p[0] = Q；b[k] = p[k−1] − d（消耗后、到货前）；
     * p[k] = b[k] + A[k]（桶末计入到货）。投影允许为负，仅表示累计缺口，
     * 不写回真实库存。</p>
     */
    private void project(InventoryRiskData.RiskItem item, BigDecimal q, BigDecimal s, BigDecimal u,
                         Map<Integer, BigDecimal> arrivals) {
        List<InventoryRiskData.Bucket> buckets = new ArrayList<>();
        BigDecimal scaled = q.multiply(THIRTY);
        int horizon = item.getHorizon();
        int leadTime = item.getLeadTime();
        BigDecimal sScaled = s.multiply(THIRTY);

        BigDecimal minBeforeInLead = null;
        int firstNegInLead = 0;
        int firstBelowInLead = 0;
        int laterShortageBucket = 0;

        for (int k = 1; k <= horizon; k++) {
            BigDecimal arrival = arrivals.getOrDefault(k, BigDecimal.ZERO);
            BigDecimal beforeScaled = scaled.subtract(u);
            BigDecimal afterScaled = beforeScaled.add(arrival.multiply(THIRTY));

            InventoryRiskData.Bucket bucket = new InventoryRiskData.Bucket();
            bucket.setIndex(k);
            bucket.setArrivals(AnalyticsValues.quantity(arrival));
            bucket.setBeforeArrival(beforeScaled.divide(THIRTY, 3, RoundingMode.HALF_UP));
            bucket.setAfterArrival(afterScaled.divide(THIRTY, 3, RoundingMode.HALF_UP));
            bucket.setShortage(beforeScaled.compareTo(BigDecimal.ZERO) < 0
                    ? beforeScaled.abs().divide(THIRTY, 3, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(3));
            buckets.add(bucket);

            if (k <= leadTime) {
                if (firstNegInLead == 0 && beforeScaled.compareTo(BigDecimal.ZERO) < 0) {
                    firstNegInLead = k;
                }
                if (firstBelowInLead == 0 && beforeScaled.compareTo(sScaled) <= 0) {
                    firstBelowInLead = k;
                }
                if (minBeforeInLead == null || beforeScaled.compareTo(minBeforeInLead) < 0) {
                    minBeforeInLead = beforeScaled;
                }
            } else if (laterShortageBucket == 0 && beforeScaled.compareTo(sScaled) <= 0) {
                // 超出提前期后出现的缺口：即使现在下单也来不及，必须单独标注
                laterShortageBucket = k;
            }

            if (item.getFirstNegative() == null && beforeScaled.compareTo(BigDecimal.ZERO) < 0) {
                InventoryRiskData.BucketRef ref = new InventoryRiskData.BucketRef();
                ref.setBucketIndex(k);
                ref.setQuantity(beforeScaled.abs().divide(THIRTY, 3, RoundingMode.HALF_UP));
                item.setFirstNegative(ref);
            }
            if (item.getFirstBelowSafety() == null && beforeScaled.compareTo(sScaled) <= 0) {
                InventoryRiskData.BucketRef ref = new InventoryRiskData.BucketRef();
                ref.setBucketIndex(k);
                ref.setQuantity(beforeScaled.divide(THIRTY, 3, RoundingMode.HALF_UP));
                item.setFirstBelowSafety(ref);
            }

            scaled = afterScaled;
        }

        item.setBuckets(buckets);
        item.setFirstNegativeInLead(firstNegInLead);
        item.setFirstBelowSafetyInLead(firstBelowInLead);
        item.setMinBeforeInLead(minBeforeInLead == null ? null
                : minBeforeInLead.divide(THIRTY, 3, RoundingMode.HALF_UP));
        item.setLaterShortageBucket(laterShortageBucket);
    }

    /** 风险等级：观测不足优先，其次按前 L 桶的缺口情况分三级 */
    private void grade(InventoryRiskData.RiskItem item, BigDecimal q, BigDecimal s, BigDecimal u, int slowDays) {
        if (!item.isObservable()) {
            item.setRiskLevel(LEVEL_INSUFFICIENT);
            item.getRiskReasons().add("商品上架仅 " + item.getObservedDays()
                    + " 天（自 " + item.getObserveStart() + "），不足 " + WINDOW_DAYS
                    + " 天，不输出日均销量、可售天数与动态风险等级");
            return;
        }

        // 完整观测但无出库：不做除法，按静态水位判断
        if (u.compareTo(BigDecimal.ZERO) == 0) {
            boolean low = q.compareTo(s) <= 0;
            item.setRiskLevel(low ? LEVEL_MEDIUM : LEVEL_LOW);
            item.getRiskReasons().add("最近 " + WINDOW_DAYS + " 天无出库，无法证明未来无需求");
            if (low) {
                item.getRiskReasons().add("当前库存 " + q.stripTrailingZeros().toPlainString()
                        + " 不高于安全库存 " + s.stripTrailingZeros().toPlainString()
                        + "，按静态低库存计为中风险");
            }
            return;
        }

        int neg = item.getFirstNegativeInLead();
        int below = item.getFirstBelowSafetyInLead();
        if (neg > 0) {
            item.setRiskLevel(LEVEL_HIGH);
            BigDecimal shortage = item.getBuckets().get(neg - 1).getShortage();
            item.getRiskReasons().add("提前期第 " + neg + " 个 24 小时预计库存为负，缺 "
                    + shortage.stripTrailingZeros().toPlainString() + " " + safeUnit(item)
                    + "，补货到货前就会断");
        } else if (below > 0) {
            item.setRiskLevel(LEVEL_MEDIUM);
            item.getRiskReasons().add("提前期第 " + below + " 个 24 小时预计库存降至安全库存以下（"
                    + item.getBuckets().get(below - 1).getBeforeArrival().stripTrailingZeros().toPlainString()
                    + " ≤ " + s.stripTrailingZeros().toPlainString() + "）");
        } else {
            item.setRiskLevel(LEVEL_LOW);
            item.getRiskReasons().add("提前期内最低预计库存 "
                    + (item.getMinBeforeInLead() == null ? "—"
                    : item.getMinBeforeInLead().stripTrailingZeros().toPlainString())
                    + "，高于安全库存 " + s.stripTrailingZeros().toPlainString());
        }

        // 超出提前期的缺口单独提示，避免"提前期内安全"被读成"整个覆盖期安全"
        int later = item.getLaterShortageBucket();
        if (later > 0) {
            item.getWarnings().add("第 " + later + " 个 24 小时（超出提前期后）预计库存也会跌破安全线，"
                    + "即便现在下单也无法及时到货");
        }

        // 滞销提示与低库存提示
        if (item.getDaysSinceLastSale() != null && item.getDaysSinceLastSale() >= slowDays) {
            item.getRiskReasons().add("已 " + item.getDaysSinceLastSale() + " 天没有完成出库，属滞销");
        }
        if (item.isLowStock()) {
            item.getRiskReasons().add("当前库存 " + q.stripTrailingZeros().toPlainString()
                    + " 不高于安全库存 " + s.stripTrailingZeros().toPlainString());
        }
    }

    // ---------------------------------------------------------------- 工具方法

    /**
     * 到货桶：预计到货日按"日末到货"处理，映射到随后的第几个 24 小时。
     * 不把承诺日期当成已到货，宁可多算不到 24 小时的延迟。
     */
    private int arrivalBucket(LocalDateTime asOf, LocalDate expected) {
        LocalDateTime availableAt = expected.plusDays(1).atStartOfDay();
        long minutes = Duration.between(asOf, availableAt).toMinutes();
        int bucket = (int) Math.ceil(minutes / (24.0 * 60));
        return Math.max(1, bucket);
    }

    private boolean matches(InventoryRiskData.RiskItem item, String keyword, Boolean onlyLowStock) {
        if (Boolean.TRUE.equals(onlyLowStock) && !item.isLowStock()) {
            return false;
        }
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String kw = keyword.trim().toLowerCase(Locale.ROOT);
        return (item.getProductCode() != null && item.getProductCode().toLowerCase(Locale.ROOT).contains(kw))
                || (item.getProductName() != null && item.getProductName().toLowerCase(Locale.ROOT).contains(kw));
    }

    private String safeUnit(InventoryRiskData.RiskItem item) {
        return item.getUnitName() == null ? "" : item.getUnitName();
    }

    private int count(List<InventoryRiskData.RiskItem> items, String level) {
        return (int) items.stream().filter(i -> level.equals(i.getRiskLevel())).count();
    }

    private int levelOrder(String level) {
        return switch (level == null ? "" : level) {
            case LEVEL_HIGH -> 0;
            case LEVEL_MEDIUM -> 1;
            case LEVEL_LOW -> 2;
            default -> 3;
        };
    }

    private Map<Long, BigDecimal> toQuantityMap(List<Map<String, Object>> rows) {
        Map<Long, BigDecimal> map = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            long pid = AnalyticsValues.num(row, "productId");
            map.put(pid, AnalyticsValues.quantity(AnalyticsValues.dec(row, "quantity")));
        }
        return map;
    }

    private Map<Long, LocalDateTime> toTimeMap(List<Map<String, Object>> rows) {
        Map<Long, LocalDateTime> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long pid = AnalyticsValues.num(row, "productId");
            LocalDateTime ts = AnalyticsValues.dateTime(row, "lastSaleAt");
            if (ts != null) {
                map.put(pid, ts);
            }
        }
        return map;
    }

    /**
     * 提前期样本：一单对一个商品只算一个样本（SQL 已 DISTINCT），
     * 耗时异常的记录直接排除，避免个别错录数据把均值拉偏。
     */
    private Map<Long, List<Double>> toLeadSamples(List<Map<String, Object>> rows) {
        Map<Long, List<Double>> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long pid = AnalyticsValues.num(row, "productId");
            LocalDateTime confirmed = AnalyticsValues.dateTime(row, "confirmedAt");
            LocalDateTime completed = AnalyticsValues.dateTime(row, "completedAt");
            if (confirmed == null || completed == null) {
                continue;
            }
            double days = Duration.between(confirmed, completed).toMinutes() / (24.0 * 60);
            if (days <= 0 || days > LEAD_TIME_LOOKBACK_DAYS) {
                continue;
            }
            map.computeIfAbsent(pid, k -> new ArrayList<>()).add(days);
        }
        return map;
    }

    private Map<Long, List<Map<String, Object>>> toGroup(List<Map<String, Object>> rows) {
        Map<Long, List<Map<String, Object>>> map = new HashMap<>();
        for (Map<String, Object> row : rows) {
            long pid = AnalyticsValues.num(row, "productId");
            map.computeIfAbsent(pid, k -> new ArrayList<>()).add(row);
        }
        return map;
    }
}
