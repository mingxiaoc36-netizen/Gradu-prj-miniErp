package com.warehouse.analytics.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统配置：以键值对形式保存统计口径等运行期可调整的参数。
 *
 * <p>首版承载两项：analytics.reliable_data_start（可靠数据起点）与
 * analytics.rule_version（规则版本号）。放在数据库而非配置文件，
 * 是为了能在演示中切换起点后立刻看到观测判定变化，无需重启服务。</p>
 */
@Data
@TableName("sys_config")
public class SysConfig {

    /** 自增主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 配置键，唯一 */
    private String configKey;

    /** 配置值，统一按字符串存储，由 valueType 决定解析方式 */
    private String configValue;

    /** 值类型：STRING / DATE / INT */
    private String valueType;

    /** 说明，便于运维与答辩时解释用途 */
    private String remark;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
