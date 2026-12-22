package com.campus.selection.module.auth;

import com.campus.selection.security.AuthRedisKeys;
import com.campus.selection.security.JwtProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * RefreshTokenService 单元测试：UUID 生成、JSON 载荷、7 天 TTL、GETDEL 消费、吊销。
 */
class RefreshTokenServiceTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private ObjectMapper objectMapper;
    private RefreshTokenService refreshTokenService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        objectMapper = new ObjectMapper();

        JwtProperties properties = new JwtProperties();
        properties.setRefreshTokenTtl(Duration.ofDays(7));
        refreshTokenService = new RefreshTokenService(redisTemplate, objectMapper, properties);
    }

    @Test
    void issueShouldStoreJsonPayloadWithSevenDayTtl() throws Exception {
        String token = refreshTokenService.issue(2L, "student01", List.of("STUDENT"));

        assertNotNull(token);
        assertDoesNotThrow(() -> UUID.fromString(token), "refresh token 应为 UUID");

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations).set(
                eq(AuthRedisKeys.refresh(token)), jsonCaptor.capture(), eq(Duration.ofDays(7)));

        JsonNode json = objectMapper.readTree(jsonCaptor.getValue());
        assertEquals(2L, json.get("userId").asLong());
        assertEquals("student01", json.get("username").asText());
        assertEquals(1, json.get("roles").size());
        assertEquals("STUDENT", json.get("roles").get(0).asText());
    }

    @Test
    void consumeShouldAtomicallyGetAndDeleteAndReturnPayload() {
        String token = "8f1c2f7e-9e3a-4d7b-b1a2-6f0a9c3d5e21";
        String json = "{\"userId\":2,\"username\":\"student01\",\"roles\":[\"STUDENT\",\"TEACHER\"]}";
        when(valueOperations.getAndDelete(AuthRedisKeys.refresh(token))).thenReturn(json);

        RefreshTokenPayload payload = refreshTokenService.consume(token);

        assertNotNull(payload);
        assertEquals(2L, payload.userId());
        assertEquals("student01", payload.username());
        assertEquals(List.of("STUDENT", "TEACHER"), payload.roles());
        verify(valueOperations).getAndDelete(AuthRedisKeys.refresh(token));
    }

    @Test
    void consumeShouldReturnNullWhenMissingOrMalformedOrBlank() {
        when(valueOperations.getAndDelete(AuthRedisKeys.refresh("missing"))).thenReturn(null);
        when(valueOperations.getAndDelete(AuthRedisKeys.refresh("broken"))).thenReturn("not-json");

        assertNull(refreshTokenService.consume("missing"));
        assertNull(refreshTokenService.consume("broken"));
        assertNull(refreshTokenService.consume(null));
        assertNull(refreshTokenService.consume("   "));

        // 空值直接返回，不访问 Redis；只有 missing / broken 两次 GETDEL
        verify(valueOperations, times(2)).getAndDelete(anyString());
    }

    @Test
    void revokeShouldDeleteKeyAndIgnoreBlank() {
        refreshTokenService.revoke("token-1");

        verify(redisTemplate).delete(AuthRedisKeys.refresh("token-1"));

        refreshTokenService.revoke(null);
        refreshTokenService.revoke("   ");
        verify(redisTemplate, times(1)).delete(anyString());
    }
}
