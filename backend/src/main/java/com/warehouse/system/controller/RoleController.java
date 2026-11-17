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
 * 角色与权限管理
 */
@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class RoleController {

    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;

    @GetMapping("/role/list")
    @PreAuthorize("hasAnyAuthority('system:role','system:user')")
    public Result<List<SysRole>> list() {
        return Result.ok(roleMapper.selectList(
                Wrappers.<SysRole>lambdaQuery().orderByAsc(SysRole::getId)));
    }

    @GetMapping("/role/{id}/permissions")
    @PreAuthorize("hasAuthority('system:role')")
    public Result<List<Long>> permissions(@PathVariable Long id) {
        return Result.ok(rolePermissionMapper.selectPermissionIdsByRoleId(id));
    }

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
