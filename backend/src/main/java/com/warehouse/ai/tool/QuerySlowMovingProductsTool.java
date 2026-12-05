package com.warehouse.ai.tool;

import com.warehouse.ai.dto.ToolResult;
import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.InventoryRiskData;
import com.warehouse.analytics.service.InventoryRiskService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 滞销商品工具：对应风险分析里的滞销清单（方案 §7.2 工具 3）。
 *
 * <p>需要 dashboard 权限。直接复用 {@link InventoryRiskService} 的 slowMoving 分组，
 * 只回传商品、库存、最后出库时间与滞销天数等精简字段。</p>
 */
@Component
@RequiredArgsConstructor
public class QuerySlowMovingProductsTool extends AbstractAiTool {

    private static final int MAX_DAYS = 180;

    private final InventoryRiskService riskService;

    @Override
    public String name() {
        return "querySlowMovingProducts";
    }

    @Override
    public String description() {
        return "查询滞销商品：距最后一次完成出库已超过指定天数的商品，返回库存、最后出库时间与滞销天数。";
    }

    @Override
    public String requiredPermission() {
        return "dashboard";
    }

    @Override
    public Map<String, Object> parametersSchema() {
        return schema(Map.of(
                "days", prop("integer", "滞销判定阈值天数，1~180，默认 60")));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        Integer days = intOf(args, "days");
        if (days == null) {
            days = 60;
        }
        if (days < 1 || days > MAX_DAYS) {
            return ToolResult.paramError("滞销阈值天数需在 1~" + MAX_DAYS + " 之间");
        }

        AnalyticsResponse<InventoryRiskData> resp = riskService.inventoryRisk(null, false, days);
        List<Map<String, Object>> items = new ArrayList<>();
        for (InventoryRiskData.RiskItem it : resp.getData().getSlowMoving()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productCode", it.getProductCode());
            row.put("productName", it.getProductName());
            row.put("quantity", it.getQuantity());
            row.put("unit", it.getUnitName());
            row.put("lastSaleAt", it.getLastSaleAt());
            row.put("daysSinceLastSale", it.getDaysSinceLastSale());
            items.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("slowMovingDays", days);
        data.put("count", items.size());
        data.put("items", items);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("asOf", resp.getAsOf().toString());
        payload.put("period", resp.getPeriod());
        payload.put("ruleVersion", resp.getRuleVersion());
        payload.put("data", data);
        return ToolResult.success(toJson(payload), resp.getAsOf(), resp.getRuleVersion());
    }
}
