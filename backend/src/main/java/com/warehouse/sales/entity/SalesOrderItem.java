package com.warehouse.sales.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 销售单明细：记录销售单中每个商品的数量、单价与行金额；
 * 同一张单内同一商品只允许一条（唯一约束），出库时据此逐条扣减库存并生成流水。
 */
@Data
@TableName("sales_order_item")
public class SalesOrderItem {

    /** 自增主键，唯一标识一条销售明细 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属销售单ID，关联 sales_order.id */
    private Long salesOrderId;

    /** 商品ID，关联 product.id，与销售单ID共同构成唯一约束 */
    private Long productId;

    /** 销售数量，3 位小数，校验必须大于 0，出库时校验库存是否充足 */
    private BigDecimal quantity;

    /** 销售单价，2 位小数，参考商品档案的销售价但可在单据中调整 */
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
