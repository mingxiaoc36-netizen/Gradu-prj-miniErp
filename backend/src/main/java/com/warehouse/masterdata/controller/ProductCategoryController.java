package com.warehouse.masterdata.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.common.BusinessException;
import com.warehouse.common.Result;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.ProductCategory;
import com.warehouse.masterdata.mapper.ProductCategoryMapper;
import com.warehouse.masterdata.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商品分类管理
 */
@RestController
@RequestMapping("/api/masterdata/category")
@RequiredArgsConstructor
public class ProductCategoryController {

    private final ProductCategoryMapper categoryMapper;
    private final ProductMapper productMapper;

    @GetMapping("/tree")
    @PreAuthorize("hasAuthority('masterdata:category')")
    public Result<List<CategoryNode>> tree() {
        List<ProductCategory> all = categoryMapper.selectList(
                Wrappers.<ProductCategory>lambdaQuery().orderByAsc(ProductCategory::getSortNo));
        return Result.ok(buildTree(all));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('masterdata:category')")
    public Result<Void> add(@RequestBody ProductCategory category) {
        if (categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getCategoryCode, category.getCategoryCode())) > 0) {
            throw new BusinessException("分类编码已存在");
        }
        if (category.getStatus() == null) {
            category.setStatus(1);
        }
        if (category.getSortNo() == null) {
            category.setSortNo(0);
        }
        categoryMapper.insert(category);
        return Result.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:category')")
    public Result<Void> update(@RequestBody ProductCategory category) {
        if (category.getId() == null) {
            throw new BusinessException("缺少分类 ID");
        }
        categoryMapper.updateById(category);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('masterdata:category')")
    public Result<Void> delete(@PathVariable Long id) {
        if (categoryMapper.selectCount(Wrappers.<ProductCategory>lambdaQuery()
                .eq(ProductCategory::getParentId, id)) > 0) {
            throw new BusinessException("存在子分类，无法删除");
        }
        if (productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getCategoryId, id)) > 0) {
            throw new BusinessException("该分类下存在商品，无法删除");
        }
        categoryMapper.deleteById(id);
        return Result.ok();
    }

    private List<CategoryNode> buildTree(List<ProductCategory> list) {
        Map<Long, CategoryNode> map = new HashMap<>();
        for (ProductCategory c : list) {
            CategoryNode node = new CategoryNode();
            node.setId(c.getId());
            node.setParentId(c.getParentId());
            node.setCategoryCode(c.getCategoryCode());
            node.setCategoryName(c.getCategoryName());
            node.setSortNo(c.getSortNo());
            node.setStatus(c.getStatus());
            map.put(c.getId(), node);
        }
        List<CategoryNode> roots = new ArrayList<>();
        for (ProductCategory c : list) {
            CategoryNode node = map.get(c.getId());
            if (c.getParentId() == null || !map.containsKey(c.getParentId())) {
                roots.add(node);
            } else {
                map.get(c.getParentId()).getChildren().add(node);
            }
        }
        return roots;
    }
}
