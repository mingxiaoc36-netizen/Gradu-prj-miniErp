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
 * 从数据库加载用户与权限
 */
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final SysUserMapper userMapper;
    private final SysPermissionMapper permissionMapper;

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
