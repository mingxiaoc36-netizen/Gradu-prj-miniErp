package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.Warehouse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 仓库表（warehouse，实体 Warehouse）Mapper。
 *
 * <p>仓库是主数据，同时在出入库/盘点中作为被锁定的资源，避免盘点冻结与出入库操作并发冲突。</p>
 */
@Mapper
public interface WarehouseMapper extends BaseMapper<Warehouse> {

    /**
     * 加锁查询仓库（必须在 @Transactional 事务内调用）。
     * FOR UPDATE 对仓库行加排他锁，控制盘点冻结与出入库的互斥，
     * 保证同一仓库在事务内状态一致。
     */
    @Select("SELECT * FROM warehouse WHERE id = #{id} FOR UPDATE")
    Warehouse selectForUpdate(Long id);

    /**
     * 写入/清除盘点冻结标记。<b>必须用显式 UPDATE，不能用 updateById</b>：
     * MyBatis-Plus 的 updateById 默认忽略 null 字段，{@code setActiveStocktakeId(null)}
     * 会被静默丢弃，导致盘点完成后"解冻"实际没有写库、仓库永久处于冻结状态。
     *
     * @param warehouseId 仓库主键
     * @param stocktakeId 正在进行的盘点单 ID；传 null 表示解冻
     * @return 影响行数
     */
    @Update("UPDATE warehouse SET active_stocktake_id = #{stocktakeId}, updated_at = CURRENT_TIMESTAMP " +
            "WHERE id = #{warehouseId}")
    int updateActiveStocktake(@Param("warehouseId") Long warehouseId, @Param("stocktakeId") Long stocktakeId);
}
