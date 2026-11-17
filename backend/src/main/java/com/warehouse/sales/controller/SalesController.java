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
 * 销售管理接口
 */
@RestController
@RequestMapping("/api/sales")
@RequiredArgsConstructor
public class SalesController {

    private final SalesService salesService;

    @PostMapping
    @PreAuthorize("hasAuthority('sales')")
    public Result<Map<String, Long>> create(@Valid @RequestBody SalesSaveRequest request) {
        Long id = salesService.create(request, SecurityUtils.getUserId());
        return Result.ok(Map.of("id", id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('sales')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody SalesSaveRequest request) {
        salesService.update(id, request);
        return Result.ok();
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('sales:confirm')")
    public Result<Void> confirm(@PathVariable Long id, @RequestBody OperationRequest request) {
        salesService.confirm(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('sales:complete')")
    public Result<Void> complete(@PathVariable Long id, @RequestBody OperationRequest request) {
        salesService.complete(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('sales:cancel')")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody OperationRequest request) {
        salesService.cancel(id, request.getVersion(), request.getReason(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('sales')")
    public Result<PageResult<SalesOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                               @RequestParam(defaultValue = "10") long pageSize,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String status) {
        return Result.ok(salesService.page(pageNum, pageSize, keyword, status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('sales')")
    public Result<SalesOrder> detail(@PathVariable Long id) {
        return Result.ok(salesService.detail(id));
    }
}
