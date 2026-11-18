package com.warehouse.sales.controller;

import com.warehouse.auth.SecurityUtils;
import com.warehouse.common.OperationRequest;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.sales.dto.SalesSaveRequest;
import com.warehouse.sales.entity.SalesOrder;
import com.warehouse.sales.service.SalesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 销售管理：销售单从创建、确认到出库的状态流转与查询。
 * URL 前缀 /api/sales；查看/新建/编辑需 sales（销售管理）权限，
 * 确认、出库、取消分别需 sales:confirm / sales:complete / sales:cancel 权限。
 * 状态流转：DRAFT（草稿）→ CONFIRMED（已确认）→ COMPLETED（已出库）；DRAFT/CONFIRMED → CANCELLED（已取消）。
 */
@RestController
@RequestMapping("/api/sales")
@RequiredArgsConstructor
public class SalesController {

    private final SalesService salesService;

    /**
     * 新建销售单，初始状态为 DRAFT（草稿）。
     * 需要 sales（销售管理）权限。
     *
     * @param request 销售单请求体，含客户与销售明细行
     * @return 新建销售单的 ID
     */
    @PostMapping
    @PreAuthorize("hasAuthority('sales')")
    public Result<Map<String, Long>> create(@Valid @RequestBody SalesSaveRequest request) {
        Long id = salesService.create(request, SecurityUtils.getUserId());
        return Result.ok(Map.of("id", id));
    }

    /**
     * 编辑销售草稿，仅 DRAFT 状态可改，已确认/已出库单据不可修改。
     * 需要 sales（销售管理）权限。
     *
     * @param id      销售单ID
     * @param request 销售单请求体，含要更新的客户与明细行
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('sales')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SalesSaveRequest request) {
        salesService.update(id, request);
        return Result.ok();
    }

    /**
     * 确认销售单：DRAFT → CONFIRMED，确认后锁定单据、可进入出库环节。
     * 需要 sales:confirm（销售确认）权限。
     *
     * @param id      销售单ID
     * @param request 携带 version（乐观锁版本号），防止并发确认互相覆盖
     */
    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('sales:confirm')")
    public Result<Void> confirm(@PathVariable Long id, @RequestBody OperationRequest request) {
        salesService.confirm(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 整单出库：CONFIRMED → COMPLETED，出库同时扣减库存并写入库存流水。
     * 需要 sales:complete（销售出库/完成）权限。
     *
     * @param id      销售单ID
     * @param request 携带 version（乐观锁版本号），防止重复出库
     */
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('sales:complete')")
    public Result<Void> complete(@PathVariable Long id, @RequestBody OperationRequest request) {
        salesService.complete(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 取消销售单：DRAFT/CONFIRMED → CANCELLED，已出库单据不可取消。
     * 需要 sales:cancel（销售取消）权限。
     *
     * @param id      销售单ID
     * @param request 携带 version（乐观锁版本号）与 reason（取消原因）
     */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('sales:cancel')")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody OperationRequest request) {
        salesService.cancel(id, request.getVersion(), request.getReason(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 分页查询销售单，支持按单号/客户模糊搜索及按状态筛选。
     * 需要 sales（销售管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  可选，模糊匹配单号或客户
     * @param status   可选，按单据状态筛选
     * @return 销售单分页结果
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('sales')")
    public Result<PageResult<SalesOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                               @RequestParam(defaultValue = "10") long pageSize,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String status) {
        return Result.ok(salesService.page(pageNum, pageSize, keyword, status));
    }

    /**
     * 按 ID 查询销售单详情。
     * 需要 sales（销售管理）权限。
     *
     * @param id 销售单ID
     * @return 销售单详情（含明细行）
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('sales')")
    public Result<SalesOrder> detail(@PathVariable Long id) {
        return Result.ok(salesService.detail(id));
    }
}
