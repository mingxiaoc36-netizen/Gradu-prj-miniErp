package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 仓库：首版按单仓库设计，记录仓库基本信息；
 * activeStocktakeId 作为持久冻结标记，盘点期间锁定该仓库的出入库操作。
 */
@Data
@TableName("warehouse")
public class Warehouse {

    /** 自增主键，唯一标识一个仓库 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 仓库编码，VARCHAR(30) 且唯一 */
    private String warehouseCode;

    /** 仓库名称，VARCHAR(100) */
    private String warehouseName;

    /** 仓库地址，用于收货与盘点定位 */
    private String address;

    /** 仓库负责人ID，关联 sys_user.id */
    private Long managerId;

    /** 仓库负责人姓名（非数据库字段，list 查询时回填用于界面展示） */
    @TableField(exist = false)
    private String managerName;

    /** 状态：1 启用 / 0 停用；停用后不可作为单据的入库/出库仓库 */
    private Integer status;

    /** 正在进行的盘点单 ID，关联 stocktake_order.id；用于持久冻结仓库 */
    private Long activeStocktakeId;

    /** 建档时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次档案变更时刷新 */
    private LocalDateTime updatedAt;
}
