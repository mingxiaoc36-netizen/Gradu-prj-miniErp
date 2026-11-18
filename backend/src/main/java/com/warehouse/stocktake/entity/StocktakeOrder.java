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
 * 盘点单表头：记录一次仓库盘点业务的主信息（仓库、日期、状态与操作留痕）；
 * 开始盘点时冻结仓库并生成账面快照，完成时按实盘差异过账调整库存。
 */
@Data
@TableName("stocktake_order")
public class StocktakeOrder {

    /** 自增主键，唯一标识一张盘点单 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 盘点单号，VARCHAR(40) 且唯一，系统生成 */
    private String stocktakeNo;

    /** 客户端幂等键，VARCHAR(64) 且唯一，相同键重复提交只创建一条记录 */
    private String clientRequestId;

    /** 盘点仓库ID，关联 warehouse.id；盘点是按仓库维度进行的 */
    private Long warehouseId;

    /** 盘点日期，即业务安排的盘点日期 */
    private LocalDate stocktakeDate;

    /** 盘点状态：DRAFT 草稿 / COUNTING 盘点中（仓库已冻结、可录实盘）/ COMPLETED 已完成（差异已过账）/ CANCELLED 已取消 */
    private String status;

    /** 乐观锁版本号，开始/完成/取消时校验防止并发覆盖 */
    private Integer version;

    /** 创建人ID，关联 sys_user.id */
    private Long createdBy;

    /** 开始盘点操作人ID，关联 sys_user.id；DRAFT 时为 null */
    private Long startedBy;

    /** 开始盘点时间，DRAFT 时为 null */
    private LocalDateTime startedAt;

    /** 完成盘点操作人ID，关联 sys_user.id；未完成时 null */
    private Long completedBy;

    /** 完成盘点时间，未完成时 null */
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

    /** 创建人姓名（非数据库字段） */
    @TableField(exist = false)
    private String createdByName;

    /** 明细列表（非数据库字段） */
    @TableField(exist = false)
    private List<StocktakeOrderItem> items;
}
