package com.warehouse.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.masterdata.entity.ProductCategory;
import org.apache.ibatis.annotations.Mapper;

/**
 * 商品分类表（product_category，实体 ProductCategory）Mapper。
 *
 * <p>商品按树形结构分类，供前端展示分类树；仅需 BaseMapper 通用 CRUD。</p>
 */
@Mapper
public interface ProductCategoryMapper extends BaseMapper<ProductCategory> {
}
