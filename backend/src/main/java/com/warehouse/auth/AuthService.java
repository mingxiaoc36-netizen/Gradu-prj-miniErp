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
 * 认证服务
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;

    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        String token = jwtUtil.generateToken(loginUser.getUserId(), loginUser.getUsername());
        return buildResponse(token, loginUser);
    }

    public LoginResponse info(LoginUser loginUser) {
        return buildResponse(null, loginUser);
    }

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
