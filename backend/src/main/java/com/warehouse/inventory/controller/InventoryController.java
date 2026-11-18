package com.warehouse.inventory.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.entity.InventoryRecord;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.inventory.mapper.InventoryRecordMapper;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.ProductCategory;
import com.warehouse.masterdata.mapper.ProductCategoryMapper;
import com.warehouse.masterdata.mapper.ProductMapper;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 库存管理：实时库存查询、最低库存（预警阈值）维护、库存流水查询。
 * URL 前缀 /api/inventory；所有接口均需 inventory（库存管理）权限。
 * 首版固定查询仓库 ID=1 的数据，库存变动由采购入库、销售出库、盘点调整驱动。
 */
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final InventoryMapper inventoryMapper;
    private final InventoryRecordMapper recordMapper;
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final SysUserMapper userMapper;

    /**
     * 分页查询实时库存，支持按商品编码/名称搜索及只看低于预警线的商品。
     * 需要 inventory（库存管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  可选，匹配商品编码或名称
     * @param lowStock 可选，为 true 时只返回 quantity ≤ 最低库存的记录
     * @return 库存分页结果，已回填商品编码、名称、单位与分类名称
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('inventory')")
    public Result<PageResult<Inventory>> page(@RequestParam(defaultValue = "1") long pageNum,
                                              @RequestParam(defaultValue = "10") long pageSize,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Boolean lowStock) {
        List<Long> productIds = null;
        if (StringUtils.hasText(keyword)) {
            productIds = productMapper.selectList(Wrappers.<Product>lambdaQuery()
                            .like(Product::getProductCode, keyword)
                            .or().like(Product::getProductName, keyword))
                    .stream().map(Product::getId).toList();
            if (productIds.isEmpty()) {
                return Result.ok(PageResult.of(0, List.of()));
            }
        }
        Page<Inventory> page = inventoryMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Inventory>lambdaQuery()
                        .eq(Inventory::getWarehouseId, 1L)
                        .in(productIds != null, Inventory::getProductId, productIds)
                        .apply(Boolean.TRUE.equals(lowStock),
                                "quantity <= minimum_quantity AND minimum_quantity > 0")
                        .orderByAsc(Inventory::getProductId));
        fillProductInfo(page.getRecords());
        return Result.ok(PageResult.of(page));
    }

    /**
     * 查询低库存预警清单（库存量 ≤ 最低库存且最低库存大于 0）。
     * 需要 inventory（库存管理）权限。
     *
     * @return 需要补货的库存记录列表
     */
    @GetMapping("/low-stock")
    @PreAuthorize("hasAuthority('inventory')")
    public Result<List<Inventory>> lowStock() {
        List<Inventory> list = inventoryMapper.selectList(
                Wrappers.<Inventory>lambdaQuery()
                        .eq(Inventory::getWarehouseId, 1L)
                        .apply("quantity <= minimum_quantity AND minimum_quantity > 0")
                        .orderByAsc(Inventory::getProductId));
        fillProductInfo(list);
        return Result.ok(list);
    }

    /**
     * 设置某商品的最低库存预警阈值（不能为负数），供低库存预警判断使用。
     * 需要 inventory（库存管理）权限。
     *
     * @param id   库存记录ID
     * @param body 请求体，键 minimumQuantity 为新的最低库存数量
     */
    @PutMapping("/{id}/minimum")
    @PreAuthorize("hasAuthority('inventory')")
    public Result<Void> setMinimum(@PathVariable Long id, @RequestBody Map<String, BigDecimal> body) {
        Inventory inventory = inventoryMapper.selectById(id);
        if (inventory == null) {
            throw new BusinessException("库存记录不存在");
        }
        BigDecimal minimum = body.get("minimumQuantity");
        if (minimum == null || minimum.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("最低库存不能为负");
        }
        inventory.setMinimumQuantity(minimum);
        inventoryMapper.updateById(inventory);
        return Result.ok();
    }

    /**
     * 分页查询库存流水（每一次出入库留下的可追溯记录）。
     * 需要 inventory（库存管理）权限。
     *
     * @param pageNum   页码，从 1 开始
     * @param pageSize  每页条数
     * @param bizType   可选，业务类型：PURCHASE_IN 采购入库 / SALES_OUT 销售出库 / STOCKTAKE_ADJUST 盘点调整
     * @param productId 可选，按商品ID筛选
     * @return 库存流水分页结果，已回填商品信息与操作人姓名
     */
    @GetMapping("/record/page")
    @PreAuthorize("hasAuthority('inventory')")
    public Result<PageResult<InventoryRecord>> recordPage(@RequestParam(defaultValue = "1") long pageNum,
                                                          @RequestParam(defaultValue = "10") long pageSize,
                                                          @RequestParam(required = false) String bizType,
                                                          @RequestParam(required = false) Long productId) {
        Page<InventoryRecord> page = recordMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<InventoryRecord>lambdaQuery()
                        .eq(InventoryRecord::getWarehouseId, 1L)
                        .eq(StringUtils.hasText(bizType), InventoryRecord::getBizType, bizType)
                        .eq(productId != null, InventoryRecord::getProductId, productId)
                        .orderByDesc(InventoryRecord::getId));
        fillRecordInfo(page.getRecords());
        return Result.ok(PageResult.of(page));
    }

    private void fillProductInfo(List<Inventory> list) {
        if (list.isEmpty()) {
            return;
        }
        List<Long> ids = list.stream().map(Inventory::getProductId).distinct().toList();
        Map<Long, Product> productMap = productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        Map<Long, String> categoryNames = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(ProductCategory::getId, ProductCategory::getCategoryName, (a, b) -> a));
        for (Inventory inv : list) {
            Product p = productMap.get(inv.getProductId());
            if (p != null) {
                inv.setProductCode(p.getProductCode());
                inv.setProductName(p.getProductName());
                inv.setUnitName(p.getUnitName());
                inv.setCategoryName(categoryNames.get(p.getCategoryId()));
            }
        }
    }

    private void fillRecordInfo(List<InventoryRecord> list) {
        if (list.isEmpty()) {
            return;
        }
        List<Long> productIds = list.stream().map(InventoryRecord::getProductId).distinct().toList();
        Map<Long, Product> productMap = productMapper.selectBatchIds(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Long> operatorIds = list.stream().map(InventoryRecord::getOperatorId).distinct().toList();
        Map<Long, String> operatorNames = userMapper.selectBatchIds(operatorIds).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName, (a, b) -> a));
        for (InventoryRecord record : list) {
            Product p = productMap.get(record.getProductId());
            if (p != null) {
                record.setProductCode(p.getProductCode());
                record.setProductName(p.getProductName());
                record.setUnitName(p.getUnitName());
            }
            record.setOperatorName(operatorNames.get(record.getOperatorId()));
        }
    }
}
