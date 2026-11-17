package com.warehouse.sales.entity;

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
 * 销售单表头
 */
@Data
@TableName("sales_order")
public class SalesOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private String clientRequestId;

    private Long customerId;

    private Long warehouseId;

    private LocalDate orderDate;

    private String status;

    private BigDecimal totalAmount;

    private Integer version;

    private Long createdBy;

    private Long confirmedBy;

    private LocalDateTime confirmedAt;

    private Long completedBy;

    private LocalDateTime completedAt;

    private Long cancelledBy;

    private LocalDateTime cancelledAt;

    private String cancelReason;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 客户名称（非数据库字段） */
    @TableField(exist = false)
    private String customerName;

    /** 创建人姓名（非数据库字段） */
    @TableField(exist = false)
    private String createdByName;

    /** 明细列表（非数据库字段） */
    @TableField(exist = false)
    private List<SalesOrderItem> items;
}
