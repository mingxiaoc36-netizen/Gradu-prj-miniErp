package com.warehouse.masterdata.controller;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 商品分类树节点
 */
@Data
public class CategoryNode {

    private Long id;

    private Long parentId;

    private String categoryCode;

    private String categoryName;

    private Integer sortNo;

    private Integer status;

    private List<CategoryNode> children = new ArrayList<>();
}
