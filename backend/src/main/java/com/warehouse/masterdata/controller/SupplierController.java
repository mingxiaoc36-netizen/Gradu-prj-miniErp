package com.warehouse.masterdata.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.masterdata.entity.Supplier;
import com.warehouse.masterdata.mapper.SupplierMapper;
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

/**
 * 供应商管理
 */
@RestController
@RequestMapping("/api/masterdata/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierMapper supplierMapper;

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('masterdata:supplier')")
    public Result<PageResult<Supplier>> page(@RequestParam(defaultValue = "1") long pageNum,
                                             @RequestParam(defaultValue = "10") long pageSize,
                                             @RequestParam(required = false) String keyword) {
        Page<Supplier> page = supplierMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<Supplier>lambdaQuery()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(Supplier::getSupplierCode, keyword)
                                .or().like(Supplier::getSupplierName, keyword)
                                .or().like(Supplier::getContactName, keyword))
                        .orderByDesc(Supplier::getId));
        return Result.ok(PageResult.of(page));
    }

    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:supplier','purchase')")
    public Result<List<Supplier>> list() {
        return Result.ok(supplierMapper.selectList(
                Wrappers.<Supplier>lambdaQuery().eq(Supplier::getStatus, 1)
                        .orderByAsc(Supplier::getSupplierCode)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('masterdata:supplier')")
    public Result<Void> add(@RequestBody Supplier supplier) {
        if (supplierMapper.selectCount(Wrappers.<Supplier>lambdaQuery()
                .eq(Supplier::getSupplierCode, supplier.getSupplierCode())) > 0) {
            throw new BusinessException("供应商编码已存在");
        }
        if (supplier.getStatus() == null) {
            supplier.setStatus(1);
        }
        supplierMapper.insert(supplier);
        return Result.ok();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:supplier')")
    public Result<Void> update(@RequestBody Supplier supplier) {
        if (supplier.getId() == null) {
            throw new BusinessException("缺少供应商 ID");
        }
        supplierMapper.updateById(supplier);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('masterdata:supplier')")
    public Result<Void> delete(@PathVariable Long id) {
        Supplier supplier = supplierMapper.selectById(id);
        if (supplier == null) {
            throw new BusinessException("供应商不存在");
        }
        supplier.setStatus(0);
        supplierMapper.updateById(supplier);
        return Result.ok();
    }
}
