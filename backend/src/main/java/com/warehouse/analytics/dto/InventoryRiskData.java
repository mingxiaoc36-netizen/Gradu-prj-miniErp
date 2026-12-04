package com.warehouse.analytics.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 库存状态与风险诊断结果（方案 S3，对应 §7.3）。
 *
 * <p>三层信息：当前水位（Q/S）、动销状态（U/d/可售天数/滞销天数）、
 * 逐日投影（提前期 + 在途 + 缺口 + 风险等级）。前两层是静态事实，
 * 第三层才是动态判断，全部数字都可从 Q、S、U、L、在途复算。</p>
 */
@Data
public class InventoryRiskData {

    /** 可靠数据起点，观测判定的下限 */
    private LocalDate reliableDataStart;

    /** 逐品诊断结果 */
    private List<RiskItem> items;

    /** 低库存清单（Q ≤ S），与 items[].lowStock 同口径 */
    private List<RiskItem> lowStock;

    /** 滞销清单（距最后出库 ≥ 阈值且观测充分） */
    private List<RiskItem> slowMoving;

    /** 观测不足清单，单独分组，避免与滞销混为一谈 */
    private List<RiskItem> insufficient;

    /** 风险计数汇总，便于看板直接展示 */
    private Summary summary;

    /** 滞销判定的阈值天数，随结果返回以便前端说明 */
    private int slowMovingDays;

    @Data
    public static class Summary {
        private int high;
        private int medium;
        private int low;
        private int insufficient;
        private int slowMoving;
    }

    /** 单个商品的完整诊断 */
    @Data
    public static class RiskItem {

        private Long productId;
        private String productCode;
        private String productName;
        private String unitName;

        /** 当前库存 Q */
        private BigDecimal quantity;

        /** 安全库存 S（取 inventory.minimum_quantity） */
        private BigDecimal minimumQuantity;

        /** 是否低于或等于安全线（Q ≤ S） */
        private boolean lowStock;

        /** 30 天完成出库量 U */
        private BigDecimal unitSales;

        /** 日均销量 d = U / 30，保留 4 位便于展示但不参与边界计算 */
        private BigDecimal dailySales;

        /** 可售天数 Q / d，d = 0 时为 null */
        private BigDecimal coverDays;

        /** 最后一次完成出库时间，从无出库为 null */
        private LocalDateTime lastSaleAt;

        /** 距最后一次出库的天数，无出库时为 null */
        private Long daysSinceLastSale;

        /** 观测是否充分（观测天数 ≥ 30） */
        private boolean observable;

        /** 已观测天数，用于解释"为什么判定数据不足" */
        private long observedDays;

        /** 观测起点 = max(商品创建时间, 可靠数据起点) */
        private LocalDate observeStart;

        /** 采购提前期 L（天） */
        private int leadTime;

        /** L 的来源：SAMPLE 实测 / DEFAULT 默认值 */
        private String leadTimeSource;

        /** 参与 L 计算的样本数 */
        private int leadTimeSamples;

        /** 覆盖期 H = L + 7 */
        private int horizon;

        /** 有效在途 I（预计到货落在覆盖期内且日期不早于今天） */
        private BigDecimal inTransit;

        /** 逾期在途清单：承诺日期早于今天仍未入库，不抵扣建议量 */
        private List<TransitInfo> overdueInTransit;

        /** 覆盖期外在途清单：到货筒超过 H，本期不抵扣 */
        private List<TransitInfo> beyondHorizonInTransit;

        /** 到期信息缺失的在途清单 */
        private List<TransitInfo> missingDateInTransit;

        /** 逐日投影，长度 = H */
        private List<Bucket> buckets;

        /** 首次低于或等于安全库存的位置 */
        private BucketRef firstBelowSafety;

        /** 首次出现缺货（预计库存为负）的位置 */
        private BucketRef firstNegative;

        /** 前 L 桶内首次缺货的桶序号，0 表示未出现 */
        private int firstNegativeInLead;

        /** 前 L 桶内首次跌破安全线的桶序号，0 表示未出现 */
        private int firstBelowSafetyInLead;

        /** 前 L 桶内最低的到货前预计库存，用于解释"低风险"的余量 */
        private BigDecimal minBeforeInLead;

        /** 超出提前期后首次跌破安全线的桶序号，0 表示没有；单独提示，不参与分级 */
        private int laterShortageBucket;

        /** 风险等级：HIGH / MEDIUM / LOW / DATA_INSUFFICIENT */
        private String riskLevel;

        /** 风险原因的可读说明，前端直接展示 */
        private List<String> riskReasons;

        /** 该商品的补充提示（默认提前期、无出库记录等） */
        private List<String> warnings;
    }

    /** 一张在途采购单的到货信息 */
    @Data
    public static class TransitInfo {
        private Long orderId;
        private String orderNo;
        private BigDecimal quantity;
        private LocalDate expectedArrivalDate;

        /** 到货桶序号，日期缺失或超出覆盖期时为 null */
        private Integer arrivalBucket;
    }

    /** 投影中的一个 24 小时桶 */
    @Data
    public static class Bucket {

        /** 桶序号，1 表示随后第 1 个 24 小时 */
        private int index;

        /** 该桶需求消耗后、到货前的预计库存 */
        private BigDecimal beforeArrival;

        /** 该桶末计入到货后的预计库存 */
        private BigDecimal afterArrival;

        /** 该桶末到货量 */
        private BigDecimal arrivals;

        /** 该桶的累计缺口（beforeArrival 为负时取其绝对值，否则 0） */
        private BigDecimal shortage;
    }

    /** 指向某个桶的数量结论 */
    @Data
    public static class BucketRef {
        private int bucketIndex;
        private BigDecimal quantity;
    }
}
