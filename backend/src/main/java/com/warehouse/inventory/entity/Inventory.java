package com.warehouse.inventory.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 实时库存：按"仓库 + 商品"维度记录当前库存数量与最低预警线，
 * 是采购入库、销售出库、盘点差异过账三类库存流水累加后的结果。
 */
@Data
@TableName("inventory")
public class Inventory {

    /** 自增主键，唯一标识一条仓库-商品库存记录 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 仓库ID，关联 warehouse.id */
    private Long warehouseId;

    /** 商品ID，关联 product.id，与仓库ID共同构成唯一约束 */
    private Long productId;

    /** 当前库存数量，3 位小数；由各业务流水累计得出 */
    private BigDecimal quantity;

    /** 最低库存预警阈值，3 位小数；低于此值可用于触发补货提醒 */
    private BigDecimal minimumQuantity;

    /** 乐观锁版本号，编辑/确认/完成时校验防止并发覆盖 */
    private Integer version;

    /** 库存最近一次变动时间，每次库存更新时刷新 */
    private LocalDateTime updatedAt;

    /** 商品编码（非数据库字段） */
    @TableField(exist = false)
    private String productCode;

    /** 商品名称（非数据库字段） */
    @TableField(exist = false)
    private String productName;

    /** 单位（非数据库字段） */
    @TableField(exist = false)
    private String unitName;

    /** 分类名称（非数据库字段） */
    @TableField(exist = false)
    private String categoryName;
}
