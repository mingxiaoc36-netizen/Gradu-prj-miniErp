package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.Warehouse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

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
}
