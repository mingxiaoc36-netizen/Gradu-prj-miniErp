package com.warehouse.masterdata.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 仓库概况聚合结果：用于仓库管理页顶部概况卡，
 * 汇总该仓库当前的库存商品种类、库存总量与低库存商品数。
 */
@Data
public class WarehouseOverview {

    /** 库存商品种类数（该仓库下有库存记录的商品数量） */
    private Long productKindCount;

    /** 库存总量（所有商品数量之和，保留 3 位小数） */
    private BigDecimal totalQuantity;

    /** 低库存商品数（库存量 ≤ 最低库存且最低库存大于 0） */
    private Long lowStockCount;
}
