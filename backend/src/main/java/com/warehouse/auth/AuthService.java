package com.warehouse.auth;

import com.warehouse.auth.dto.LoginRequest;
import com.warehouse.auth.dto.LoginResponse;
import com.warehouse.system.entity.SysPermission;
import com.warehouse.system.entity.SysRole;
import com.warehouse.system.mapper.SysPermissionMapper;
import com.warehouse.system.mapper.SysRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 认证服务：实现登录校验与登录信息组装。
 *
 * <p>登录时委托 AuthenticationManager（内部由 UserDetailsServiceImpl 加载用户并校验 BCrypt 密码），
 * 认证成功后签发 JWT；随后把用户、角色、权限编码一起封装成 LoginResponse 返回前端，
 * 前端据此保存令牌并控制菜单与按钮级权限。</p>
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;

    /** 登录：校验账号密码 → 生成 JWT → 组装含角色权限的响应 */
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        String token = jwtUtil.generateToken(loginUser.getUserId(), loginUser.getUsername());
        return buildResponse(token, loginUser);
    }

    /** 获取当前登录用户信息：复用响应组装，但不重新签发令牌 */
    public LoginResponse info(LoginUser loginUser) {
        return buildResponse(null, loginUser);
    }

    /** 组装登录响应：查询用户角色与权限编码，token 为 null 时表示仅刷新信息 */
    private LoginResponse buildResponse(String token, LoginUser loginUser) {
        List<SysRole> roles = roleMapper.selectByUserId(loginUser.getUserId());
        List<SysPermission> permissions = permissionMapper.selectByUserId(loginUser.getUserId());

        LoginResponse resp = new LoginResponse();
        resp.setToken(token);
        resp.setUserId(loginUser.getUserId());
        resp.setUsername(loginUser.getUsername());
        resp.setRealName(loginUser.getUser().getRealName());
        resp.setRoles(roles.stream().map(SysRole::getRoleCode).toList());
        resp.setPermissions(permissions.stream().map(SysPermission::getPermissionCode).distinct().toList());
        return resp;
    }
}
