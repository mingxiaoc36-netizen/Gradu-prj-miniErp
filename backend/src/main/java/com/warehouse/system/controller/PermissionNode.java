package com.warehouse.system.controller;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 权限树节点
 */
@Data
public class PermissionNode {

    private Long id;

    private Long parentId;

    private String permissionCode;

    private String permissionName;

    private String permissionType;

    private List<PermissionNode> children = new ArrayList<>();
}
