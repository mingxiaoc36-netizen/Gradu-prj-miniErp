package com.warehouse.auth;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器：每次请求先解析 Authorization 请求头中的 Bearer Token，
 * 验证通过后把用户信息与权限注入 SecurityContext，供后续授权判断与 Controller 使用。
 *
 * <p>继承 OncePerRequestFilter 保证一次请求只执行一次；
 * 令牌无效时不直接拒绝，而是保持匿名状态继续放行，由 SecurityConfig 的授权规则统一决定是否返回 401，
 * 这样登录接口等放行路径不会被令牌解析干扰。</p>
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsServiceImpl userDetailsService;

    /**
     * 解析 Bearer Token → 取用户名 → 加载用户与权限 → 构造认证对象写入 SecurityContext。
     * 仅在上下文尚未认证且账号启用时注入，避免覆盖已有认证。
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                Claims claims = jwtUtil.parseToken(token);
                String username = jwtUtil.getUsername(claims);
                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                    if (userDetails.isEnabled()) {
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        userDetails, null, userDetails.getAuthorities());
                        authentication.setDetails(
                                new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (Exception ignored) {
                // 令牌无效则继续匿名访问，由安全配置决定是否拒绝
            }
        }
        filterChain.doFilter(request, response);
    }
}
