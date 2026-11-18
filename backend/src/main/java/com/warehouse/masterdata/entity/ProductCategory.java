package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品分类（两级）：用 parent_id 表达"一级分类 - 二级分类"的层级，
 * 用于商品归类、分类筛选以及前端分类树展示。
 */
@Data
@TableName("product_category")
public class ProductCategory {

    /** 自增主键，唯一标识一个分类 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父分类ID，关联 product_category.id；为 null 表示一级分类 */
    private Long parentId;

    /** 分类编码，VARCHAR(30) 且唯一 */
    private String categoryCode;

    /** 分类名称，VARCHAR(100) */
    private String categoryName;

    /** 排序号，值越小越靠前，控制同层级分类的展示顺序 */
    private Integer sortNo;

    /** 状态：1 启用 / 0 停用；停用后不可再挂载新商品 */
    private Integer status;

    /** 建档时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次档案变更时刷新 */
    private LocalDateTime updatedAt;
}
