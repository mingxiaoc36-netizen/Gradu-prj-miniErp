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
 * 采购管理接口
 */
@RestController
@RequestMapping("/api/purchase")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseService purchaseService;

    @PostMapping
    @PreAuthorize("hasAuthority('purchase')")
    public Result<Map<String, Long>> create(@Valid @RequestBody PurchaseSaveRequest request) {
        Long id = purchaseService.create(request, SecurityUtils.getUserId());
        return Result.ok(Map.of("id", id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody PurchaseSaveRequest request) {
        purchaseService.update(id, request);
        return Result.ok();
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('purchase:confirm')")
    public Result<Void> confirm(@PathVariable Long id, @RequestBody OperationRequest request) {
        purchaseService.confirm(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('purchase:complete')")
    public Result<Void> complete(@PathVariable Long id, @RequestBody OperationRequest request) {
        purchaseService.complete(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('purchase:cancel')")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody OperationRequest request) {
        purchaseService.cancel(id, request.getVersion(), request.getReason(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('purchase')")
    public Result<PageResult<PurchaseOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                  @RequestParam(defaultValue = "10") long pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String status) {
        return Result.ok(purchaseService.page(pageNum, pageSize, keyword, status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('purchase')")
    public Result<PurchaseOrder> detail(@PathVariable Long id) {
        return Result.ok(purchaseService.detail(id));
    }
}
