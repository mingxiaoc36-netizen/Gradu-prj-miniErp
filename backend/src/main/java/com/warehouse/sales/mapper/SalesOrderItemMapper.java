package com.warehouse.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.sales.entity.SalesOrderItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 销售单明细表（sales_order_item，实体 SalesOrderItem）Mapper。
 *
 * <p>保存销售单的商品、数量、单价等明细行，仅提供 BaseMapper 通用 CRUD。</p>
 */
@Mapper
public interface SalesOrderItemMapper extends BaseMapper<SalesOrderItem> {
}
