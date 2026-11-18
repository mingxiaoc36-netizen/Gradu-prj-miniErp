package com.warehouse.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统权限（菜单 / 按钮 / 接口）：用 parent_id 构成权限树，
 * 是 RBAC 授权的最小单位，权限类型区分菜单、按钮与后端接口。
 */
@Data
@TableName("sys_permission")
public class SysPermission {

    /** 自增主键，唯一标识一个权限 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父权限ID，关联 sys_permission.id；为 null 表示顶级权限（如一级菜单） */
    private Long parentId;

    /** 权限标识，VARCHAR(100) 且唯一，如菜单编码或接口编码 */
    private String permissionCode;

    /** 权限名称，用于界面展示 */
    private String permissionName;

    /** 权限类型，VARCHAR(20)：区分菜单 / 按钮 / 接口三类资源 */
    private String permissionType;

    /** 菜单路由路径，仅菜单类型使用，供前端生成导航 */
    private String routePath;

    /** 排序号，值越小越靠前，控制同级权限的展示顺序 */
    private Integer sortNo;

    /** 状态：1 启用 / 0 停用；停用后不再参与授权 */
    private Integer status;

    /** 权限创建时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次权限变更时刷新 */
    private LocalDateTime updatedAt;
}
