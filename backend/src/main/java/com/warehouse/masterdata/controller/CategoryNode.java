package com.warehouse.masterdata.controller;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 商品分类树节点：把 product_category 的平铺记录按 parent_id 组装成层级结构，
 * 供前端分类选择、树形展示使用；非数据库实体。
 */
@Data
public class CategoryNode {

    /** 分类ID，对应 product_category.id */
    private Long id;

    /** 父分类ID，为 null 表示一级分类 */
    private Long parentId;

    /** 分类编码，来自 product_category.category_code */
    private String categoryCode;

    /** 分类名称，来自 product_category.category_name */
    private String categoryName;

    /** 排序号，控制同层级节点的展示顺序 */
    private Integer sortNo;

    /** 状态：1 启用 / 0 停用，沿用商品分类状态 */
    private Integer status;

    /** 子分类节点列表，叶子节点为空列表 */
    private List<CategoryNode> children = new ArrayList<>();
}
