package com.warehouse.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.inventory.entity.InventoryRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存流水表（inventory_record，实体 InventoryRecord）Mapper。
 *
 * <p>每次入库、出库、盘点调整都会写入一条流水，记录业务类型、数量变动与时间，
 * 用于对账与追溯；仅需 BaseMapper 通用 CRUD，无自定义 SQL。</p>
 */
@Mapper
public interface InventoryRecordMapper extends BaseMapper<InventoryRecord> {
}
