package com.warehouse.analytics.service;

import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.InventoryRiskData;
import com.warehouse.analytics.dto.PurchaseSuggestionData;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 采购建议（方案 S4，对应 §7.4）。
 *
 * <p>本服务不查库：直接消费 {@link InventoryRiskService} 在同一次快照里算出的
 * Q / S / U / L / I / 投影结果。两次独立查询之间库存可能变化，会出现
 * "风险页说缺货、建议页说不用补"的自相矛盾，因此这里刻意不重复取数。</p>
 *
 * <p>建议量采用分子式计算，全程不出现除法：
 * N = max(0, U×(L+T) + 30×(S−Q−I))，R = ceil(N/30) 到 0.001。
 * 这样 d = U/30 除不尽时也不会因舍入改变取整方向。</p>
 */
@Service
@RequiredArgsConstructor
public class PurchaseSuggestionService {

    /** 补货周期 T，方案固定 7 天 */
    private static final int COVER_PERIOD_T = 7;

    private static final BigDecimal THIRTY = new BigDecimal("30");

    public static final String BASIS_FORMULA = "FORMULA";
    public static final String BASIS_NO_SALES = "NO_SALES";
    public static final String BASIS_INSUFFICIENT = "INSUFFICIENT";

    public static final String URGENCY_URGENT = "URGENT";
    public static final String URGENCY_NORMAL = "NORMAL";
    public static final String URGENCY_CHASE = "CHASE";
    public static final String URGENCY_NONE = "NONE";

    private final InventoryRiskService riskService;

