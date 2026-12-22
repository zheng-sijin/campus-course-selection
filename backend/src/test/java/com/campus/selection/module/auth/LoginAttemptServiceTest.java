package com.campus.selection.module.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * LoginAttemptService 单元测试：首次失败 300s 窗口、5 次锁定 900s、清空计数、用户名归一化。
 */
class LoginAttemptServiceTest {

    private static final String FAIL_KEY = "auth:fail:student01";
    private static final String LOCK_KEY = "auth:lock:student01";

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOperations;
    private LoginAttemptService service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        service = new LoginAttemptService(redisTemplate);
    }

    @Test
    void firstFailureShouldSet300SecondWindow() {
        when(valueOperations.increment(FAIL_KEY)).thenReturn(1L);

        boolean locked = service.recordFailure("student01");

        assertFalse(locked);
        verify(redisTemplate).expire(FAIL_KEY, Duration.ofSeconds(300));
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void failuresBelowThresholdShouldNotRenewWindowOrLock() {
        when(valueOperations.increment(FAIL_KEY)).thenReturn(2L, 3L, 4L);

        assertFalse(service.recordFailure("student01"));
        assertFalse(service.recordFailure("student01"));
        assertFalse(service.recordFailure("student01"));

        verify(redisTemplate, never()).expire(anyString(), any(Duration.class));
        verify(valueOperations, never()).set(anyString(), anyString(), any(Duration.class));
        verify(redisTemplate, never()).delete(anyString());
    }

    @Test
    void fifthFailureShouldSetLockAndDeleteFailureCounter() {
        when(valueOperations.increment(FAIL_KEY)).thenReturn(5L);

        boolean locked = service.recordFailure("student01");

        assertTrue(locked);
        verify(valueOperations).set(LOCK_KEY, "1", Duration.ofSeconds(900));
        verify(redisTemplate).delete(FAIL_KEY);
        verify(redisTemplate, never()).expire(anyString(), any(Duration.class));
    }

    @Test
    void isLockedShouldCheckLockKey() {
        when(redisTemplate.hasKey(LOCK_KEY)).thenReturn(true);
        when(redisTemplate.hasKey("auth:lock:student02")).thenReturn(false);

        assertTrue(service.isLocked("student01"));
        assertFalse(service.isLocked("student02"));
    }

    @Test
    void resetShouldDeleteFailureCounter() {
        service.reset("student01");

        verify(redisTemplate).delete(FAIL_KEY);
    }

    @Test
    void usernameShouldBeNormalizedSoCaseAndSpaceVariantsShareTheSameLock() {
        when(valueOperations.increment(FAIL_KEY)).thenReturn(1L);
        when(redisTemplate.hasKey(LOCK_KEY)).thenReturn(true);

        service.recordFailure(" Student01 ");
        assertTrue(service.isLocked("STUDENT01"));

        verify(valueOperations).increment(FAIL_KEY);
        verify(redisTemplate).expire(eq(FAIL_KEY), eq(Duration.ofSeconds(300)));
    }
}
