package com.warehouse.common;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 单据完成回执（方案 §5.2、§5.4）：由<b>持久保存</b>的单据状态、操作人、完成时间、
 * 明细及对应库存流水 ID 组装而成，不另设回执表。
 *
 * <p>关键约束：回执中不包含"当前库存"等可变数据。重复完成时按单据字段与流水记录重建，
 * 不能用当前库存重新拼接——否则同一张单据两次重试会得到不同的回执，幂等就失去意义。</p>
 *
 * <p>盘点单无差异的明细不产生流水，其 {@code recordId} 为空。</p>
 */
@Data
public class CompletionReceipt {

    /** 单据主键 */
    private Long orderId;

    /** 单据编号 */
    private String orderNo;

    /** 完成后的单据状态，固定为 COMPLETED */
    private String status;

    /** 完成操作人 ID */
    private Long operatorId;

    /** 完成操作人姓名，便于回执直接展示 */
    private String operatorName;

    /** 完成时间，取自单据的 completed_at */
    private LocalDateTime completedAt;

    /** 盘点单专用：是否存在差异；采购/销售单为空 */
    private Boolean hasDifference;

    /** 明细回执，逐条对应单据明细 */
    private List<Item> items;

    /**
     * 单条明细的过账结果：变动量、变动后库存与本次产生的流水 ID。
     */
    @Data
    public static class Item {

        /** 商品 ID */
        private Long productId;

        /** 商品编码 */
        private String productCode;

        /** 商品名称 */
        private String productName;

        /** 本次库存变动量：入库为正、出库为负、盘点为实际差异 */
        private BigDecimal changeQuantity;

        /** 变动后的库存数量（来自流水 after_quantity，不是当前库存） */
        private BigDecimal afterQuantity;

        /** 对应库存流水 ID；盘点无差异明细为空 */
        private Long recordId;

        public static Item of(Long productId, BigDecimal changeQuantity, BigDecimal afterQuantity, Long recordId) {
            Item item = new Item();
            item.productId = productId;
            item.changeQuantity = changeQuantity;
            item.afterQuantity = afterQuantity;
            item.recordId = recordId;
            return item;
        }
    }
}
