package com.warehouse.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.system.entity.SysPermission;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysPermissionMapper;
import com.warehouse.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户详情加载服务，实现 Spring Security 的 {@link UserDetailsService}。
 *
 * <p>登录认证与 JWT 过滤两个阶段都会调用它：按用户名查 SysUser，
 * 再通过用户-角色-权限关联查询出权限编码，去重后封装成 {@link LoginUser} 返回，
 * 从而让 Security 既拿到密码哈希校验，又拿到权限列表做授权。</p>
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final SysUserMapper userMapper;
    private final SysPermissionMapper permissionMapper;

    /** 按用户名加载用户及其权限，找不到则抛 UsernameNotFoundException（Security 统一按 401 处理） */
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = userMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在");
        }
        List<SysPermission> permissions = permissionMapper.selectByUserId(user.getId());
        List<String> codes = permissions.stream()
                .map(SysPermission::getPermissionCode)
                .distinct()
                .toList();
        return new LoginUser(user, codes);
    }
}
