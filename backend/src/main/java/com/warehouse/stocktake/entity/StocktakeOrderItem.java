package com.warehouse.stocktake.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 盘点单明细
 */
@Data
@TableName("stocktake_order_item")
public class StocktakeOrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long stocktakeOrderId;

    private Long productId;

    /** 账面数量（快照） */
    private BigDecimal bookQuantity;

    /** 实盘数量（未录入为 null，允许为 0） */
    private BigDecimal actualQuantity;

    /** 差异数量 = 实际 - 账面 */
    private BigDecimal differenceQuantity;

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
