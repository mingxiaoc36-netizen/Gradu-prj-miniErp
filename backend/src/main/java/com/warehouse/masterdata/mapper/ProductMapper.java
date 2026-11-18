package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.Product;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品表（product，实体 Product）Mapper。
 *
 * <p>核心主数据，被采购、销售、库存等模块引用；提供 BaseMapper 通用 CRUD，无自定义 SQL。</p>
 */
@Mapper
public interface ProductMapper extends BaseMapper<Product> {
}