    /**
     * 生成采购建议。
     *
     * @param productId 可选，指定商品；为空则返回全部商品的建议（含无需动作的）
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AnalyticsResponse<PurchaseSuggestionData> suggest(Long productId) {
        AnalyticsResponse<InventoryRiskData> risk = riskService.inventoryRisk(null, false, null);

        List<PurchaseSuggestionData.Suggestion> items = new ArrayList<>();
        for (InventoryRiskData.RiskItem riskItem : risk.getData().getItems()) {
            if (productId != null && !productId.equals(riskItem.getProductId())) {
                continue;
            }
            items.add(buildSuggestion(riskItem));
        }
        items.sort(Comparator.comparingInt((PurchaseSuggestionData.Suggestion s) -> urgencyOrder(s.getUrgency()))
                .thenComparing(PurchaseSuggestionData.Suggestion::getProductId));

        PurchaseSuggestionData data = new PurchaseSuggestionData();
        data.setCoverPeriod(COVER_PERIOD_T);
        data.setItems(items);

        PurchaseSuggestionData.Summary summary = new PurchaseSuggestionData.Summary();
        summary.setUrgent(count(items, URGENCY_URGENT));
        summary.setNormal(count(items, URGENCY_NORMAL));
        summary.setChase(count(items, URGENCY_CHASE));
        summary.setInsufficient((int) items.stream()
                .filter(s -> BASIS_INSUFFICIENT.equals(s.getBasis())).count());
        data.setSummary(summary);

        return AnalyticsResponse.of(risk.getAsOf(), risk.getPeriod(), risk.getRuleVersion(),
                data, risk.getWarnings());
    }

    private PurchaseSuggestionData.Suggestion buildSuggestion(InventoryRiskData.RiskItem it) {
        PurchaseSuggestionData.Suggestion s = new PurchaseSuggestionData.Suggestion();
        s.setProductId(it.getProductId());
        s.setProductCode(it.getProductCode());
        s.setProductName(it.getProductName());
        s.setUnitName(it.getUnitName());
        s.setQuantity(it.getQuantity());
        s.setMinimumQuantity(it.getMinimumQuantity());
        s.setUnitSales(it.getUnitSales());
        s.setDailySales(it.getDailySales());
        s.setLeadTime(it.getLeadTime());
        s.setLeadTimeSource(it.getLeadTimeSource());
        s.setHorizon(it.getHorizon());
        s.setInTransit(it.getInTransit());
        s.setOverdueInTransitCount(it.getOverdueInTransit() == null ? 0 : it.getOverdueInTransit().size());
        s.setBeyondHorizonInTransitCount(it.getBeyondHorizonInTransit() == null ? 0
                : it.getBeyondHorizonInTransit().size());
        s.setReasons(new ArrayList<>());
        s.setWarnings(new ArrayList<>(it.getWarnings() == null ? List.of() : it.getWarnings()));

        if (it.getFirstNegative() != null) {
            s.setFirstNegativeBucket(it.getFirstNegative().getBucketIndex());
            s.setFirstNegativeQuantity(it.getFirstNegative().getQuantity());
        } else {
            s.setFirstNegativeBucket(0);
            s.setFirstNegativeQuantity(BigDecimal.ZERO.setScale(3));
        }

        String unit = it.getUnitName() == null ? "" : it.getUnitName();
        BigDecimal q = it.getQuantity();
        BigDecimal safe = it.getMinimumQuantity();
        BigDecimal u = it.getUnitSales();
        BigDecimal inTransit = it.getInTransit();
        int span = it.getLeadTime() + COVER_PERIOD_T;

        // 观测不足：不输出算法数量，交由人工判断
        if (!it.isObservable()) {
            s.setBasis(BASIS_INSUFFICIENT);
            s.setUrgency(it.getFirstNegativeInLead() > 0 ? URGENCY_URGENT : URGENCY_NONE);
            s.setTargetStock(null);
            s.setSuggestionQuantity(null);
            s.getReasons().add("观测仅 " + it.getObservedDays() + " 天，不足 30 天，"
                    + "不输出建议采购量，请结合当前库存 " + plain(q) + " 与安全库存 " + plain(safe)
                    + " 人工判断");
            return s;
        }

        // 完整观测但无出库：退化为 max(0, S − Q − I)，仍扣有效在途
        if (u.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal r = safe.subtract(q).subtract(inTransit);
            r = r.compareTo(BigDecimal.ZERO) > 0 ? r.setScale(3, RoundingMode.CEILING)
                    : BigDecimal.ZERO.setScale(3);
            s.setBasis(BASIS_NO_SALES);
            s.setTargetStock(safe.setScale(3, RoundingMode.HALF_UP));
            s.setSuggestionQuantity(r);
            s.setUrgency(r.compareTo(BigDecimal.ZERO) > 0 ? URGENCY_NORMAL : URGENCY_NONE);
            s.getReasons().add("最近 30 天无出库，按 max(0, S − Q − I) 计算：max(0, "
                    + plain(safe) + " − " + plain(q) + " − " + plain(inTransit) + ") = " + plain(r));
            return s;
        }

        // 常规：N = U×(L+T) + 30×(S−Q−I)，R = ceil(N/30)
        BigDecimal target = targetStock(u, safe, span);
        BigDecimal r = suggestionQuantity(u, q, safe, inTransit, span);

        s.setBasis(BASIS_FORMULA);
        s.setTargetStock(target.setScale(3, RoundingMode.HALF_UP));
        s.setSuggestionQuantity(r);
        s.getReasons().add("目标库存 = d×(L+T)+S = " + plain(it.getDailySales()) + "×" + span
                + " + " + plain(safe) + " = " + plain(target));
        s.getReasons().add("建议量 R = max(0, U×(L+T)+30×(S−Q−I)) ÷ 30 = " + plain(r)
                + " " + unit + "（U=" + plain(u) + "，Q=" + plain(q) + "，I=" + plain(inTransit) + "）");

        // 紧急程度：判"补货到货前是否会缺"，而不是"整个覆盖期会不会缺"。
        // 前 L 桶内缺货才叫紧急——那是新下单也来不及挽回的窗口；
        // 超出提前期的缺口只作提示，因为现在补货还能赶上。
        if (it.getFirstNegativeInLead() > 0) {
            int bucket = it.getFirstNegativeInLead();
            BigDecimal shortage = it.getBuckets().get(bucket - 1).getShortage();
            if (r.compareTo(BigDecimal.ZERO) > 0) {
                s.setUrgency(URGENCY_URGENT);
                s.getReasons().add("补货到货前就会缺货：第 " + bucket + " 个 24 小时预计缺 "
                        + plain(shortage) + " " + unit + "，建议今天启动采购");
            } else {
                s.setUrgency(URGENCY_CHASE);
                s.getReasons().add("总量够但会先缺货：第 " + bucket + " 个 24 小时预计缺 "
                        + plain(shortage) + " " + unit
                        + "，R=0 不代表无忧，需催交在途或协调提前到货");
            }
        } else {
            s.setUrgency(r.compareTo(BigDecimal.ZERO) > 0 ? URGENCY_NORMAL : URGENCY_NONE);
            if (it.getFirstNegative() != null) {
                s.getWarnings().add("第 " + it.getFirstNegative().getBucketIndex()
                        + " 个 24 小时（超出提前期后）预计出现缺口 "
                        + plain(it.getFirstNegative().getQuantity()) + " " + unit
                        + "，需在该时点前再次补货");
            }
        }

        s.setFirstNegativeInLead(it.getFirstNegativeInLead());

        // 逾期与覆盖期外的提示已由 S3 写入 warnings，这里只保留计数供前端展示，
        // 不重复追加同样的句子（否则同一提示会出现两次）
        return s;
    }

    /**
     * 建议采购量的纯函数实现，便于单元测试直接覆盖方案 §7.4 的手算样例。
     *
     * <p>N = max(0, U×(L+T) + 30×(S−Q−I))，R = ceil(N/30) 到 0.001。
     * 全式不含除法，避免 d = U/30 除不尽时舍入改变取整方向。
     * U = 0 时退化为 max(0, S−Q−I)，仍扣有效在途。</p>
     *
     * @param u    30 天销量
     * @param q    当前库存
     * @param s    安全库存
     * @param i    有效在途
     * @param span 覆盖期 L+T
     */
    static BigDecimal suggestionQuantity(BigDecimal u, BigDecimal q, BigDecimal s,
                                         BigDecimal i, int span) {
        BigDecimal raw;
        if (u.compareTo(BigDecimal.ZERO) == 0) {
            // 无出库时方案直接取 max(0, S − Q − I)，不除以 30——
            // 这里若跟着分母走会得到 (S−Q−I)/30，建议量被缩小 30 倍
            raw = s.subtract(q).subtract(i);
            return raw.compareTo(BigDecimal.ZERO) <= 0
                    ? BigDecimal.ZERO.setScale(3) : raw.setScale(3, RoundingMode.CEILING);
        }
        raw = u.multiply(BigDecimal.valueOf(span))
                .add(THIRTY.multiply(s.subtract(q).subtract(i)));
        if (raw.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(3);
        }
        return raw.divide(THIRTY, 3, RoundingMode.CEILING);
    }

    /** 目标库存 = d×(L+T)+S，仅用于展示与解释建议量的来源 */
    static BigDecimal targetStock(BigDecimal u, BigDecimal s, int span) {
        return u.multiply(BigDecimal.valueOf(span))
                .divide(THIRTY, 3, RoundingMode.HALF_UP)
                .add(s)
                .setScale(3, RoundingMode.HALF_UP);
    }

    private int count(List<PurchaseSuggestionData.Suggestion> items, String urgency) {
        return (int) items.stream().filter(s -> urgency.equals(s.getUrgency())).count();
    }

    private int urgencyOrder(String urgency) {
        return switch (urgency == null ? "" : urgency) {
            case URGENCY_URGENT -> 0;
            case URGENCY_NORMAL -> 1;
            case URGENCY_CHASE -> 2;
            default -> 3;
        };
    }

    private String plain(BigDecimal v) {
        return v == null ? "—" : v.stripTrailingZeros().toPlainString();
    }
}
