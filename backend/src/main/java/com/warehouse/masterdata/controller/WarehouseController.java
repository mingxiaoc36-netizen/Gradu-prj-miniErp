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
 * 仓库管理（首版仅支持单仓库）：维护仓库档案，各业务单据都需归属到具体仓库。
 * URL 前缀 /api/masterdata/warehouse；修改需 masterdata:warehouse（仓库管理）权限，
 * 列表与详情放宽为仓库管理或采购/销售/库存/盘点任一权限。
 */
@RestController
@RequestMapping("/api/masterdata/warehouse")
@RequiredArgsConstructor
public class WarehouseController {

    private final WarehouseMapper warehouseMapper;

    /**
     * 返回全部启用仓库，供各业务模块选择单据归属仓库。
     * 需要仓库管理或采购/销售/库存/盘点任一权限。
     *
     * @return 启用仓库列表
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:warehouse','purchase','sales','inventory','stocktake')")
    public Result<List<Warehouse>> list() {
        return Result.ok(warehouseMapper.selectList(
                Wrappers.<Warehouse>lambdaQuery().eq(Warehouse::getStatus, 1)));
    }

    /**
     * 按 ID 查询仓库详情。
     * 需要仓库管理或采购/销售/库存/盘点任一权限。
     *
     * @param id 仓库ID
     * @return 仓库详情
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('masterdata:warehouse','purchase','sales','inventory','stocktake')")
    public Result<Warehouse> detail(@PathVariable Long id) {
        return Result.ok(warehouseMapper.selectById(id));
    }

    /**
     * 修改仓库名称、地址、状态等信息。
     * 需要 masterdata:warehouse（仓库管理）权限。
     *
     * @param warehouse 仓库信息，id 必填
     */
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
