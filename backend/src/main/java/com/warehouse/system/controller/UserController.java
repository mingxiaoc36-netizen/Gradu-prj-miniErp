package com.warehouse.system.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.common.Result;
import com.warehouse.system.dto.UserSaveRequest;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import com.warehouse.system.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户管理：系统账号的新建、修改、查询、角色分配与密码重置。
 * URL 前缀 /api/system/user；所有接口均需 system:user（用户管理）权限。
 */
@RestController
@RequestMapping("/api/system/user")
@RequiredArgsConstructor
public class UserController {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 分页查询用户，支持按用户名/姓名模糊搜索；返回时清空密码哈希并附带角色ID列表。
     * 需要 system:user（用户管理）权限。
     *
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @param keyword  可选，匹配用户名或姓名
     * @return 用户分页结果（已脱敏，不含密码哈希）
     */
    @GetMapping("/page")
    @PreAuthorize("hasAuthority('system:user')")
    public Result<PageResult<SysUser>> page(@RequestParam(defaultValue = "1") long pageNum,
                                            @RequestParam(defaultValue = "10") long pageSize,
                                            @RequestParam(required = false) String keyword) {
        Page<SysUser> page = userMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<SysUser>lambdaQuery()
                        .and(StringUtils.hasText(keyword), w -> w
                                .like(SysUser::getUsername, keyword)
                                .or().like(SysUser::getRealName, keyword))
                        .orderByAsc(SysUser::getId));
        for (SysUser user : page.getRecords()) {
            user.setPasswordHash(null);
            user.setRoleIds(userRoleMapper.selectRoleIdsByUserId(user.getId()));
        }
        return Result.ok(PageResult.of(page));
    }

    /**
     * 新建用户：用户名唯一，密码加密存储，并保存所选角色。
     * 需要 system:user（用户管理）权限。
     *
     * @param request 用户保存请求，含用户名、密码、姓名、电话、状态与角色ID列表
     */
    @PostMapping
    @PreAuthorize("hasAuthority('system:user')")
    public Result<Void> add(@RequestBody UserSaveRequest request) {
        if (!StringUtils.hasText(request.getUsername()) || !StringUtils.hasText(request.getPassword())) {
            throw new BusinessException("用户名和密码不能为空");
        }
        if (userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, request.getUsername())) > 0) {
            throw new BusinessException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName());
        user.setPhone(request.getPhone());
        user.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        userMapper.insert(user);
        saveRoles(user.getId(), request.getRoleIds());
        return Result.ok();
    }

    /**
     * 修改用户基本信息；密码留空则不改，传角色ID列表时先删后增、重新分配角色。
     * 需要 system:user（用户管理）权限。
     *
     * @param request 用户保存请求，id 必填，其余为待更新字段
     */
    @PutMapping
    @PreAuthorize("hasAuthority('system:user')")
    public Result<Void> update(@RequestBody UserSaveRequest request) {
        if (request.getId() == null) {
            throw new BusinessException("缺少用户 ID");
        }
        SysUser user = userMapper.selectById(request.getId());
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setRealName(request.getRealName());
        user.setPhone(request.getPhone());
        if (request.getStatus() != null) {
            user.setStatus(request.getStatus());
        }
        if (StringUtils.hasText(request.getPassword())) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }
        userMapper.updateById(user);
        if (request.getRoleIds() != null) {
            saveRoles(user.getId(), request.getRoleIds());
        }
        return Result.ok();
    }

    /**
     * 管理员重置指定用户的登录密码（加密存储）。
     * 需要 system:user（用户管理）权限。
     *
     * @param id   待重置密码的用户ID
     * @param body 请求体，键 password 为新密码
     */
    @PutMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('system:user')")
    public Result<Void> resetPassword(@PathVariable Long id, @RequestBody java.util.Map<String, String> body) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        String password = body.get("password");
        if (!StringUtils.hasText(password)) {
            throw new BusinessException("密码不能为空");
        }
        user.setPasswordHash(passwordEncoder.encode(password));
        userMapper.updateById(user);
        return Result.ok();
    }

    /**
     * 返回全部启用用户（脱敏），供仓库负责人等下拉选择。
     * 需要 system:user（用户管理）或 masterdata:warehouse（仓库管理）权限。
     *
     * @return 启用用户列表（含 id/username/realName，已清空密码哈希）
     */
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('system:user','masterdata:warehouse')")
    public Result<List<SysUser>> list() {
        List<SysUser> users = userMapper.selectList(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getStatus, 1)
                        .orderByAsc(SysUser::getId));
        for (SysUser user : users) {
            user.setPasswordHash(null);
        }
        return Result.ok(users);
    }

    private void saveRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.deleteByUserId(userId);
        if (roleIds != null) {
            for (Long roleId : roleIds) {
                userRoleMapper.insert(userId, roleId);
            }
        }
    }
}
