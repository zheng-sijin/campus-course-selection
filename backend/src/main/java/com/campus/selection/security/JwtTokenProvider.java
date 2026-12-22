package com.campus.selection.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * JWT 签发与解析（HS256）。
 *
 * <p>Token 中携带 userId(sub)、username、roles、jti、签发/过期时间。
 * jti 为后续「退出登录 / 强制下线」预留（登出时把 jti 写入 Redis 黑名单）。</p>
 */
@Component
public class JwtTokenProvider {

    private final JwtProperties properties;
    private final SecretKey secretKey;

    public JwtTokenProvider(JwtProperties properties) {
        this.properties = properties;
        this.secretKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    public String createToken(Long userId, String username, List<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.getIssuer())
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("roles", roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.getAccessTokenTtl())))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析并校验签名与有效期；失败时抛出 io.jsonwebtoken.JwtException 的子类。
     */
    @SuppressWarnings("unchecked")
    public JwtPayload parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        List<String> roles = claims.get("roles", List.class);
        return new JwtPayload(
                Long.valueOf(claims.getSubject()),
                claims.get("username", String.class),
                roles == null ? List.of() : roles,
                claims.getId(),
                claims.getExpiration());
    }
}
