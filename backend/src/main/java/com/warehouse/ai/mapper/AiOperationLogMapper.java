package com.warehouse.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.ai.entity.AiOperationLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 审计记录 Mapper，仅做写入与查询，BaseMapper 已足够。
 */
@Mapper
public interface AiOperationLogMapper extends BaseMapper<AiOperationLog> {
}
