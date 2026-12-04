package com.warehouse.analytics.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 采购建议结果（方案 S4，对应 §7.4）。
 *
 * <p>建议量 R 的含义必须被准确理解：它是补足整个覆盖期总量所需的采购量，
 * 不代表能挡住眼前缺货。因此每条建议同时给出"到货前是否已经缺货"，
 * 以及紧急程度，避免用户看到 R = 0 就认为高枕无忧。</p>
 */
@Data
public class PurchaseSuggestionData {

    /** 建议条目，按紧急程度排序 */
    private List<Suggestion> items;

    /** 计数汇总 */
    private Summary summary;

    /** 补货周期 T，随结果返回以便复算 */
    private int coverPeriod;

    @Data
    public static class Summary {
        /** 已缺货且需要补货 */
        private int urgent;
        /** 需要补货但尚未缺货 */
        private int normal;
        /** 总量够但到货前会缺货，需要催交 */
        private int chase;
        /** 观测不足，不输出算法建议量 */
        private int insufficient;
    }

    /** 单个商品的采购建议 */
    @Data
    public static class Suggestion {

        private Long productId;
        private String productCode;
        private String productName;
        private String unitName;

        /** 当前库存 Q */
        private BigDecimal quantity;

        /** 安全库存 S */
        private BigDecimal minimumQuantity;

        /** 30 天销量 U 与日均 d */
        private BigDecimal unitSales;
        private BigDecimal dailySales;

        /** 提前期 L 及来源 */
        private int leadTime;
        private String leadTimeSource;

        /** 覆盖期 H = L + T */
        private int horizon;

        /** 有效在途 I */
        private BigDecimal inTransit;

        /** 目标库存 = d × (L + T) + S */
        private BigDecimal targetStock;

        /** 建议采购量 R；观测不足时为 null */
        private BigDecimal suggestionQuantity;

        /** 计算依据：FORMULA 公式 / NO_SALES 无出库退化式 / INSUFFICIENT 数据不足 */
        private String basis;

        /** 紧急程度：URGENT 已缺货 / NORMAL 需补货 / CHASE 只需催交 / NONE 无需动作 */
        private String urgency;

        /** 预计首次缺货的桶序号（全覆盖期），0 表示覆盖期内不缺 */
        private int firstNegativeBucket;

        /** 前 L 桶内首次缺货的桶序号，0 表示补货到货前不会缺 */
        private int firstNegativeInLead;

        /** 预计首次缺货量 */
        private BigDecimal firstNegativeQuantity;

        /** 逾期在途张数，需催交 */
        private int overdueInTransitCount;

        /** 覆盖期外在途张数 */
        private int beyondHorizonInTransitCount;

        /** 计算依据的可读说明 */
        private List<String> reasons;

        /** 数据层面的提示 */
        private List<String> warnings;
    }
}
