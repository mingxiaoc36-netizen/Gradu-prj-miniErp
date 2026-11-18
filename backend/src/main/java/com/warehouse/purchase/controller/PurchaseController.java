package com.warehouse.purchase.controller;

import com.warehouse.auth.SecurityUtils;
import com.warehouse.common.OperationRequest;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.purchase.dto.PurchaseSaveRequest;
import com.warehouse.purchase.entity.PurchaseOrder;
import com.warehouse.purchase.service.PurchaseService;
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
 * 采购管理：采购单从创建、确认到入库的状态流转与查询。
 * URL 前缀 /api/purchase；查看/新建/编辑需 purchase（采购管理）权限，
 * 确认、入库、取消分别需 purchase:confirm / purchase:complete / purchase:cancel 权限。
 * 状态流转：DRAFT（草稿）→ CONFIRMED（已确认）→ COMPLETED（已入库）；DRAFT/CONFIRMED → CANCELLED（已取消）。
 */
@RestController
@RequestMapping("/api/purchase")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseService purchaseService;

    /**
     * 新建采购单，初始状态为 DRAFT（草稿）。
     * 需要 purchase（采购管理）权限。
     *
     * @param request 采购单请求体，含供应商与采购明细行
     * @return 新建采购单的 ID
     */
    @PostMapping
    @PreAuthorize("hasAuthority('purchase')")
    public Result<Map<String, Long>> create(@Valid @RequestBody PurchaseSaveRequest request) {
        Long id = purchaseService.create(request, SecurityUtils.getUserId());
        return Result.ok(Map.of("id", id));
    }

    /**
     * 编辑采购草稿，仅 DRAFT 状态可改，已确认/已完成单据不可修改。
     * 需要 purchase（采购管理）权限。
     *
     * @param id      采购单ID
     * @param request 采购单请求体，含要更新的供应商与明细行
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody PurchaseSaveRequest request) {
        purchaseService.update(id, request);
        return Result.ok();
    }

    /**
     * 确认采购单：DRAFT → CONFIRMED，确认后锁定单据、可进入入库环节。
     * 需要 purchase:confirm（采购确认）权限。
     *
     * @param id      采购单ID
     * @param request 携带 version（乐观锁版本号），防止并发确认互相覆盖
     */
    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('purchase:confirm')")
    public Result<Void> confirm(@PathVariable Long id, @RequestBody OperationRequest request) {
        purchaseService.confirm(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 整单入库：CONFIRMED → COMPLETED，入库同时增加库存并写入库存流水。
     * 需要 purchase:complete（采购入库/完成）权限。
     *
     * @param id      采购单ID
     * @param request 携带 version（乐观锁版本号），防止重复入库
     */
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('purchase:complete')")
    public Result<Void> complete(@PathVariable Long id, @RequestBody OperationRequest request) {
        purchaseService.complete(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 取消采购单：DRAFT/CONFIRMED → CANCELLED，已入库单据不可取消。
     * 需要 purchase:cancel（采购取消）权限。
     *
     * @param id      采购单ID
     * @param request 携带 version（乐观锁版本号）与 reason（取消原因）
     */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('purchase:cancel')")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody OperationRequest request) {
        purchaseService.cancel(id, request.getVersion(), request.getReason(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 分页查询采购单，支持按单号/供应商模糊搜索及按状态筛选。
     * 需要 purchase（采购管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  可选，模糊匹配单号或供应商
     * @param status   可选，按单据状态筛选
     * @return 采购单分页结果
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('purchase')")
    public Result<PageResult<PurchaseOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                  @RequestParam(defaultValue = "10") long pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String status) {
        return Result.ok(purchaseService.page(pageNum, pageSize, keyword, status));
    }

    /**
     * 按 ID 查询采购单详情。
     * 需要 purchase（采购管理）权限。
     *
     * @param id 采购单ID
     * @return 采购单详情（含明细行）
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase')")
    public Result<PurchaseOrder> detail(@PathVariable Long id) {
        return Result.ok(purchaseService.detail(id));
    }
}
