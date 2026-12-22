package com.campus.selection.module.auth;

import com.campus.selection.security.AuthRedisKeys;
import com.campus.selection.security.JwtProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

/**
 * refresh token 的存储与消费。
 *
 * <p>refresh token 是不透明 UUID，只存 Redis：{@code auth:refresh:{token}} -> JSON，TTL 7 天。
 * 刷新时用 GETDEL 原子消费旧令牌，保证并发刷新只有一个成功（防重放）。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final JwtProperties jwtProperties;

    /**
     * 生成并保存新的 refresh token，返回不透明 token 字符串。
     */
    public String issue(Long userId, String username, List<String> roles) {
        String refreshToken = UUID.randomUUID().toString();
        RefreshTokenPayload payload = new RefreshTokenPayload(userId, username, roles);
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("refresh token 序列化失败", e);
        }
        redisTemplate.opsForValue().set(
                AuthRedisKeys.refresh(refreshToken), json, jwtProperties.getRefreshTokenTtl());
        return refreshToken;
    }

    /**
     * 原子消费（GETDEL）refresh token。不存在/已使用/数据损坏均返回 null，由调用方返回 40100。
     */
    public RefreshTokenPayload consume(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return null;
        }
        String json = redisTemplate.opsForValue().getAndDelete(AuthRedisKeys.refresh(refreshToken));
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, RefreshTokenPayload.class);
        } catch (JsonProcessingException e) {
            // 不记录 token 本身，避免敏感信息进日志
            log.warn("refresh token 数据格式非法，按无效令牌处理");
            return null;
        }
    }

    /**
     * 主动吊销 refresh token（登出时可选）；key 不存在视为成功（幂等）。
     */
    public void revoke(String refreshToken) {
        if (StringUtils.hasText(refreshToken)) {
            redisTemplate.delete(AuthRedisKeys.refresh(refreshToken));
        }
    }
}
