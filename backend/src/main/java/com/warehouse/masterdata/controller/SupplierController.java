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
 * 供应商管理：维护供货方档案，供采购单选择供应商。
 * URL 前缀 /api/masterdata/supplier；增删改与分页需 masterdata:supplier（供应商管理）权限，
 * 下拉列表放宽为供应商管理或采购权限。
 */
@RestController
@RequestMapping("/api/masterdata/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierMapper supplierMapper;

    /**
     * 分页查询供应商档案，支持按编码/名称/联系人模糊搜索。
     * 需要 masterdata:supplier（供应商管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  可选，匹配编码、名称或联系人
     * @return 供应商分页结果
     */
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

    /**
     * 返回全部启用供应商，供采购开单时下拉选择供货方。
     * 需要供应商管理或采购权限。
     *
     * @return 启用供应商列表（按编码排序）
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:supplier','purchase')")
    public Result<List<Supplier>> list() {
        return Result.ok(supplierMapper.selectList(
                Wrappers.<Supplier>lambdaQuery().eq(Supplier::getStatus, 1)
                        .orderByAsc(Supplier::getSupplierCode)));
    }

    /**
     * 新增供应商；编码必须唯一，状态缺省为启用（status=1）。
     * 需要 masterdata:supplier（供应商管理）权限。
     *
     * @param supplier 供应商信息（编码、名称、联系人等）
     */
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

    /**
     * 修改供应商档案信息。
     * 需要 masterdata:supplier（供应商管理）权限。
     *
     * @param supplier 供应商信息，id 必填
     */
    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:supplier')")
    public Result<Void> update(@RequestBody Supplier supplier) {
        if (supplier.getId() == null) {
            throw new BusinessException("缺少供应商 ID");
        }
        supplierMapper.updateById(supplier);
        return Result.ok();
    }

    /**
     * 停用供应商（status 置 0）而非物理删除，保留历史采购单的供应商引用。
     * 需要 masterdata:supplier（供应商管理）权限。
     *
     * @param id 待停用供应商ID
     */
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
