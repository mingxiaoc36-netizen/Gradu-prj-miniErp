package com.warehouse.stocktake.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.stocktake.entity.StocktakeOrderItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface StocktakeOrderItemMapper extends BaseMapper<StocktakeOrderItem> {
}
