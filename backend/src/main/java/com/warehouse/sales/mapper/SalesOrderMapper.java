package com.warehouse.sales.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.sales.entity.SalesOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 销售单表头表（sales_order，实体 SalesOrder）Mapper。
 *
 * <p>保存销售单的客户、状态、金额等表头信息；明细见 SalesOrderItemMapper。</p>
 */
@Mapper
public interface SalesOrderMapper extends BaseMapper<SalesOrder> {

    /**
     * 加锁查询销售单（必须在 @Transactional 事务内调用）。
     * FOR UPDATE 锁定单据行，防止确认/出库时并发修改同一单据造成状态不一致或重复出库。
     */
    @Select("SELECT * FROM sales_order WHERE id = #{id} FOR UPDATE")
    SalesOrder selectByIdForUpdate(Long id);
}
