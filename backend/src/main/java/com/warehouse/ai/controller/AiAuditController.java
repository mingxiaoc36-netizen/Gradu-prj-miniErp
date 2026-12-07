package com.warehouse.ai.controller;

import com.warehouse.ai.dto.AiOperationLogView;
import com.warehouse.ai.service.AiAuditService;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 工具调用审计查询接口（方案 §9、答辩演示第 9 步）。URL 前缀 /api/ai。
 *
 * <p>只读分页查询 ai_operation_log：支持按工具名、执行状态筛选，按时间倒序返回，
 * 供"AI 助手 → 调用日志"抽屉展示"谁在什么时间调用了哪个工具、结果如何、耗时多少"。
 * 仅 ADMIN 可见（权限码 {@code ai:audit}），审计记录不对外部业务角色开放。</p>
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiAuditController {

    private final AiAuditService auditService;

    /**
     * 分页查询工具调用审计记录。
     *
     * @param pageNum         页码，从 1 开始
     * @param pageSize        每页条数（上限 100，防止一次拉取过多）
     * @param toolName        可选，按工具名精确筛选
     * @param executionStatus 可选，按执行状态筛选（SUCCESS/PERMISSION_DENIED/PARAM_ERROR/ERROR/TIMEOUT）
     * @return 审计记录分页结果
     */
    @GetMapping("/operation-logs")
    @PreAuthorize("hasAuthority('ai:audit')")
    public Result<PageResult<AiOperationLogView>> page(@RequestParam(defaultValue = "1") long pageNum,
                                                       @RequestParam(defaultValue = "10") long pageSize,
                                                       @RequestParam(required = false) String toolName,
                                                       @RequestParam(required = false) String executionStatus) {
        return Result.ok(auditService.page(pageNum, pageSize, toolName, executionStatus));
    }
}
