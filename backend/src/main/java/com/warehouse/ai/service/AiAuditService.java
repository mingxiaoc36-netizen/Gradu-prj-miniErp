package com.warehouse.ai.service;

import com.warehouse.ai.entity.AiOperationLog;
import com.warehouse.ai.mapper.AiOperationLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 审计服务（方案 §9）。
 *
 * <p>用 REQUIRES_NEW 独立短事务落库：即便调用方处于某个业务事务中，审计也
 * 独立提交、不随业务回滚。审计写入失败只记日志、绝不向上抛异常——审计是旁路，
 * 不能反过来影响对话或业务。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiAuditService {

    private final AiOperationLogMapper mapper;

    /**
     * 记录一条工具调用审计。
     *
     * @param log 已填充字段的审计实体
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiOperationLog entity) {
        try {
            mapper.insert(entity);
        } catch (Exception e) {
            log.warn("AI 审计写入失败（不影响对话）：{}", e.getMessage());
        }
    }
}
