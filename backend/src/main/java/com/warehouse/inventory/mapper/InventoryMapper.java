package com.warehouse.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.inventory.entity.Inventory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * 库存表（inventory，实体 Inventory）Mapper。
 *
 * <p>除继承 BaseMapper 的通用 CRUD 外，提供两个供出入库业务在事务内使用的关键方法：
 * 行级锁查询与原子数量变更，用于解决并发下的库存超卖/覆盖问题。</p>
 */
@Mapper
public interface InventoryMapper extends BaseMapper<Inventory> {

    /**
     * 加锁查询库存行（必须在 @Transactional 事务内调用）。
     * FOR UPDATE 对该行加排他锁，直到事务结束才释放，
     * 保证同一仓库+商品在事务内不会被其他事务同时修改，避免并发扣减导致库存计算错误。
     */
    @Select("SELECT * FROM inventory WHERE warehouse_id = #{warehouseId} AND product_id = #{productId} FOR UPDATE")
    Inventory selectForUpdate(@Param("warehouseId") Long warehouseId, @Param("productId") Long productId);

    /**
     * 原子增减库存并递增版本号：
     * quantity = quantity + delta 由数据库单条 UPDATE 完成读-改-写，
     * 并发下不会因两个事务各自读到旧值再回写而相互覆盖；delta 为正表示入库、为负表示出库。
     * version 递增用于乐观锁/变更追踪，updated_at 同步刷新。
     */
    @Update("UPDATE inventory SET quantity = quantity + #{delta}, version = version + 1, " +
            "updated_at = CURRENT_TIMESTAMP WHERE id = #{id}")
    int changeQuantity(@Param("id") Long id, @Param("delta") BigDecimal delta);
}
