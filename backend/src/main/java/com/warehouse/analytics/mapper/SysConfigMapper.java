package com.warehouse.analytics.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.analytics.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统配置 Mapper，仅需按配置键查询，MyBatis-Plus 的 BaseMapper 已足够。
 */
@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {
}
