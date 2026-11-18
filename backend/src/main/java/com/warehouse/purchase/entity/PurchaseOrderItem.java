package com.warehouse.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 采购单明细：记录采购单中每个商品的数量、单价与行金额；
 * 同一张单内同一商品只允许一条（唯一约束），入库时据此逐条生成库存流水。
 */
@Data
@TableName("purchase_order_item")
public class PurchaseOrderItem {

    /** 自增主键，唯一标识一条采购明细 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属采购单ID，关联 purchase_order.id */
    private Long purchaseOrderId;

    /** 商品ID，关联 product.id，与采购单ID共同构成唯一约束 */
    private Long productId;

    /** 采购数量，3 位小数，校验必须大于 0 */
    private BigDecimal quantity;

    /** 采购单价，2 位小数，参考商品档案的采购价但可在单据中调整 */
    private BigDecimal unitPrice;

    /** 行金额，2 位小数，等于数量 × 单价 */
    private BigDecimal lineAmount;

    /** 明细创建时间，随单据草稿保存时生成 */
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
