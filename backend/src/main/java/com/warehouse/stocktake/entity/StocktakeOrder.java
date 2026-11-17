package com.warehouse.stocktake.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 盘点单表头
 */
@Data
@TableName("stocktake_order")
public class StocktakeOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String stocktakeNo;

    private String clientRequestId;

    private Long warehouseId;

    private LocalDate stocktakeDate;

    private String status;

    private Integer version;

    private Long createdBy;

    private Long startedBy;

    private LocalDateTime startedAt;

    private Long completedBy;

    private LocalDateTime completedAt;

    private Long cancelledBy;

    private LocalDateTime cancelledAt;

    private String cancelReason;

    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 创建人姓名（非数据库字段） */
    @TableField(exist = false)
    private String createdByName;

    /** 明细列表（非数据库字段） */
    @TableField(exist = false)
    private List<StocktakeOrderItem> items;
}
