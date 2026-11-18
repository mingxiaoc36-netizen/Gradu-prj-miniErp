package com.warehouse.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.system.entity.SysPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限表（sys_permission，实体 SysPermission）Mapper。
 *
 * <p>权限编码（如 product:list）是 @PreAuthorize 注解与前端按钮鉴权的依据，
 * 通过用户-角色-权限三表关联查询某用户拥有的全部启用权限。</p>
 */
@Mapper
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    /**
     * 查询用户拥有的权限（DISTINCT 去重，只取 status=1 的启用权限）。
     * 通过 sys_user_role → sys_role_permission → sys_permission 三表 JOIN 实现，
     * 被 UserDetailsServiceImpl 与 AuthService 在登录/加载用户时复用。
     */
    @Select("SELECT DISTINCT p.* FROM sys_permission p " +
            "JOIN sys_role_permission rp ON p.id = rp.permission_id " +
            "JOIN sys_user_role ur ON rp.role_id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND p.status = 1")
    List<SysPermission> selectByUserId(Long userId);
}
