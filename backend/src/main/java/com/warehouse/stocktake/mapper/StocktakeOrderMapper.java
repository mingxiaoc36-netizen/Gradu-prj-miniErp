package com.warehouse.stocktake.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.stocktake.entity.StocktakeOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 盘点单表头表（stocktake_order，实体 StocktakeOrder）Mapper。
 *
 * <p>保存盘点单的仓库、状态等表头信息；明细见 StocktakeOrderItemMapper。</p>
 */
@Mapper
public interface StocktakeOrderMapper extends BaseMapper<StocktakeOrder> {

    /**
     * 加锁查询盘点单（必须在 @Transactional 事务内调用）。
     * FOR UPDATE 锁定单据行，防止盘点确认时并发修改同一单据状态。
     */
    @Select("SELECT * FROM stocktake_order WHERE id = #{id} FOR UPDATE")
    StocktakeOrder selectByIdForUpdate(Long id);
}
