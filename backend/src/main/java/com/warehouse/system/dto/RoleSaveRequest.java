package com.warehouse.system.dto;

import lombok.Data;

import java.util.List;

/**
 * 角色保存请求
 */
@Data
public class RoleSaveRequest {

    private Long id;

    private String roleCode;

    private String roleName;

    private Integer status;

    private String remark;

    private List<Long> permissionIds;
}
