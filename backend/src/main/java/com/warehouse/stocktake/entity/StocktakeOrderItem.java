package com.warehouse.stocktake.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 盘点单明细：记录盘点商品在开始盘点时的账面数量快照、录入的实盘数量及差异；
 * 完成盘点时按差异过账调整库存，差异为 0 的明细仍保留作为盘点记录。
 */
@Data
@TableName("stocktake_order_item")
public class StocktakeOrderItem {

    /** 自增主键，唯一标识一条盘点明细 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属盘点单ID，关联 stocktake_order.id */
    private Long stocktakeOrderId;

    /** 商品ID，关联 product.id，与盘点单ID共同构成唯一约束 */
    private Long productId;

    /** 账面数量（快照） */
    private BigDecimal bookQuantity;

    /** 实盘数量（未录入为 null，允许为 0） */
    private BigDecimal actualQuantity;

    /** 差异数量 = 实际 - 账面 */
    private BigDecimal differenceQuantity;

    /** 明细创建时间，开始盘点生成快照时写入 */
    private LocalDateTime createdAt;

    /** 商品编码（非数据库字段） */
    @TableField(exist = false)
    private String productCode;

    /** 商品名称（非数据库字段） */
    @TableField(exist = false)
    private String productName;

    /** 单位（非数据库字段） */
    @TableField(exist = false)
    private String unitName;
}
