package com.warehouse.system.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户-角色关联表（sys_user_role）Mapper。
 *
 * <p>该表是用户与角色的多对多中间表，只存 user_id 与 role_id，
 * 故不继承 BaseMapper，全部用注解 SQL 实现关联关系的增、删、查与计数。</p>
 */
@Mapper
public interface SysUserRoleMapper {

    /** 为用户分配一个角色（插入一条关联记录） */
    @Insert("INSERT INTO sys_user_role(user_id, role_id) VALUES(#{userId}, #{roleId})")
    int insert(@Param("userId") Long userId, @Param("roleId") Long roleId);

    /** 清空用户已有的全部角色，保存用户角色时先删后插实现"覆盖式"更新 */
    @Delete("DELETE FROM sys_user_role WHERE user_id = #{userId}")
    int deleteByUserId(@Param("userId") Long userId);

    /** 查询用户已分配的角色 ID 列表，用于回显编辑页面的角色勾选状态 */
    @Select("SELECT role_id FROM sys_user_role WHERE user_id = #{userId}")
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId);

    /** 统计仍引用某角色的用户数，删除角色前检查是否被使用 */
    @Select("SELECT COUNT(*) FROM sys_user_role WHERE role_id = #{roleId}")
    int countByRoleId(@Param("roleId") Long roleId);
}
