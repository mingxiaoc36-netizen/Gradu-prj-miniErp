package com.warehouse.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.inventory.entity.Inventory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface InventoryMapper extends BaseMapper<Inventory> {

    /** 加锁查询库存行（事务内使用） */
    @Select("SELECT * FROM inventory WHERE warehouse_id = #{warehouseId} AND product_id = #{productId} FOR UPDATE")
    Inventory selectForUpdate(@Param("warehouseId") Long warehouseId, @Param("productId") Long productId);

    /** 原子增减库存并递增版本号 */
    @Update("UPDATE inventory SET quantity = quantity + #{delta}, version = version + 1, " +
            "updated_at = CURRENT_TIMESTAMP WHERE id = #{id}")
    int changeQuantity(@Param("id") Long id, @Param("delta") BigDecimal delta);
}
