package com.warehouse.auth;

import com.warehouse.auth.dto.LoginRequest;
import com.warehouse.auth.dto.LoginResponse;
import com.warehouse.common.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：负责用户登录与当前登录用户信息查询。
 * URL 前缀 /api/auth；不挂权限码 —— login 必须匿名可访问，info 仅需有效登录态。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 校验用户名密码并签发 JWT 令牌。
     *
     * @param request 登录请求体，含用户名与密码
     * @return 登录响应，含令牌、用户概览、角色编码与权限标识
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    /**
     * 查询当前登录用户信息，供前端刷新页面后恢复登录态、重算菜单权限。
     *
     * @return 当前用户的概览信息及角色、权限列表
     */
    @GetMapping("/info")
    public Result<LoginResponse> info() {
        return Result.ok(authService.info(SecurityUtils.getLoginUser()));
    }
}
