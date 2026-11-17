package com.warehouse.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.sales.entity.SalesOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SalesOrderMapper extends BaseMapper<SalesOrder> {

    @Select("SELECT * FROM sales_order WHERE id = #{id} FOR UPDATE")
    SalesOrder selectByIdForUpdate(Long id);
}
