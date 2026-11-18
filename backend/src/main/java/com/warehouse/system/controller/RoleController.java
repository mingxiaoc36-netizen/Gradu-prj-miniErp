package com.warehouse.system.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.common.BusinessException;
import com.warehouse.common.Result;
import com.warehouse.system.dto.RoleSaveRequest;
import com.warehouse.system.entity.SysPermission;
import com.warehouse.system.entity.SysRole;
import com.warehouse.system.mapper.SysPermissionMapper;
import com.warehouse.system.mapper.SysRoleMapper;
import com.warehouse.system.mapper.SysRolePermissionMapper;
import com.warehouse.system.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 角色与权限管理：维护角色、为角色分配权限，并提供权限树供前端配置勾选。
 * URL 前缀 /api/system（相关接口再带 /role 或 /permission 子路径）；
 * 角色增删改与权限分配需 system:role（角色管理）权限，角色列表与权限树放宽为角色管理或用户管理权限。
 */
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class RoleController {

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;

    /**
     * 返回全部角色，供用户管理页面分配角色时选择。
     * 需要角色管理或用户管理权限。
     *
     * @return 角色列表（按ID排序）
     */
    @GetMapping("/role/list")
    @PreAuthorize("hasAnyAuthority('system:role','system:user')")
    public Result<List<SysRole>> list() {
        return Result.ok(roleMapper.selectList(
                Wrappers.<SysRole>lambdaQuery().orderByAsc(SysRole::getId)));
    }

    /**
     * 查询指定角色已分配的权限ID，用于前端回显权限树的勾选状态。
     * 需要 system:role（角色管理）权限。
     *
     * @param id 角色ID
     * @return 该角色的权限ID列表
     */
    @GetMapping("/role/{id}/permissions")
    @PreAuthorize("hasAuthority('system:role')")
    public Result<List<Long>> permissions(@PathVariable Long id) {
        return Result.ok(rolePermissionMapper.selectPermissionIdsByRoleId(id));
    }

    /**
     * 新建角色：角色编码必须唯一，并同步写入所选权限。
     * 需要 system:role（角色管理）权限。
     *
     * @param request 角色保存请求，含编码、名称、状态、备注与权限ID列表
     */
    @PostMapping("/role")
    @PreAuthorize("hasAuthority('system:role')")
    public Result<Void> add(@RequestBody RoleSaveRequest request) {
        if (roleMapper.selectCount(Wrappers.<SysRole>lambdaQuery()
                .eq(SysRole::getRoleCode, request.getRoleCode())) > 0) {
            throw new BusinessException("角色编码已存在");
        }
        SysRole role = new SysRole();
        role.setRoleCode(request.getRoleCode());
        role.setRoleName(request.getRoleName());
        role.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        role.setRemark(request.getRemark());
        roleMapper.insert(role);
        savePermissions(role.getId(), request.getPermissionIds());
        return Result.ok();
    }

    /**
     * 修改角色名称、状态与备注；传权限ID列表时先删后增、重新分配权限。
     * 需要 system:role（角色管理）权限。
     *
     * @param request 角色保存请求，id 必填，其余为待更新字段
     */
    @PutMapping("/role")
    @PreAuthorize("hasAuthority('system:role')")
    public Result<Void> update(@RequestBody RoleSaveRequest request) {
        if (request.getId() == null) {
            throw new BusinessException("缺少角色 ID");
        }
        SysRole role = roleMapper.selectById(request.getId());
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        role.setRoleName(request.getRoleName());
        if (request.getStatus() != null) {
            role.setStatus(request.getStatus());
        }
        role.setRemark(request.getRemark());
        roleMapper.updateById(role);
        if (request.getPermissionIds() != null) {
            savePermissions(role.getId(), request.getPermissionIds());
        }
        return Result.ok();
    }

    /**
     * 删除角色及其权限关系；已分配给用户的角色禁止删除，避免用户持有无效角色。
     * 需要 system:role（角色管理）权限。
     *
     * @param id 角色ID
     */
    @DeleteMapping("/role/{id}")
    @PreAuthorize("hasAuthority('system:role')")
    public Result<Void> delete(@PathVariable Long id) {
        if (userRoleMapper.countByRoleId(id) > 0) {
            throw new BusinessException("该角色已分配给用户，无法删除");
        }
        roleMapper.deleteById(id);
        rolePermissionMapper.deleteByRoleId(id);
        return Result.ok();
    }

    /**
     * 返回权限树，供前端在角色配置页按层级勾选权限。
     * 需要角色管理或用户管理权限。
     *
     * @return 树形权限节点列表，children 中嵌套子权限
     */
    @GetMapping("/permission/tree")
    @PreAuthorize("hasAnyAuthority('system:role','system:user')")
    public Result<List<PermissionNode>> permissionTree() {
        List<SysPermission> all = permissionMapper.selectList(
                Wrappers.<SysPermission>lambdaQuery().orderByAsc(SysPermission::getSortNo));
        return Result.ok(buildTree(all));
    }

    private void savePermissions(Long roleId, List<Long> permissionIds) {
        rolePermissionMapper.deleteByRoleId(roleId);
        if (permissionIds != null) {
            for (Long permissionId : permissionIds) {
                rolePermissionMapper.insert(roleId, permissionId);
            }
        }
    }

    private List<PermissionNode> buildTree(List<SysPermission> list) {
        Map<Long, PermissionNode> map = new HashMap<>();
        for (SysPermission p : list) {
            PermissionNode node = new PermissionNode();
            node.setId(p.getId());
            node.setParentId(p.getParentId());
            node.setPermissionCode(p.getPermissionCode());
            node.setPermissionName(p.getPermissionName());
            node.setPermissionType(p.getPermissionType());
            map.put(p.getId(), node);
        }
        List<PermissionNode> roots = new ArrayList<>();
        for (SysPermission p : list) {
            PermissionNode node = map.get(p.getId());
            if (p.getParentId() == null || !map.containsKey(p.getParentId())) {
                roots.add(node);
            } else {
                map.get(p.getParentId()).getChildren().add(node);
            }
        }
        return roots;
    }
}
