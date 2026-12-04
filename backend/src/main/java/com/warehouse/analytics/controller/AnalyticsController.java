package com.warehouse.analytics.controller;

import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.InventoryRiskData;
import com.warehouse.analytics.dto.OverviewData;
import com.warehouse.analytics.dto.PurchaseSuggestionData;
import com.warehouse.analytics.service.AnalyticsService;
import com.warehouse.analytics.service.InventoryRiskService;
import com.warehouse.analytics.service.PurchaseSuggestionService;
import com.warehouse.common.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 统计分析接口。URL 前缀 /api/analytics。
 *
 * <p>按方案 C4 的决策，S2/S3/S4 各为一个聚合接口，一次请求拿全一组结果，
 * 不再拆 /trend、/ranking、/low-stock 等子端点——拆开会让同一页面上的
 * 数字来自不同快照，出现"总额与趋势对不上"的问题。</p>
 *
 * <p>权限沿用已有的 dashboard（统计看板）权限，与前端看板菜单一致，
 * 不新增权限点，避免同步改动角色配置与菜单表。</p>
 */
@RestController
@RequestMapping("/api/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final InventoryRiskService riskService;
    private final PurchaseSuggestionService suggestionService;

    /**
     * 经营统计总览（S2）：采购/销售汇总、日序列、商品排行、分类占比、上下游 TOP。
     *
     * @param startDate 区间起点（含），缺省为 endDate 前 30 天
     * @param endDate   区间终点（不含），缺省为今天
     * @param limit     排行条数，1~20，缺省 10
     */
    @GetMapping("/overview")
    @PreAuthorize("hasAuthority('dashboard')")
    public Result<AnalyticsResponse<OverviewData>> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer limit) {
        return Result.ok(analyticsService.overview(startDate, endDate, limit));
    }

    /**
     * 库存风险诊断（S3）：逐品水位、动销、提前期、在途投影与风险等级。
     *
     * <p>一个接口返回 items / lowStock / slowMoving / insufficient 四组结果，
     * 四者共用同一快照与同一口径，避免列表与等级互相矛盾。</p>
     *
     * @param keyword        可选，按商品编码或名称模糊匹配
     * @param onlyLowStock   可选，只看 Q ≤ S 的商品
     * @param slowMovingDays 可选，滞销阈值天数，默认 60，上限 180
     */
    @GetMapping("/inventory-risk")
    @PreAuthorize("hasAuthority('dashboard')")
    public Result<AnalyticsResponse<InventoryRiskData>> inventoryRisk(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean onlyLowStock,
            @RequestParam(required = false) Integer slowMovingDays) {
        return Result.ok(riskService.inventoryRisk(keyword, onlyLowStock, slowMovingDays));
    }

    /**
     * 采购建议（S4）：目标库存与建议采购量，附带催交提示。
     *
     * <p>只读接口，不创建任何单据。用户把建议填入普通采购草稿后，
     * 保存与确认仍走既有采购接口与 RBAC，模型与统计服务都不写业务数据。</p>
     *
     * @param productId 可选，指定商品；为空返回全部商品
     */
    @GetMapping("/purchase-suggestion")
    @PreAuthorize("hasAuthority('dashboard')")
    public Result<AnalyticsResponse<PurchaseSuggestionData>> purchaseSuggestion(
            @RequestParam(required = false) Long productId) {
        return Result.ok(suggestionService.suggest(productId));
    }
}
