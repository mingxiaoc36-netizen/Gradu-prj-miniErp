package com.warehouse.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.inventory.entity.InventoryRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InventoryRecordMapper extends BaseMapper<InventoryRecord> {
}
