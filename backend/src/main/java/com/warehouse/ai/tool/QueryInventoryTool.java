package com.warehouse.ai.tool;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.ai.dto.ToolResult;
import com.warehouse.analytics.service.AnalyticsConfigService;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 查询库存工具：对应库存页的实时库存与最低库存查询（方案 §7.2 工具 1）。
 *
 * <p>需要 inventory 权限（与 /inventory/page 一致）。只返回数量、单位、是否低库存等
 * 精简字段，不返回电话、地址等任何敏感信息（方案 §8 数据最小化）。</p>
 */
@Component
@RequiredArgsConstructor
public class QueryInventoryTool extends AbstractAiTool {

    private static final long WAREHOUSE_ID = 1L;

    /** 单次返回上限，避免全表倾泻给模型 */
    private static final int MAX_ROWS = 50;

    private final InventoryMapper inventoryMapper;
    private final ProductMapper productMapper;
    private final AnalyticsConfigService configService;

    @Override
    public String name() {
        return "queryInventory";
    }

    @Override
    public String description() {
        return "查询默认仓库的商品实时库存与最低库存预警线。支持按商品编码或名称模糊搜索、"
                + "只看库存量不高于最低库存的商品。返回数量、单位、是否低库存。";
    }

    @Override
    public String requiredPermission() {
        return "inventory";
    }

    @Override
    public Map<String, Object> parametersSchema() {
        return schema(Map.of(
                "keyword", prop("string", "商品编码或名称的关键词，用于模糊匹配；留空返回全部"),
                "onlyLowStock", prop("boolean", "为 true 时只返回库存量不高于最低库存的商品")));
    }

    @Override
    public ToolResult execute(Map<String, Object> args) {
        String keyword = str(args, "keyword");
        Boolean onlyLowStock = bool(args, "onlyLowStock");

        List<Long> productIds = null;
        if (StringUtils.hasText(keyword)) {
            productIds = productMapper.selectList(Wrappers.<Product>lambdaQuery()
                            .like(Product::getProductCode, keyword)
                            .or().like(Product::getProductName, keyword))
                    .stream().map(Product::getId).toList();
            if (productIds.isEmpty()) {
                return success(buildResult(List.of(), keyword, onlyLowStock));
            }
        }

        List<Inventory> list = inventoryMapper.selectList(Wrappers.<Inventory>lambdaQuery()
                .eq(Inventory::getWarehouseId, WAREHOUSE_ID)
                .in(productIds != null, Inventory::getProductId, productIds)
                .apply(Boolean.TRUE.equals(onlyLowStock),
                        "quantity <= minimum_quantity AND minimum_quantity > 0")
                .orderByAsc(Inventory::getProductId)
                .last("LIMIT " + MAX_ROWS));

        fillProductInfo(list);
        return success(buildResult(list, keyword, onlyLowStock));
    }

    /** 成功返回：带数据时点与规则版本，供审计与模型解释时引用 */
    private ToolResult success(Map<String, Object> payload) {
        return ToolResult.success(toJson(payload),
                LocalDateTime.now(AnalyticsConfigService.ZONE), configService.getRuleVersion());
    }

    private Map<String, Object> buildResult(List<Inventory> list, String keyword, Boolean onlyLowStock) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inventory inv : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("productCode", inv.getProductCode());
            row.put("productName", inv.getProductName());
            row.put("quantity", inv.getQuantity());
            row.put("minimumQuantity", inv.getMinimumQuantity());
            row.put("unit", inv.getUnitName());
            row.put("lowStock", inv.getQuantity() != null && inv.getMinimumQuantity() != null
                    && inv.getQuantity().compareTo(inv.getMinimumQuantity()) <= 0);
            rows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("asOf", LocalDateTime.now(AnalyticsConfigService.ZONE).toString());
        result.put("filters", Map.of("keyword", keyword == null ? "" : keyword,
                "onlyLowStock", onlyLowStock == null ? false : onlyLowStock));
        result.put("count", rows.size());
        result.put("items", rows);
        return result;
    }

    private void fillProductInfo(List<Inventory> list) {
        if (list.isEmpty()) {
            return;
        }
        List<Long> ids = list.stream().map(Inventory::getProductId).distinct().toList();
        Map<Long, Product> productMap = productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        for (Inventory inv : list) {
            Product p = productMap.get(inv.getProductId());
            if (p != null) {
                inv.setProductCode(p.getProductCode());
                inv.setProductName(p.getProductName());
                inv.setUnitName(p.getUnitName());
            }
        }
    }
}
