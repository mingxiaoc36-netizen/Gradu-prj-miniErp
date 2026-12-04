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
 * <p>并发控制口径（方案 §5.4、§6.5）：库存数量的变更一律通过<b>单条 UPDATE 在数据库内完成读-改-写</b>，
 * 而不是"先查出来、在应用里算好、再整行写回"。原因有二：
 * 1）先查再写在并发下存在覆盖窗口，两人各自读到旧值再回写就会丢失更新；
 * 2）整行写回会把 quantity 之外的无关字段（如 minimum_quantity）一并覆盖。</p>
 *
 * <p>本类不依赖 MyBatis-Plus 的乐观锁插件：插件只在实体标注 {@code @Version} 时生效，
 * 而本项目的并发保护由"行锁取基准值 + 带条件的原子更新"共同保证，语句本身即为不变式。</p>
 */
@Mapper
public interface InventoryMapper extends BaseMapper<Inventory> {

    /**
     * 加锁查询库存行（必须在 @Transactional 事务内调用）。
     * FOR UPDATE 对该行加排他锁直到事务结束，
     * 用途是取得"变动前库存"这一流水基准值，保证 before + change = after 成立。
     */
    @Select("SELECT * FROM inventory WHERE warehouse_id = #{warehouseId} AND product_id = #{productId} FOR UPDATE")
    Inventory selectForUpdate(@Param("warehouseId") Long warehouseId, @Param("productId") Long productId);

    /**
     * 原子增减库存并递增版本号（入库、盘盈等"不会导致负库存"的场景）。
     * quantity = quantity + delta 由数据库单条 UPDATE 完成读-改-写，并发下不会相互覆盖。
     * delta 为正表示增加。
     *
     * @return 影响行数，正常为 1
     */
    @Update("UPDATE inventory SET quantity = quantity + #{delta}, version = version + 1, " +
            "updated_at = CURRENT_TIMESTAMP WHERE id = #{id}")
    int changeQuantity(@Param("id") Long id, @Param("delta") BigDecimal delta);

    /**
     * 带库存条件的原子扣减（方案 §5.4 伪代码、§6.5"不能仅先查再扣"）。
     *
     * <p>扣减与余额判断在同一条 UPDATE 内完成：{@code WHERE quantity + delta >= 0}
     * 保证结果永不为负；影响行数为 0 即代表库存不足，调用方必须回滚整单，
     * 而不能相信应用层之前"查到的"余额。</p>
     *
     * @param id 库存行主键
     * @param delta 变动量，负数为扣减
     * @return 影响行数：1 表示成功，0 表示库存不足（或该行不存在）
     */
    @Update("UPDATE inventory SET quantity = quantity + #{delta}, version = version + 1, " +
            "updated_at = CURRENT_TIMESTAMP WHERE id = #{id} AND quantity + #{delta} >= 0")
    int changeQuantityIfEnough(@Param("id") Long id, @Param("delta") BigDecimal delta);
}
