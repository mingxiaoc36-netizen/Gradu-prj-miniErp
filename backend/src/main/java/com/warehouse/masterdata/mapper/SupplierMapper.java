package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.Supplier;
import org.apache.ibatis.annotations.Mapper;

/**
 * 供应商表（supplier，实体 Supplier）Mapper。
 *
 * <p>采购模块的往来单位主数据，提供 BaseMapper 通用 CRUD，无自定义 SQL。</p>
 */
@Mapper
public interface SupplierMapper extends BaseMapper<Supplier> {
}
