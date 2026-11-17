package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.Warehouse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface WarehouseMapper extends BaseMapper<Warehouse> {

    /** 加锁查询仓库（事务内使用，控制盘点冻结与出入库互斥） */
    @Select("SELECT * FROM warehouse WHERE id = #{id} FOR UPDATE")
    Warehouse selectForUpdate(Long id);
}
