package com.warehouse.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.purchase.entity.PurchaseOrderItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 采购单明细表（purchase_order_item，实体 PurchaseOrderItem）Mapper。
 *
 * <p>保存采购单的商品、数量、单价等明细行，仅提供 BaseMapper 通用 CRUD。</p>
 */
@Mapper
public interface PurchaseOrderItemMapper extends BaseMapper<PurchaseOrderItem> {
}
