package com.warehouse.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 采购单明细
 */
@Data
@TableName("purchase_order_item")
public class PurchaseOrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long purchaseOrderId;

    private Long productId;

    private BigDecimal quantity;

    private BigDecimal unitPrice;

    private BigDecimal lineAmount;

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
