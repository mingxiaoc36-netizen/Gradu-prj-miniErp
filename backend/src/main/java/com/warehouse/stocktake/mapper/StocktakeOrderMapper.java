package com.warehouse.stocktake.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.stocktake.entity.StocktakeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StocktakeOrderMapper extends BaseMapper<StocktakeOrder> {

    @Select("SELECT * FROM stocktake_order WHERE id = #{id} FOR UPDATE")
    StocktakeOrder selectByIdForUpdate(Long id);
}
