package com.warehouse.ai.tool;

import com.warehouse.ai.dto.ToolResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AI 五个只读工具的集成测试（阶段五 M3 门槛）。
 *
 * <p>启动完整 Spring 上下文与内存 H2，直接调用工具的 execute 验证：
 * 正确参数返回正确数据、越界参数返回 invalid_param、权限码与方案一致。
 * 工具级"无权限拒绝"由编排层处理，这里只验证工具自身的参数校验与数据来源。</p>
 */
@SpringBootTest
class AiToolTest {

    @Autowired
    private QueryInventoryTool queryInventoryTool;
    @Autowired
    private QuerySalesStatisticsTool querySalesStatisticsTool;
    @Autowired
    private QuerySlowMovingProductsTool querySlowMovingProductsTool;
    @Autowired
    private AnalyzeInventoryRiskTool analyzeInventoryRiskTool;
    @Autowired
    private GeneratePurchaseSuggestionTool generatePurchaseSuggestionTool;

    @Test
    @DisplayName("库存查询：返回商品库存与最低库存字段")
    void queryInventoryReturnsStock() {
        ToolResult r = queryInventoryTool.execute(Map.of());
        assertTrue(r.isOk());
        assertTrue(r.getContent().contains("items"));
        assertTrue(r.getContent().contains("quantity"));
        assertTrue(r.getContent().contains("minimumQuantity"));
    }

    @Test
    @DisplayName("库存查询：只查低库存时仍返回成功")
    void queryInventoryLowStock() {
        ToolResult r = queryInventoryTool.execute(Map.of("onlyLowStock", true));
        assertTrue(r.isOk());
        assertTrue(r.getContent().contains("lowStock"));
    }

    @Test
    @DisplayName("销售统计：排行条数越界返回 invalid_param")
    void salesStatisticsRejectsLargeLimit() {
        ToolResult r = querySalesStatisticsTool.execute(Map.of("limit", 100));
        assertFalse(r.isOk());
        assertEquals("invalid_param", r.getErrorCode());
    }

    @Test
    @DisplayName("销售统计：日期格式错误返回 invalid_param")
    void salesStatisticsRejectsBadDate() {
        ToolResult r = querySalesStatisticsTool.execute(Map.of("startDate", "2026-13-99"));
        assertFalse(r.isOk());
        assertEquals("invalid_param", r.getErrorCode());
    }

    @Test
    @DisplayName("滞销查询：阈值越界返回 invalid_param")
    void slowMovingRejectsBadDays() {
        ToolResult r = querySlowMovingProductsTool.execute(Map.of("days", 999));
        assertFalse(r.isOk());
        assertEquals("invalid_param", r.getErrorCode());
    }

    @Test
    @DisplayName("风险诊断：返回含风险等级的商品列表")
    void analyzeRiskReturnsItems() {
        ToolResult r = analyzeInventoryRiskTool.execute(Map.of());
        assertTrue(r.isOk());
        assertTrue(r.getContent().contains("riskLevel"));
        assertTrue(r.getContent().contains("riskReasons"));
    }

    @Test
    @DisplayName("采购建议：返回建议量与计算依据")
    void suggestionReturnsItems() {
        ToolResult r = generatePurchaseSuggestionTool.execute(Map.of());
        assertTrue(r.isOk());
        assertTrue(r.getContent().contains("suggestionQuantity"));
        assertTrue(r.getContent().contains("urgency"));
        // 结构化数据同步返回给前端渲染填单卡片
        assertNotNull(r.getData());
    }

    @Test
    @DisplayName("权限码与方案一致：库存→inventory，其余→dashboard")
    void requiredPermissionsMatchSpec() {
        assertEquals("inventory", queryInventoryTool.requiredPermission());
        assertEquals("dashboard", querySalesStatisticsTool.requiredPermission());
        assertEquals("dashboard", querySlowMovingProductsTool.requiredPermission());
        assertEquals("dashboard", analyzeInventoryRiskTool.requiredPermission());
        assertEquals("dashboard", generatePurchaseSuggestionTool.requiredPermission());
    }
}
