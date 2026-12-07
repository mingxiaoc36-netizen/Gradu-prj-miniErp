package com.warehouse.ai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.ai.dto.AiOperationLogView;
import com.warehouse.ai.entity.AiOperationLog;
import com.warehouse.ai.mapper.AiOperationLogMapper;
import com.warehouse.common.PageResult;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * AI 审计服务（方案 §9）。
 *
 * <p>写入：用 REQUIRES_NEW 独立短事务落库——即便调用方处于某个业务事务中，审计也
 * 独立提交、不随业务回滚。审计写入失败只记日志、绝不向上抛异常——审计是旁路，
 * 不能反过来影响对话或业务。</p>
 *
 * <p>查询：供"AI 助手 → 调用日志"抽屉只读分页展示，按时间倒序并补全操作人姓名。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiAuditService {

    /** 单页上限，避免一次拉取过多审计记录 */
    private static final long MAX_PAGE_SIZE = 100L;

    private final AiOperationLogMapper mapper;
    private final SysUserMapper userMapper;

    /**
     * 记录一条工具调用审计。
     *
     * @param entity 已填充字段的审计实体
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiOperationLog entity) {
        try {
            mapper.insert(entity);
        } catch (Exception e) {
            log.warn("AI 审计写入失败（不影响对话）：{}", e.getMessage());
        }
    }

    /**
     * 分页查询审计记录（只读）。
     *
     * @param pageNum         页码，从 1 开始
     * @param pageSize        每页条数，上限 100
     * @param toolName        可选，按工具名精确筛选
     * @param executionStatus 可选，按执行状态筛选
     * @return 审计记录分页结果（含操作人用户名/姓名）
     */
    @Transactional(readOnly = true)
    public PageResult<AiOperationLogView> page(long pageNum, long pageSize,
                                               String toolName, String executionStatus) {
        Page<AiOperationLog> page = new Page<>(Math.max(1, pageNum),
                Math.min(Math.max(1, pageSize), MAX_PAGE_SIZE));
        LambdaQueryWrapper<AiOperationLog> wrapper = new LambdaQueryWrapper<AiOperationLog>()
                .eq(StringUtils.hasText(toolName), AiOperationLog::getToolName, toolName)
                .eq(StringUtils.hasText(executionStatus), AiOperationLog::getExecutionStatus, executionStatus)
                .orderByDesc(AiOperationLog::getCreatedAt)
                .orderByDesc(AiOperationLog::getId);
        IPage<AiOperationLog> result = mapper.selectPage(page, wrapper);

        // 批量取操作人姓名，避免逐行回查用户表
        Set<Long> userIds = result.getRecords().stream()
                .map(AiOperationLog::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, SysUser> users = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(SysUser::getId, Function.identity()));

        List<AiOperationLogView> views = result.getRecords().stream()
                .map(log -> toView(log, users.get(log.getUserId())))
                .toList();
        return PageResult.of(result.getTotal(), views);
    }

    private AiOperationLogView toView(AiOperationLog log, SysUser user) {
        AiOperationLogView view = new AiOperationLogView();
        view.setId(log.getId());
        view.setRequestId(log.getRequestId());
        view.setToolCallId(log.getToolCallId());
        view.setUserId(log.getUserId());
        if (user != null) {
            view.setUsername(user.getUsername());
            view.setRealName(user.getRealName());
        }
        view.setWarehouseId(log.getWarehouseId());
        view.setModelName(log.getModelName());
        view.setPromptVersion(log.getPromptVersion());
        view.setToolName(log.getToolName());
        view.setRequestParamsSummary(log.getRequestParamsSummary());
        view.setResponseSummary(log.getResponseSummary());
        view.setDataAsOf(log.getDataAsOf());
        view.setRuleVersion(log.getRuleVersion());
        view.setExecutionStatus(log.getExecutionStatus());
        view.setErrorCode(log.getErrorCode());
        view.setDurationMs(log.getDurationMs());
        view.setCreatedAt(log.getCreatedAt());
        return view;
    }
}
