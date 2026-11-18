package com.warehouse.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.purchase.entity.PurchaseOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 采购单表头表（purchase_order，实体 PurchaseOrder）Mapper。
 *
 * <p>保存采购单的供应商、状态、金额等表头信息；明细见 PurchaseOrderItemMapper。</p>
 */
@Mapper
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrder> {

    /**
     * 加锁查询采购单（必须在 @Transactional 事务内调用）。
     * FOR UPDATE 锁定单据行，防止确认/完成等操作与并发请求同时修改同一单据状态。
     */
    @Select("SELECT * FROM purchase_order WHERE id = #{id} FOR UPDATE")
    PurchaseOrder selectByIdForUpdate(Long id);
}
