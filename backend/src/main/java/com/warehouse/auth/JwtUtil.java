package com.warehouse.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 令牌工具类，负责令牌的生成与解析，是系统无状态认证的基础。
 *
 * <p>令牌中携带用户名（subject）与 userId（自定义 claim），
 * 生成时用配置文件中的 jwt.secret 签名，解析时校验签名与过期时间，
 * 因此服务端无需保存会话即可识别用户身份。</p>
 */
@Component
public class JwtUtil {

    @Value("${jwt.secret}")
    private String secret;

    @Value("${jwt.expiration}")
    private long expiration;

    /** 由配置密钥生成 HMAC-SHA 签名用的 SecretKey（密钥过短会抛异常，保证强度） */
    private SecretKey getKey() {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 生成令牌：subject 为用户名，附加 userId claim，
     * 过期时间 = 当前时间 + jwt.expiration（配置值，单位毫秒）。
     */
    public String generateToken(Long userId, String username) {
        Date now = new Date();
        return Jwts.builder()
                .subject(username)
                .claim("userId", userId)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiration))
                .signWith(getKey())
                .compact();
    }

    /**
     * 解析令牌：用同一密钥验签并校验有效期，
     * 令牌被篡改或已过期时抛出异常，由调用方（过滤器）吞掉并视为未登录。
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /** 从解析后的 Claims 中取出 userId */
    public Long getUserId(Claims claims) {
        return claims.get("userId", Long.class);
    }

    /** 从 subject 中取出用户名 */
    public String getUsername(Claims claims) {
        return claims.getSubject();
    }
}
