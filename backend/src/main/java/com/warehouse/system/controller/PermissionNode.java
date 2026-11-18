package com.warehouse.system.controller;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限树节点：把 sys_permission 的平铺记录按 parent_id 组装成层级结构，
 * 供前端菜单导航与权限树展示；非数据库实体。
 */
@Data
public class PermissionNode {

    /** 权限ID，对应 sys_permission.id */
    private Long id;

    /** 父权限ID，为 null 表示顶级权限 */
    private Long parentId;

    /** 权限标识，来自 sys_permission.permission_code */
    private String permissionCode;

    /** 权限名称，来自 sys_permission.permission_name */
    private String permissionName;

    /** 权限类型：菜单 / 按钮 / 接口 */
    private String permissionType;

    /** 子权限节点列表，叶子节点为空列表 */
    private List<PermissionNode> children = new ArrayList<>();
}
