package com.warehouse.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.warehouse.system.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统用户表（sys_user，实体 SysUser）Mapper。
 *
 * <p>登录认证与 DataInitializer 密码初始化都依赖它按用户名查询与按 ID 更新；
 * 密码字段存放 BCrypt 哈希，仅提供 BaseMapper 通用 CRUD。</p>
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
