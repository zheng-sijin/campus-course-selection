package com.campus.selection.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 从 Authorization: Bearer xxx 解析 JWT，校验登录黑名单后写入 SecurityContext。
 *
 * <p>该 Filter 在 SecurityConfig 中手动 new 出来加入过滤器链，不声明为 Spring Bean，
 * 避免被 Servlet 容器重复注册导致每个请求解析两次。</p>
 *
 * <p>黑名单校验在 Redis 异常时 fail-open（只打 WARN 并放行），保证 Redis 不可用时
 * 读接口仍可访问；登出/刷新等写操作本身仍依赖 Redis，异常时返回 50000。</p>
 */
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;
    private final StringRedisTemplate redisTemplate;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider, StringRedisTemplate redisTemplate) {
        this.tokenProvider = tokenProvider;
        this.redisTemplate = redisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            try {
                JwtPayload payload = tokenProvider.parse(token);
                if (isBlacklisted(payload.jti())) {
                    // 已登出：清空 SecurityContext，后续由 Security 的 EntryPoint 返回 HTTP 401 + 40100
                    SecurityContextHolder.clearContext();
                    log.debug("JWT 已在黑名单中，拒绝认证: jti={}", payload.jti());
                } else {
                    List<SimpleGrantedAuthority> authorities = payload.roles().stream()
                            .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                            .toList();
                    LoginUser principal = new LoginUser(payload.userId(), payload.username(), payload.roles());
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException e) {
                log.debug("JWT 校验失败: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 检查 jti 是否在黑名单中。Redis 异常时 fail-open（返回 false），只影响登出即时失效，
     * 不阻塞正常读接口。
     */
    private boolean isBlacklisted(String jti) {
        if (!StringUtils.hasText(jti)) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(AuthRedisKeys.blacklist(jti)));
        } catch (DataAccessException e) {
            log.warn("Redis 黑名单校验失败，降级放行: {}", e.getMessage());
            return false;
        }
    }
}
