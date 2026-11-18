package com.warehouse.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色表（sys_role，实体 SysRole）Mapper。
 *
 * <p>角色是用户与权限之间的中间层：一个用户可拥有多个角色，登录时一并返回角色编码供前端展示。</p>
 */
@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    /** 查询用户拥有的启用角色（status=1），通过 sys_user_role 关联表按用户 ID 过滤 */
    @Select("SELECT r.* FROM sys_role r " +
            "JOIN sys_user_role ur ON r.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    List<SysRole> selectByUserId(Long userId);
}
