package com.warehouse.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.ai.dto.AiOperationLogView;
import com.warehouse.ai.entity.AiOperationLog;
import com.warehouse.ai.mapper.AiOperationLogMapper;
import com.warehouse.common.PageResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * AI 审计服务测试（阶段五 §9）。
 *
 * <p>验证审计落库字段完整，以及 (request_id, tool_call_id) 唯一约束下重复写入
 * 不会抛异常破坏对话——审计是旁路，失败只记日志、不阻断。</p>
 */
@SpringBootTest
class AiAuditServiceTest {

    @Autowired
    private AiAuditService auditService;

    @Autowired
    private AiOperationLogMapper mapper;

    @Test
    @DisplayName("审计落库成功，关键字段完整")
    void recordSucceeds() {
        AiOperationLog log = new AiOperationLog();
        log.setRequestId("test-req-001");
        log.setToolCallId("test-call-001");
        log.setUserId(1L);
        log.setWarehouseId(1L);
        log.setModelName("deepseek-chat");
        log.setPromptVersion("v1");
        log.setToolName("analyzeInventoryRisk");
        log.setRequestParamsSummary("{}");
        log.setResponseSummary("riskLevel=HIGH");
        log.setDataAsOf(LocalDateTime.now());
        log.setRuleVersion("v1");
        log.setExecutionStatus("SUCCESS");
        log.setDurationMs(10L);
        auditService.record(log);

        AiOperationLog saved = mapper.selectOne(Wrappers.<AiOperationLog>lambdaQuery()
                .eq(AiOperationLog::getRequestId, "test-req-001"));
        assertNotNull(saved);
        assertEquals("SUCCESS", saved.getExecutionStatus());
        assertEquals("analyzeInventoryRisk", saved.getToolName());
        assertEquals("deepseek-chat", saved.getModelName());
    }

    @Test
    @DisplayName("同 request_id+tool_call_id 重复写入不抛异常且只保留一条")
    void duplicateRecordDoesNotThrow() {
        auditService.record(build("test-req-002", "test-call-002"));
        auditService.record(build("test-req-002", "test-call-002"));

        Long count = mapper.selectCount(Wrappers.<AiOperationLog>lambdaQuery()
                .eq(AiOperationLog::getRequestId, "test-req-002"));
        assertEquals(1L, count);
    }

    @Test
    @DisplayName("分页查询补齐操作人姓名，并支持按工具与状态筛选")
    void pageReturnsViewWithOperator() {
        auditService.record(build("test-req-003", "test-call-003"));

        PageResult<AiOperationLogView> result = auditService.page(1, 10, "queryInventory", "SUCCESS");
        assertTrue(result.getTotal() >= 1, "按工具与状态筛选应命中刚写入的记录");
        AiOperationLogView view = result.getRecords().stream()
                .filter(v -> "test-req-003".equals(v.getRequestId()))
                .findFirst()
                .orElseThrow();
        assertEquals("admin", view.getUsername());
        assertEquals("系统管理员", view.getRealName());
        assertEquals("queryInventory", view.getToolName());
        assertEquals("SUCCESS", view.getExecutionStatus());
    }

    private AiOperationLog build(String requestId, String callId) {
        AiOperationLog log = new AiOperationLog();
        log.setRequestId(requestId);
        log.setToolCallId(callId);
        log.setUserId(1L);
        log.setWarehouseId(1L);
        log.setToolName("queryInventory");
        log.setExecutionStatus("SUCCESS");
        log.setDurationMs(5L);
        return log;
    }
}
