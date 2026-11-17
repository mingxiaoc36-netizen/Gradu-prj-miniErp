package com.warehouse.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.purchase.entity.PurchaseOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 采购单表头 Mapper
 */
@Mapper
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrder> {

    /** 加锁查询采购单（事务内使用） */
    @Select("SELECT * FROM purchase_order WHERE id = #{id} FOR UPDATE")
    PurchaseOrder selectByIdForUpdate(Long id);
}
