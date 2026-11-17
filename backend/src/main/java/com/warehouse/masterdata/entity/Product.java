package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品
 */
@Data
@TableName("product")
public class Product {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String productCode;

    private String barcode;

    private String productName;

    private Long categoryId;

    private String specification;

    private String unitName;

    private BigDecimal purchasePrice;

    private BigDecimal salePrice;

    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 分类名称（非数据库字段，查询时填充） */
    @TableField(exist = false)
    private String categoryName;
}
