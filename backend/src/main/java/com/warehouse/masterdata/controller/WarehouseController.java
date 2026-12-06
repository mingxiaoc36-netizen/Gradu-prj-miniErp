package com.warehouse.masterdata.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.common.BusinessException;
import com.warehouse.common.Result;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.masterdata.dto.WarehouseOverview;
import com.warehouse.masterdata.dto.WarehouseSaveRequest;
import com.warehouse.masterdata.entity.Warehouse;
import com.warehouse.masterdata.mapper.WarehouseMapper;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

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
    private final SysUserMapper userMapper;
    private final InventoryMapper inventoryMapper;

    /**
     * 返回全部启用仓库，供各业务模块选择单据归属仓库；回填负责人姓名供列表展示。
     * 需要仓库管理或采购/销售/库存/盘点任一权限。
     *
     * @return 启用仓库列表（含负责人姓名）
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('masterdata:warehouse','purchase','sales','inventory','stocktake')")
    public Result<List<Warehouse>> list() {
        List<Warehouse> list = warehouseMapper.selectList(
                Wrappers.<Warehouse>lambdaQuery().eq(Warehouse::getStatus, 1));
        fillManagerName(list);
        return Result.ok(list);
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
     * 修改仓库名称、地址、负责人、状态等信息。
     *
     * <p>只接收 {@link WarehouseSaveRequest}，先按 ID 读出原记录再覆盖可编辑字段，
     * 因此仓库编码与盘点冻结标记（activeStocktakeId）不会被请求体篡改或误清空。</p>
     *
     * @param request 仓库保存请求，id 必填
     */
    @PutMapping
    @PreAuthorize("hasAuthority('masterdata:warehouse')")
    public Result<Void> update(@Valid @RequestBody WarehouseSaveRequest request) {
        Warehouse warehouse = warehouseMapper.selectById(request.getId());
        if (warehouse == null) {
            throw new BusinessException("仓库不存在");
        }
        // 名称必填已由校验注解保证；地址/负责人允许置空（清空），状态为空表示不修改
        warehouse.setWarehouseName(request.getWarehouseName());
        warehouse.setAddress(request.getAddress());
        warehouse.setManagerId(request.getManagerId());
        if (request.getStatus() != null) {
            warehouse.setStatus(request.getStatus());
        }
        warehouseMapper.updateById(warehouse);
        return Result.ok();
    }

    /**
     * 仓库概况聚合：库存商品种类、库存总量、低库存商品数，供仓库页顶部概况卡展示。
     * 需要仓库管理或库存管理权限。
     *
     * @param id 仓库ID
     * @return 仓库概况（商品种类数 / 库存总量 / 低库存商品数）
     */
    @GetMapping("/{id}/overview")
    @PreAuthorize("hasAnyAuthority('masterdata:warehouse','inventory')")
    public Result<WarehouseOverview> overview(@PathVariable Long id) {
        List<Inventory> invList = inventoryMapper.selectList(
                Wrappers.<Inventory>lambdaQuery().eq(Inventory::getWarehouseId, id));

        WarehouseOverview vo = new WarehouseOverview();
        vo.setProductKindCount((long) invList.size());

        BigDecimal total = invList.stream()
                .map(Inventory::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        vo.setTotalQuantity(total);

        // 低库存口径与库存模块保持一致：quantity <= minimum_quantity 且 minimum_quantity > 0
        long lowCount = invList.stream()
                .filter(i -> i.getQuantity().compareTo(i.getMinimumQuantity()) <= 0
                        && i.getMinimumQuantity().compareTo(BigDecimal.ZERO) > 0)
                .count();
        vo.setLowStockCount(lowCount);

        return Result.ok(vo);
    }

    /**
     * 批量回填仓库负责人姓名：一次查出所有涉及的负责人并建立映射，避免逐条查询（N+1）。
     */
    private void fillManagerName(List<Warehouse> list) {
        if (list.isEmpty()) {
            return;
        }
        List<Long> managerIds = list.stream()
                .map(Warehouse::getManagerId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (managerIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = userMapper.selectBatchIds(managerIds).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getRealName, (a, b) -> a));
        for (Warehouse warehouse : list) {
            warehouse.setManagerName(nameMap.get(warehouse.getManagerId()));
        }
    }
}
