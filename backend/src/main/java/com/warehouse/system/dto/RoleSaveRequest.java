package com.warehouse.system.dto;

import lombok.Data;

import java.util.List;

/**
 * 角色保存请求：新增或修改角色时接收表单数据；
 * permissionIds 为重新分配给该角色的权限集合，保存时全量覆盖原有授权。
 */
@Data
public class RoleSaveRequest {

    /** 角色ID，新增时不传，修改时必传 */
    private Long id;

    /** 角色编码，唯一，便于按编码判断权限 */
    private String roleCode;

    /** 角色名称，用于界面展示 */
    private String roleName;

    /** 状态：1 启用 / 0 停用 */
    private Integer status;

    /** 备注，说明角色职责 */
    private String remark;

    /** 分配给该角色的权限ID列表，保存时全量覆盖旧授权 */
    private List<Long> permissionIds;
}
