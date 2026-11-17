package com.warehouse.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存流水
 */
@Data
@TableName("inventory_record")
public class InventoryRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String recordNo;

    private String bizType;

    private Long bizOrderId;

    private String bizOrderNo;

    private Long bizItemId;

    private Long warehouseId;

    private Long productId;

    private BigDecimal changeQuantity;

    private BigDecimal beforeQuantity;

    private BigDecimal afterQuantity;

    private Long operatorId;

    private LocalDateTime occurredAt;

    private String remark;

    /** 商品编码（非数据库字段） */
    @TableField(exist = false)
    private String productCode;

    /** 商品名称（非数据库字段） */
    @TableField(exist = false)
    private String productName;

    /** 单位（非数据库字段） */
    @TableField(exist = false)
    private String unitName;

    /** 操作人姓名（非数据库字段） */
    @TableField(exist = false)
    private String operatorName;
}
