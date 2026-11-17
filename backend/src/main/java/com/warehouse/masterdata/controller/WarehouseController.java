package com.warehouse.masterdata.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.common.BusinessException;
import com.warehouse.common.Result;
import com.warehouse.masterdata.entity.Warehouse;
import com.warehouse.masterdata.mapper.WarehouseMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 仓库管理（首版单仓库）
 */
@RestController
@RequestMapping("/api/masterdata/warehouse")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseMapper warehouseMapper;

    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:warehouse','purchase','sales','inventory','stocktake')")
    public Result<List<Warehouse>> list() {
        return Result.ok(warehouseMapper.selectList(
                Wrappers.<Warehouse>lambdaQuery().eq(Warehouse::getStatus, 1)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('masterdata:warehouse','purchase','sales','inventory','stocktake')")
    public Result<Warehouse> detail(@PathVariable Long id) {
        return Result.ok(warehouseMapper.selectById(id));
    }

    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:warehouse')")
    public Result<Void> update(@RequestBody Warehouse warehouse) {
        if (warehouse.getId() == null) {
            throw new BusinessException("缺少仓库 ID");
        }
        warehouseMapper.updateById(warehouse);
        return Result.ok();
    }
}
