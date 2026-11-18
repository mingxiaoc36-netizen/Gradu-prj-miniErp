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
 * 商品管理：维护商品档案（编码、条码、分类、计量单位等），并为各业务模块提供商品查询。
 * URL 前缀 /api/masterdata/product；增删改与分页需 masterdata:product（商品管理）权限，
 * 下拉列表与详情放宽为商品/采购/销售/库存/盘点任一权限（开单时都要选商品）。
 */
@RestController
@RequestMapping("/api/masterdata/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;

    /**
     * 分页查询商品档案，支持按编码/名称/条码模糊搜索与按分类筛选。
     * 需要 masterdata:product（商品管理）权限。
     *
     * @param pageNum   页码，从 1 开始
     * @param pageSize  每页条数
     * @param keyword   可选，匹配编码、名称或条码
     * @param categoryId 可选，按商品分类筛选
     * @return 商品分页结果，记录中已回填分类名称
     */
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

    /**
     * 返回全部启用商品，供采购、销售、库存、盘点等开单页面下拉选择。
     * 需要商品管理或采购/销售/库存/盘点任一权限。
     *
     * @return 启用商品列表（按编码排序，已回填分类名称）
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:product','purchase','sales','inventory','stocktake')")
    public Result<List<Product>> list() {
        List<Product> list = productMapper.selectList(
                Wrappers.<Product>lambdaQuery().eq(Product::getStatus, 1).orderByAsc(Product::getProductCode));
        fillCategoryName(list);
        return Result.ok(list);
    }

    /**
     * 按 ID 查询单个商品详情。
     * 需要商品管理或采购/销售/库存/盘点任一权限。
     *
     * @param id 商品ID
     * @return 商品详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('masterdata:product','purchase','sales','inventory','stocktake')")
    public Result<Product> detail(@PathVariable Long id) {
        return Result.ok(productMapper.selectById(id));
    }

    /**
     * 新增商品；编码必须唯一，状态缺省为启用（status=1）。
     * 需要 masterdata:product（商品管理）权限。
     *
     * @param product 商品信息（编码、名称、分类、单位等）
     */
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

    /**
     * 修改商品档案信息。
     * 需要 masterdata:product（商品管理）权限。
     *
     * @param product 商品信息，id 必填
     */
    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:product')")
    public Result<Void> update(@RequestBody Product product) {
        if (product.getId() == null) {
            throw new BusinessException("缺少商品 ID");
        }
        productMapper.updateById(product);
        return Result.ok();
    }

    /**
     * 停用商品（status 置 0）而非物理删除，以保留历史单据中的商品引用。
     * 需要 masterdata:product（商品管理）权限。
     *
     * @param id 待停用商品ID
     */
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
