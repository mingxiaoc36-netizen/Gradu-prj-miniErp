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
 * 库存风险诊断工具：对应风险分析页（方案 §7.2 工具 4）。
 *
 * <p>需要 dashboard 权限。回传逐品的水位、动销、提前期、在途与风险结论，
 * 其中 riskReasons 已是后端算好的可读说明，模型只需如实转述、不得自行编造数字。</p>
 */
@Component
@RequiredArgsConstructor
public class AnalyzeInventoryRiskTool extends AbstractAiTool {

    private final InventoryRiskService riskService;

    @Override
    public String name() {
        return "analyzeInventoryRisk";
    }

    @Override
    public String description() {
        return "诊断商品库存风险：当前库存、安全库存、30 天销量、可售天数、采购提前期、有效在途、"
                + "风险等级（HIGH/MEDIUM/LOW/DATA_INSUFFICIENT）及风险原因。可按商品编码或名称筛选。";
    }

    @Override
    public String requiredPermission() {
        return "dashboard";
    }

    @Override
    public Map<String, Object> parametersSchema() {
        return schema(Map.of(
                "keyword", prop("string", "商品编码或名称的关键词，用于筛选；留空返回全部商品")));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String keyword = str(args, "keyword");
        AnalyticsResponse<InventoryRiskData> resp = riskService.inventoryRisk(keyword, false, null);

        List<Map<String, Object>> items = new ArrayList<>();
        for (InventoryRiskData.RiskItem it : resp.getData().getItems()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productCode", it.getProductCode());
            row.put("productName", it.getProductName());
            row.put("quantity", it.getQuantity());
            row.put("minimumQuantity", it.getMinimumQuantity());
            row.put("unit", it.getUnitName());
            row.put("lowStock", it.isLowStock());
            row.put("unitSales30d", it.getUnitSales());
            row.put("coverDays", it.getCoverDays());
            row.put("leadTimeDays", it.getLeadTime());
            row.put("leadTimeSource", it.getLeadTimeSource());
            row.put("inTransit", it.getInTransit());
            row.put("overdueInTransitCount", it.getOverdueInTransit() == null ? 0 : it.getOverdueInTransit().size());
            row.put("observable", it.isObservable());
            row.put("observedDays", it.getObservedDays());
            row.put("riskLevel", it.getRiskLevel());
            row.put("riskReasons", it.getRiskReasons());
            row.put("warnings", it.getWarnings());
            row.put("firstNegativeInLead", it.getFirstNegativeInLead());
            row.put("firstBelowSafetyInLead", it.getFirstBelowSafetyInLead());
            row.put("laterShortageBucket", it.getLaterShortageBucket());
            items.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reliableDataStart", resp.getData().getReliableDataStart());
        data.put("summary", resp.getData().getSummary());
        data.put("count", items.size());
        data.put("items", items);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("asOf", resp.getAsOf().toString());
        payload.put("period", resp.getPeriod());
        payload.put("ruleVersion", resp.getRuleVersion());
        payload.put("warnings", resp.getWarnings());
        payload.put("data", data);
        return ToolResult.success(toJson(payload), resp.getAsOf(), resp.getRuleVersion());
    }
}
