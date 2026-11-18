package com.warehouse.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存流水：记录每一次库存变动的业务类型、来源单据及变动前后数量，
 * 作为不可修改的审计轨迹，用于追溯和对账（实时库存由本表逐笔累加得出）。
 */
@Data
@TableName("inventory_record")
public class InventoryRecord {

    /** 自增主键，唯一标识一条库存流水 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 流水号，系统生成且全局唯一，便于按单号检索 */
    private String recordNo;

    /** 业务类型：PURCHASE_IN 采购入库 / SALES_OUT 销售出库 / STOCKTAKE_ADJUST 盘点调整 */
    private String bizType;

    /** 来源单据ID：按业务类型分别关联 purchase_order.id / sales_order.id / stocktake_order.id */
    private Long bizOrderId;

    /** 来源单据编号（冗余存储，便于列表直接展示与追溯） */
    private String bizOrderNo;

    /** 来源单据明细ID，与业务类型共同构成唯一约束，防止重复生成流水 */
    private Long bizItemId;

    /** 仓库ID，关联 warehouse.id */
    private Long warehouseId;

    /** 商品ID，关联 product.id */
    private Long productId;

    /** 库存变动量，3 位小数；入库/盘盈为正，出库/盘亏为负 */
    private BigDecimal changeQuantity;

    /** 变动前库存数量，3 位小数，用于还原当时的库存快照 */
    private BigDecimal beforeQuantity;

    /** 变动后库存数量，3 位小数，等于变动前数量加变动量 */
    private BigDecimal afterQuantity;

    /** 操作人ID，关联 sys_user.id */
    private Long operatorId;

    /** 流水发生时间，默认取当前时间，无需业务指定 */
    private LocalDateTime occurredAt;

    /** 备注，记录该笔变动的补充说明（如盘点调整原因） */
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
