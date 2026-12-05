package com.warehouse.ai.tool;

import com.warehouse.ai.dto.ToolResult;
import com.warehouse.analytics.dto.AnalyticsResponse;
import com.warehouse.analytics.dto.PurchaseSuggestionData;
import com.warehouse.analytics.service.PurchaseSuggestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 采购建议工具：对应采购建议接口（方案 §7.2 工具 5）。
 *
 * <p>需要 dashboard 权限。只读——只返回目标库存与建议量，不创建任何单据；
 * 用户把建议量填入普通采购草稿后，保存与确认仍走既有采购接口与 RBAC（方案 §7.4）。</p>
 */
@Component
@RequiredArgsConstructor
public class GeneratePurchaseSuggestionTool extends AbstractAiTool {

    private final PurchaseSuggestionService suggestionService;

    @Override
    public String name() {
        return "generatePurchaseSuggestion";
    }

    @Override
    public String description() {
        return "生成采购建议：给出每个商品的目标库存与建议采购量，并说明计算依据、紧急程度（URGENT/NORMAL/CHASE/NONE）"
                + "与在途情况。可指定单个商品或全部商品。该操作只读，不会创建采购单。";
    }

    @Override
    public String requiredPermission() {
        return "dashboard";
    }

    @Override
    public Map<String, Object> parametersSchema() {
        return schema(Map.of(
                "productId", prop("integer", "商品 ID，指定单个商品；留空返回全部商品"),
                "keyword", prop("string", "商品编码或名称关键词，用于筛选；与 productId 二选一")));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        Long productId = longOf(args, "productId");
        String keyword = str(args, "keyword");

        AnalyticsResponse<PurchaseSuggestionData> resp = suggestionService.suggest(productId);

        List<PurchaseSuggestionData.Suggestion> filtered = resp.getData().getItems();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.toLowerCase(Locale.ROOT);
            filtered = filtered.stream()
                    .filter(s -> contains(s.getProductCode(), kw) || contains(s.getProductName(), kw))
                    .toList();
        }

        List<Map<String, Object>> items = new ArrayList<>();
        for (PurchaseSuggestionData.Suggestion s : filtered) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productId", s.getProductId());
            row.put("productCode", s.getProductCode());
            row.put("productName", s.getProductName());
            row.put("quantity", s.getQuantity());
            row.put("minimumQuantity", s.getMinimumQuantity());
            row.put("unit", s.getUnitName());
            row.put("unitSales30d", s.getUnitSales());
            row.put("leadTimeDays", s.getLeadTime());
            row.put("inTransit", s.getInTransit());
            row.put("targetStock", s.getTargetStock());
            row.put("suggestionQuantity", s.getSuggestionQuantity());
            row.put("basis", s.getBasis());
            row.put("urgency", s.getUrgency());
            row.put("firstNegativeInLead", s.getFirstNegativeInLead());
            row.put("overdueInTransitCount", s.getOverdueInTransitCount());
            row.put("beyondHorizonInTransitCount", s.getBeyondHorizonInTransitCount());
            row.put("reasons", s.getReasons());
            row.put("warnings", s.getWarnings());
            items.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("coverPeriodDays", resp.getData().getCoverPeriod());
        data.put("summary", resp.getData().getSummary());
        data.put("count", items.size());
        data.put("items", items);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("asOf", resp.getAsOf().toString());
        payload.put("period", resp.getPeriod());
        payload.put("ruleVersion", resp.getRuleVersion());
        payload.put("data", data);
        return ToolResult.success(toJson(payload), items, resp.getAsOf(), resp.getRuleVersion());
    }

    private boolean contains(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }
}
