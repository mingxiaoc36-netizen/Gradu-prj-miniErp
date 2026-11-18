package com.warehouse.system.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色-权限关联表（sys_role_permission）Mapper。
 *
 * <p>该表是角色与权限的多对多中间表，只存 role_id 与 permission_id，
 * 故本接口不继承 BaseMapper，全部用注解 SQL 实现关联关系的增、删、查。</p>
 */
@Mapper
public interface SysRolePermissionMapper {

    /** 为角色分配一个权限（插入一条关联记录） */
    @Insert("INSERT INTO sys_role_permission(role_id, permission_id) VALUES(#{roleId}, #{permissionId})")
    int insert(@Param("roleId") Long roleId, @Param("permissionId") Long permissionId);

    /** 清空角色已有的全部权限，保存角色权限时先删后插实现"覆盖式"更新 */
    @Delete("DELETE FROM sys_role_permission WHERE role_id = #{roleId}")
    int deleteByRoleId(@Param("roleId") Long roleId);

    /** 查询角色已分配的权限 ID 列表，用于回显编辑页面的权限勾选状态 */
    @Select("SELECT permission_id FROM sys_role_permission WHERE role_id = #{roleId}")
    List<Long> selectPermissionIdsByRoleId(@Param("roleId") Long roleId);
}
