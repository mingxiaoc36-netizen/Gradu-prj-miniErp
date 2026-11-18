package com.warehouse.auth;

import com.warehouse.system.entity.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * 自定义 UserDetails 实现，作为认证对象的 principal 贯穿登录与授权流程。
 *
 * <p>承载两部分信息：SysUser（用户基本信息与密码哈希）与 permissions（权限编码列表）。
 * Spring Security 通过 getPassword() 校验登录、通过 getAuthorities() 获取权限，
 * 业务代码又可通过 getUserId()/getUser() 拿到当前用户，故它连接了系统安全与业务两侧。</p>
 */
@Data
@AllArgsConstructor
public class LoginUser implements UserDetails {

    private SysUser user;

    private List<String> permissions;

    /** 把权限编码包装成 Spring Security 的 GrantedAuthority，供 @PreAuthorize 等注解判断 */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return permissions.stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
    }

    /** 返回数据库中保存的 BCrypt 密码哈希，供编码器校验 */
    @Override
    public String getPassword() {
        return user.getPasswordHash();
    }

    /** 登录账号名 */
    @Override
    public String getUsername() {
        return user.getUsername();
    }

    /** 仅 status=1（启用）的用户可登录，其余字段本项目暂不限制 */
    @Override
    public boolean isEnabled() {
        return user.getStatus() != null && user.getStatus() == 1;
    }

    /** 以下三个账户状态判断本项目暂不使用，固定返回 true */
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** 便捷方法：取出用户 ID */
    public Long getUserId() {
        return user.getId();
    }
}
