package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品档案（SKU 主数据）：记录编码、条码、分类、规格、单位与进销价，
 * 是采购/销售明细及库存流水共同引用的基础对象。
 */
@Data
@TableName("product")
public class Product {

    /** 自增主键，唯一标识一个商品 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商品编码，VARCHAR(50) 且唯一，业务上识别商品的编号 */
    private String productCode;

    /** 商品条码，VARCHAR(50) 且唯一，可为空；用于扫码识别 */
    private String barcode;

    /** 商品名称，VARCHAR(150) */
    private String productName;

    /** 商品分类ID，关联 product_category.id */
    private Long categoryId;

    /** 规格型号，描述商品的规格参数以区分同名商品 */
    private String specification;

    /** 计量单位，如"件""箱""kg" */
    private String unitName;

    /** 采购单价，2 位小数；作为采购单明细的默认参考价 */
    private BigDecimal purchasePrice;

    /** 销售单价，2 位小数；作为销售单明细的默认参考价 */
    private BigDecimal salePrice;

    /** 状态：1 启用 / 0 停用；停用后不可再被新单据引用 */
    private Integer status;

    /** 建档时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次档案变更时刷新 */
    private LocalDateTime updatedAt;

    /** 分类名称（非数据库字段，查询时填充） */
    @TableField(exist = false)
    private String categoryName;
}
