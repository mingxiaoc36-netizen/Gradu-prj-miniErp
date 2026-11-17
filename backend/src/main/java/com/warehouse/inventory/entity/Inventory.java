package com.warehouse.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 实时库存
 */
@Data
@TableName("inventory")
public class Inventory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long warehouseId;

    private Long productId;

    private BigDecimal quantity;

    private BigDecimal minimumQuantity;

    private Integer version;

    private LocalDateTime updatedAt;

    /** 商品编码（非数据库字段） */
    @TableField(exist = false)
    private String productCode;

    /** 商品名称（非数据库字段） */
    @TableField(exist = false)
    private String productName;

    /** 单位（非数据库字段） */
    @TableField(exist = false)
    private String unitName;

    /** 分类名称（非数据库字段） */
    @TableField(exist = false)
    private String categoryName;
}
