package com.warehouse.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统角色：权限分配的单位，用户通过角色间接获得权限；
 * 与权限是多对多关系，通过 sys_role_permission 关联表维护。
 */
@Data
@TableName("sys_role")
public class SysRole {

    /** 自增主键，唯一标识一个角色 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 角色编码，VARCHAR(50) 且唯一，便于代码中按编码判断权限 */
    private String roleCode;

    /** 角色名称，用于界面展示 */
    private String roleName;

    /** 状态：1 启用 / 0 停用；停用后不再参与授权 */
    private Integer status;

    /** 备注，说明该角色的职责或用途 */
    private String remark;

    /** 角色创建时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次角色变更时刷新 */
    private LocalDateTime updatedAt;
}
