package com.warehouse.stocktake.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.stocktake.entity.StocktakeOrderItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 盘点单明细表（stocktake_order_item，实体 StocktakeOrderItem）Mapper。
 *
 * <p>保存每个商品的系统数量与实盘数量等明细行，仅提供 BaseMapper 通用 CRUD。</p>
 */
@Mapper
public interface StocktakeOrderItemMapper extends BaseMapper<StocktakeOrderItem> {
}
