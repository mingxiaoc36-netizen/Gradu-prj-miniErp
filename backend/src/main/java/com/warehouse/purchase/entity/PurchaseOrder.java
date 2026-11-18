package com.warehouse.purchase.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 采购单表头：记录一次向供应商采购业务的主信息（供应商、入库仓库、日期、金额、
 * 状态与操作留痕），具体商品见 items；确认后入库会按明细生成库存流水。
 */
@Data
@TableName("purchase_order")
public class PurchaseOrder {

    /** 自增主键，唯一标识一张采购单 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 采购单号，VARCHAR(40) 且唯一，系统生成 */
    private String orderNo;

    /** 客户端幂等键，VARCHAR(64) 且唯一，相同键重复提交只创建一条记录 */
    private String clientRequestId;

    /** 供应商ID，关联 supplier.id */
    private Long supplierId;

    /** 入库仓库ID，关联 warehouse.id */
    private Long warehouseId;

    /** 单据日期，即业务发生的采购日期 */
    private LocalDate orderDate;

    /** 预计到货日期，可为空；确认时必填 */
    private LocalDate expectedArrivalDate;

    /** 单据状态：DRAFT 草稿 / CONFIRMED 已确认 / COMPLETED 已完成（已入库）/ CANCELLED 已取消 */
    private String status;

    /** 单据总金额，2 位小数，等于各明细行金额之和 */
    private BigDecimal totalAmount;

    /** 乐观锁版本号，编辑/确认/完成时校验防止并发覆盖 */
    private Integer version;

    /** 创建人ID，关联 sys_user.id */
    private Long createdBy;

    /** 确认人ID，关联 sys_user.id；DRAFT 时为 null */
    private Long confirmedBy;

    /** 确认时间，DRAFT 时为 null */
    private LocalDateTime confirmedAt;

    /** 完成入库操作人ID，关联 sys_user.id；未完成时 null */
    private Long completedBy;

    /** 完成入库时间，未完成时 null */
    private LocalDateTime completedAt;

    /** 取消操作人ID，关联 sys_user.id；未取消时 null */
    private Long cancelledBy;

    /** 取消时间，未取消时 null */
    private LocalDateTime cancelledAt;

    /** 取消原因，VARCHAR(500)，取消时填写 */
    private String cancelReason;

    /** 备注，记录补充说明 */
    private String remark;

    /** 建单时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次单据变更时刷新 */
    private LocalDateTime updatedAt;

    /** 供应商名称（非数据库字段） */
    @TableField(exist = false)
    private String supplierName;

    /** 创建人姓名（非数据库字段） */
    @TableField(exist = false)
    private String createdByName;

    /** 明细列表（非数据库字段） */
    @TableField(exist = false)
    private List<PurchaseOrderItem> items;
}
