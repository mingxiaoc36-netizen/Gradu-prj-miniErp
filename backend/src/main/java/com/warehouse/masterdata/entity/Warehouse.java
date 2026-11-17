package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 仓库
 */
@Data
@TableName("warehouse")
public class Warehouse {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String warehouseCode;

    private String warehouseName;

    private String address;

    private Long managerId;

    private Integer status;

    /** 正在进行的盘点单 ID，用于持久冻结 */
    private Long activeStocktakeId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
