package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.Customer;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户表（customer，实体 Customer）Mapper。
 *
 * <p>销售模块的往来单位主数据，提供 BaseMapper 通用 CRUD，无自定义 SQL。</p>
 */
@Mapper
public interface CustomerMapper extends BaseMapper<Customer> {
}
