package com.warehouse.stocktake.controller;

import com.warehouse.auth.SecurityUtils;
import com.warehouse.common.CompletionReceipt;
import com.warehouse.common.CreateOrderResult;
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
 * 盘点管理：盘点单的状态流转与实盘数量录入，用于校正账面库存。
 * URL 前缀 /api/stocktake；创建/录入/查询需 stocktake（盘点管理）权限，
 * 开始、完成、取消分别需 stocktake:start / stocktake:complete / stocktake:cancel 权限。
 * 状态流转：DRAFT（草稿）→ COUNTING（盘点中，冻结仓库并生成账面快照）→ COMPLETED（差异已过账）；
 * DRAFT/COUNTING → CANCELLED（已取消，解冻但不改库存）。
 */
@RestController
@RequestMapping("/api/stocktake")
@RequiredArgsConstructor
public class StocktakeController {

    private final StocktakeService stocktakeService;

    /**
     * 创建盘点草稿；clientRequestId 用于幂等，同一创建者重复提交返回同一张单。
     * 需要 stocktake（盘点管理）权限。
     *
     * <p>幂等语义同采购/销售（方案 §5.2）：同一创建者用同一标识重试返回原单及当前状态，
     * 其他创建者使用该标识时返回 403，不暴露原单内容。</p>
     *
     * @param body 请求体，remark 为盘点备注，clientRequestId 为客户端幂等号
     * @return 新建（或幂等命中的原单据）的标识与当前状态
     */
    @PostMapping
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<CreateOrderResult> create(@RequestBody Map<String, String> body) {
        return Result.ok(stocktakeService.create(body.get("remark"), body.get("clientRequestId"),
                SecurityUtils.getUserId()));
    }

    /**
     * 开始盘点：DRAFT → COUNTING，冻结仓库并生成账面库存快照，此后才能录实盘数。
     * 需要 stocktake:start（开始盘点）权限。
     *
     * @param id      盘点单ID
     * @param request 携带 version（乐观锁版本号），防止并发重复开始
     */
    @PostMapping("/{id}/start")
    @PreAuthorize("hasAuthority('stocktake:start')")
    public Result<Void> start(@PathVariable Long id, @RequestBody OperationRequest request) {
        stocktakeService.start(id, request.getVersion(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 录入实盘数量，仅在 COUNTING（盘点中）阶段允许；差异由服务端按账面快照计算。
     * 需要 stocktake（盘点管理）权限。
     *
     * <p>保存实盘必须携带 version（方案 §5.2）：两人基于同一版本分别录入时，
     * 后提交者会收到 409 冲突提示，而不是把先提交者的结果静默覆盖。</p>
     *
     * @param id      盘点单ID
     * @param request 实盘明细（每项含明细ID与实盘数量，可为 0 不可为负）与 version
     */
    @PostMapping("/{id}/input")
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<Void> input(@PathVariable Long id, @Valid @RequestBody StocktakeInputRequest request) {
        stocktakeService.input(id, request);
        return Result.ok();
    }

    /**
     * 完成盘点：COUNTING → COMPLETED，将实盘差异过账到库存并解冻仓库。
     * 需要 stocktake:complete（完成盘点）权限。
     *
     * <p>返回完成回执：逐明细给出差异量与对应流水 ID，无差异明细的流水 ID 为空（方案 §5.2）。
     * 重复完成时返回按原流水重建的同一份回执，不会重复过账。</p>
     *
     * @param id      盘点单ID
     * @param request 携带 version（乐观锁版本号），防止并发重复过账
     * @return 完成回执
     */
    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAuthority('stocktake:complete')")
    public Result<CompletionReceipt> complete(@PathVariable Long id, @RequestBody OperationRequest request) {
        return Result.ok(stocktakeService.complete(id, request.getVersion(), SecurityUtils.getUserId()));
    }

    /**
     * 取消盘点：DRAFT/COUNTING → CANCELLED，解冻仓库但不修改库存。
     * 需要 stocktake:cancel（取消盘点）权限。
     *
     * @param id      盘点单ID
     * @param request 携带 version（乐观锁版本号）与 reason（取消原因）
     */
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('stocktake:cancel')")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody OperationRequest request) {
        stocktakeService.cancel(id, request.getVersion(), request.getReason(), SecurityUtils.getUserId());
        return Result.ok();
    }

    /**
     * 分页查询盘点单，可按状态筛选。
     * 需要 stocktake（盘点管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param status   可选，按盘点状态筛选
     * @return 盘点单分页结果
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<PageResult<StocktakeOrder>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                   @RequestParam(defaultValue = "10") long pageSize,
                                                   @RequestParam(required = false) String status) {
        return Result.ok(stocktakeService.page(pageNum, pageSize, status));
    }

    /**
     * 按 ID 查询盘点单详情。
     * 需要 stocktake（盘点管理）权限。
     *
     * @param id 盘点单ID
     * @return 盘点单详情（含账面数量与实盘数量明细）
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('stocktake')")
    public Result<StocktakeOrder> detail(@PathVariable Long id) {
        return Result.ok(stocktakeService.detail(id));
    }
}
