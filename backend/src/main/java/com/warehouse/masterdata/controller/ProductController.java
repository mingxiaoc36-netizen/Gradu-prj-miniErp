package com.warehouse.masterdata.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.ProductCategory;
import com.warehouse.masterdata.mapper.ProductCategoryMapper;
import com.warehouse.masterdata.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品管理
 */
@RestController
@RequestMapping("/api/masterdata/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('masterdata:product')")
    public Result<PageResult<Product>> page(@RequestParam(defaultValue = "1") long pageNum,
                                            @RequestParam(defaultValue = "10") long pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) Long categoryId) {
        Page<Product> page = productMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Product>lambdaQuery()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(Product::getProductCode, keyword)
                                .or().like(Product::getProductName, keyword)
                                .or().like(Product::getBarcode, keyword))
                        .eq(categoryId != null, Product::getCategoryId, categoryId)
                        .orderByDesc(Product::getId));
        fillCategoryName(page.getRecords());
        return Result.ok(PageResult.of(page));
    }

    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:product','purchase','sales','inventory','stocktake')")
    public Result<List<Product>> list() {
        List<Product> list = productMapper.selectList(
                Wrappers.<Product>lambdaQuery().eq(Product::getStatus, 1).orderByAsc(Product::getProductCode));
        fillCategoryName(list);
        return Result.ok(list);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('masterdata:product','purchase','sales','inventory','stocktake')")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.ok(productMapper.selectById(id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('masterdata:product')")
    public Result<Void> add(@RequestBody Product product) {
        if (productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getProductCode, product.getProductCode())) > 0) {
            throw new BusinessException("商品编码已存在");
        }
        if (product.getStatus() == null) {
            product.setStatus(1);
        }
        productMapper.insert(product);
        return Result.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:product')")
    public Result<Void> update(@RequestBody Product product) {
        if (product.getId() == null) {
            throw new BusinessException("缺少商品 ID");
        }
        productMapper.updateById(product);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('masterdata:product')")
    public Result<Void> delete(@PathVariable Long id) {
        // 停用而非物理删除，保留历史记录
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException("商品不存在");
        }
        product.setStatus(0);
        productMapper.updateById(product);
        return Result.ok();
    }

    private void fillCategoryName(List<Product> list) {
        if (list.isEmpty()) {
            return;
        }
        List<Long> ids = list.stream().map(Product::getCategoryId).distinct().toList();
        Map<Long, String> nameMap = categoryMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getCategoryName,
                        (a, b) -> a));
        for (Product p : list) {
            p.setCategoryName(nameMap.get(p.getCategoryId()));
        }
    }
}
