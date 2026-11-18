package com.warehouse.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统用户：登录与权限控制的主体，保存账号、密码哈希和启用状态；
 * 实际权限由其关联的角色决定，roleIds 用于承载分配结果（非数据库字段）。
 */
@Data
@TableName("sys_user")
public class SysUser {

    /** 自增主键，唯一标识一个用户 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录账号，VARCHAR(50) 且唯一，用于登录和系统内识别 */
    private String username;

    /** 密码哈希，存储加密后的摘要而非明文密码 */
    private String passwordHash;

    /** 用户真实姓名，用于界面显示和操作留痕 */
    private String realName;

    /** 手机号，唯一约束，可用于登录或找回账号 */
    private String phone;

    /** 状态：1 启用 / 0 停用；停用后无法登录 */
    private Integer status;

    /** 账号创建时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次账号变更时刷新 */
    private LocalDateTime updatedAt;

    /** 角色 ID 列表（非数据库字段） */
    @TableField(exist = false)
    private List<Long> roleIds;
}
