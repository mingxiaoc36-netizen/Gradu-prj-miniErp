package com.warehouse.stocktake.controller;

import com.warehouse.auth.SecurityUtils;
import com.warehouse.common.OperationRequest;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.stocktake.dto.StocktakeInputRequest;
import com.warehouse.stocktake.entity.StocktakeOrder;
import com.warehouse.stocktake.service.StocktakeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 盘点管理接口
 */
@RestController
@RequestMapping("/api/stocktake")
@RequiredArgsConstructor
public class StocktakeController {

    private final StocktakeService stocktakeService;

    @PostMapping
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<Map<String, Long>> create(@RequestBody Map<String, String> body) {
        Long id = stocktakeService.create(body.get("remark"), body.get("clientRequestId"),
                SecurityUtils.getUserId());
        return Result.ok(Map.of("id", id));
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasAuthority('stocktake:start')")
    public Result<Void> start(@PathVariable Long id, @RequestBody OperationRequest request) {
        stocktakeService.start(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/input")
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<Void> input(@PathVariable Long id, @Valid @RequestBody StocktakeInputRequest request) {
        stocktakeService.input(id, request);
        return Result.ok();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('stocktake:complete')")
    public Result<Void> complete(@PathVariable Long id, @RequestBody OperationRequest request) {
        stocktakeService.complete(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('stocktake:cancel')")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody OperationRequest request) {
        stocktakeService.cancel(id, request.getVersion(), request.getReason(), SecurityUtils.getUserId());
        return Result.ok();
    }

    @GetMapping("/page")
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<PageResult<StocktakeOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                   @RequestParam(defaultValue = "10") long pageSize,
                                                   @RequestParam(required = false) String status) {
        return Result.ok(stocktakeService.page(pageNum, pageSize, status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<StocktakeOrder> detail(@PathVariable Long id) {
        return Result.ok(stocktakeService.detail(id));
    }
}
