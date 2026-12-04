package com.warehouse.analytics.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 经营总量与结构统计结果（方案 S2）。
 *
 * <p>数量类指标一律按单位分组（quantityByUnit）或绑定到具体商品（排行），
 * 不提供"所有商品数量之和"——方案明确要求不把不同计量单位的数量相加。</p>
 */
@Data
public class OverviewData {

    /** 采购侧汇总 */
    private PartySummary purchase;

    /** 销售侧汇总 */
    private PartySummary sales;

    /** 按日序列，无单据的日期补 0，保证图表不跳日 */
    private List<DailyPoint> daily;

    /** 商品排行（按销量） */
    private List<RankItem> topProductsByQuantity;

    /** 商品排行（按销售额） */
    private List<RankItem> topProductsByAmount;

    /** 分类占比（按销售额，跨单位安全） */
    private List<ShareItem> categoryShare;

    /** 供应商 TOP（按采购金额） */
    private List<RankItem> supplierTop;

    /** 客户 TOP（按销售金额） */
    private List<RankItem> customerTop;

    /** 采购或销售的汇总，两侧结构一致便于前端复用 */
    @Data
    public static class PartySummary {

        /** 已完成单据金额合计 */
        private BigDecimal amount;

        /** 已完成单据张数 */
        private long orderCount;

        /** 单均金额 = amount / orderCount，无单据时为 null 而非 0 */
        private BigDecimal avgOrderAmount;

        /** 环比增长率，上期为 0 时为 null */
        private BigDecimal momRate;

        /** 是否存在可对比的上一周期 */
        private boolean hasBaseline;

        /** 按计量单位分组的数量，不跨单位相加 */
        private List<UnitQuantity> quantityByUnit;

        /** 区间日均金额 */
        private BigDecimal dailyAvgAmount;
    }

    /** 某一计量单位下的数量合计 */
    @Data
    public static class UnitQuantity {
        private String unitName;
        private BigDecimal quantity;
    }

    /** 日序列的一个点 */
    @Data
    public static class DailyPoint {
        private LocalDate date;
        private BigDecimal salesAmount;
        private BigDecimal purchaseAmount;
        private long salesOrderCount;
    }

    /** 排行项：商品、供应商、客户共用，按需填充 id/code/unit */
    @Data
    public static class RankItem {
        private Long id;
        private String code;
        private String name;
        private String unitName;
        private BigDecimal quantity;
        private BigDecimal amount;
    }

    /** 占比项，share 为百分比数值（如 32.15 表示 32.15%） */
    @Data
    public static class ShareItem {
        private String name;
        private BigDecimal amount;
        private BigDecimal share;
    }
}
