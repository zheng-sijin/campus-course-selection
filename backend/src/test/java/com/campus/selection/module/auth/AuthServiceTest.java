package com.campus.selection.module.auth;

import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.common.web.ClientInfo;
import com.campus.selection.module.user.entity.SysUser;
import com.campus.selection.module.user.mapper.SysUserMapper;
import com.campus.selection.module.user.service.LoginLogService;
import com.campus.selection.security.AuthRedisKeys;
import com.campus.selection.security.JwtPayload;
import com.campus.selection.security.JwtProperties;
import com.campus.selection.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AuthService 单元测试（JUnit5 + Mockito，不启动 Spring、不连真实 DB/Redis）。
 *
 * <p>使用内存版 Redis 桩驱动真实的 LoginAttemptService / RefreshTokenService / JwtTokenProvider，
 * 覆盖 Issue #3 的关键契约：登录返回 refresh 字段、5 次失败锁定与第 6 次 40102、
 * 成功重置计数、禁用账号、refresh 轮换与重放、登出黑名单与 refresh 吊销、登录日志 best-effort。</p>
 */
class AuthServiceTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String HASH = "$2a$10$test-hash-not-real";
    private static final String RAW_PASSWORD = "123456";
    private static final ClientInfo CLIENT = new ClientInfo("203.0.113.7", "JUnit-Agent");
    private static final String STUDENT_FAIL_KEY = "auth:fail:student01";
    private static final String STUDENT_LOCK_KEY = "auth:lock:student01";

    private SysUserMapper userMapper;
    private PasswordEncoder passwordEncoder;
    private LoginLogService loginLogService;
    private JwtProperties jwtProperties;
    private JwtTokenProvider tokenProvider;
    private ObjectMapper objectMapper;
    private FakeRedis redis;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(SysUserMapper.class);
        passwordEncoder = mock(PasswordEncoder.class);
        loginLogService = mock(LoginLogService.class);
        redis = new FakeRedis();

        jwtProperties = new JwtProperties();
        jwtProperties.setSecret(SECRET);
        jwtProperties.setAccessTokenTtl(Duration.ofHours(2));
        jwtProperties.setRefreshTokenTtl(Duration.ofDays(7));
        jwtProperties.setIssuer("course-selection-test");
        tokenProvider = new JwtTokenProvider(jwtProperties);
        objectMapper = new ObjectMapper();

        RefreshTokenService refreshTokenService =
                new RefreshTokenService(redis.template, objectMapper, jwtProperties);
        LoginAttemptService loginAttemptService = new LoginAttemptService(redis.template);
        authService = new AuthService(
                userMapper,
                passwordEncoder,
                tokenProvider,
                jwtProperties,
                redis.template,
                refreshTokenService,
                loginAttemptService,
                loginLogService);

        // 仅 RAW_PASSWORD 能通过 BCrypt 校验；其余密码一律不匹配
        when(passwordEncoder.matches(anyString(), anyString()))
                .thenAnswer(invocation -> RAW_PASSWORD.equals(invocation.getArgument(0)));
    }

    // ------------------------------------------------------------------ 登录

    @Test
    void loginShouldReturnAccessAndRefreshTokensAndPersistRefreshPayload() throws Exception {
        stubStudent(user(2L, "student01", 1));

        LoginResponse response = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);

        assertNotNull(response.accessToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals(7200L, response.expiresIn());
        assertNotNull(response.refreshToken());
        assertEquals(604800L, response.refreshExpiresIn());
        assertEquals(2L, response.user().id());
        assertEquals("student01", response.user().username());
        assertEquals("李同学", response.user().realName());
        assertEquals("STUDENT", response.user().userType());
        assertEquals(List.of("STUDENT"), response.roles());

        JwtPayload payload = tokenProvider.parse(response.accessToken());
        assertEquals(2L, payload.userId());
        assertEquals("student01", payload.username());
        assertEquals(List.of("STUDENT"), payload.roles());
        assertNotNull(payload.jti());

        // auth:refresh:{token} -> JSON {userId, username, roles}，TTL 7 天
        String refreshKey = AuthRedisKeys.refresh(response.refreshToken());
        assertTrue(redis.strings.containsKey(refreshKey));
        assertEquals(Duration.ofDays(7), redis.ttls.get(refreshKey));
        JsonNode json = objectMapper.readTree(redis.strings.get(refreshKey));
        assertEquals(2L, json.get("userId").asLong());
        assertEquals("student01", json.get("username").asText());
        assertEquals("STUDENT", json.get("roles").get(0).asText());

        // 更新最近登录时间 + 写成功登录日志
        ArgumentCaptor<SysUser> updateCaptor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(updateCaptor.capture());
        assertEquals(2L, updateCaptor.getValue().getId());
        assertNotNull(updateCaptor.getValue().getLastLoginAt());
        verify(loginLogService).record(2L, "student01", true, CLIENT, "登录成功");
    }

    @Test
    void loginWithWrongPasswordShouldReturn40101AndCountFailure() {
        stubStudent(user(2L, "student01", 1));

        ErrorCode code = errorCodeOf(() -> authService.login(loginRequest("student01", "wrong-password"), CLIENT));

        assertEquals(ErrorCode.INVALID_CREDENTIALS, code);
        assertEquals(1L, redis.counters.get(STUDENT_FAIL_KEY).longValue());
        assertEquals(Duration.ofSeconds(300), redis.ttls.get(STUDENT_FAIL_KEY));
        assertFalse(redis.strings.containsKey(STUDENT_LOCK_KEY));
        assertEquals(0, countRefreshKeys());

        verify(loginLogService).record(2L, "student01", false, CLIENT, "用户名或密码错误");
        verify(passwordEncoder).matches("wrong-password", HASH);
        verify(userMapper, never()).updateById(any(SysUser.class));
        verify(userMapper, never()).selectRoleCodes(any());
    }

    @Test
    void loginWithUnknownUsernameShouldReturn40101AndStillCountFailure() {
        when(userMapper.selectOne(any())).thenReturn(null);

        ErrorCode code = errorCodeOf(() -> authService.login(loginRequest("ghost", RAW_PASSWORD), CLIENT));

        // 不区分「账号不存在」与「密码错误」，且同样计数以防枚举
        assertEquals(ErrorCode.INVALID_CREDENTIALS, code);
        assertEquals(1L, redis.counters.get("auth:fail:ghost").longValue());
        assertEquals(Duration.ofSeconds(300), redis.ttls.get("auth:fail:ghost"));
        verify(loginLogService).record(null, "ghost", false, CLIENT, "用户名或密码错误");
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(userMapper, never()).selectRoleCodes(any());
    }

    @Test
    void fifthWrongPasswordShouldLockAndSixthAttemptShouldReturn40102() {
        stubStudent(user(2L, "student01", 1));

        for (int attempt = 1; attempt <= 5; attempt++) {
            ErrorCode code = errorCodeOf(() -> authService.login(loginRequest("student01", "wrong-password"), CLIENT));
            assertEquals(ErrorCode.INVALID_CREDENTIALS, code, "第 " + attempt + " 次错误密码应返回 40101");
            if (attempt == 1) {
                assertEquals(Duration.ofSeconds(300), redis.ttls.get(STUDENT_FAIL_KEY));
            }
        }

        // 第 5 次后：写入 900s 锁定并删除失败计数
        assertEquals("1", redis.strings.get(STUDENT_LOCK_KEY));
        assertEquals(Duration.ofSeconds(900), redis.ttls.get(STUDENT_LOCK_KEY));
        assertFalse(redis.counters.containsKey(STUDENT_FAIL_KEY));
        assertFalse(redis.strings.containsKey(STUDENT_FAIL_KEY));

        // 第 6 次：即使密码正确也直接 40102，不再校验密码、不查库、不累计失败
        ErrorCode sixth = errorCodeOf(() -> authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT));
        assertEquals(ErrorCode.LOGIN_LOCKED, sixth);
        verify(passwordEncoder, times(5)).matches(anyString(), anyString());
        verify(userMapper, times(5)).selectOne(any());
        verify(userMapper, never()).updateById(any(SysUser.class));
        verify(loginLogService).record(null, "student01", false, CLIENT, "登录失败次数过多，请 15 分钟后再试");
        assertEquals(0, countRefreshKeys());
    }

    @Test
    void successfulLoginShouldClearFailureCounter() {
        stubStudent(user(2L, "student01", 1));
        // 预置 2 次失败（未达锁定阈值）
        redis.counters.put(STUDENT_FAIL_KEY, 2L);
        redis.ttls.put(STUDENT_FAIL_KEY, Duration.ofSeconds(300));

        LoginResponse response = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);

        assertNotNull(response.refreshToken());
        assertFalse(redis.counters.containsKey(STUDENT_FAIL_KEY));
        assertFalse(redis.ttls.containsKey(STUDENT_FAIL_KEY));
        assertFalse(redis.strings.containsKey(STUDENT_LOCK_KEY));
        assertEquals(List.of("STUDENT"), response.roles());
    }

    @Test
    void disabledAccountWithCorrectPasswordShouldReturn40301WithoutCountingFailure() {
        stubStudent(user(2L, "student01", 0));

        ErrorCode code = errorCodeOf(() -> authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT));

        assertEquals(ErrorCode.ACCOUNT_DISABLED, code);
        assertFalse(redis.counters.containsKey(STUDENT_FAIL_KEY));
        assertFalse(redis.strings.containsKey(STUDENT_LOCK_KEY));
        assertEquals(0, countRefreshKeys());
        verify(loginLogService).record(2L, "student01", false, CLIENT, "账号已被禁用");
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void disabledAccountWithWrongPasswordShouldStillReturn40101AndCountFailure() {
        // 密码错误时不暴露账号已被禁用（避免枚举）
        stubStudent(user(2L, "student01", 0));

        ErrorCode code = errorCodeOf(() -> authService.login(loginRequest("student01", "wrong-password"), CLIENT));

        assertEquals(ErrorCode.INVALID_CREDENTIALS, code);
        assertEquals(1L, redis.counters.get(STUDENT_FAIL_KEY).longValue());
    }

    @Test
    void loginShouldSucceedEvenWhenLoginLogWriteFails() {
        stubStudent(user(2L, "student01", 1));
        doThrow(new IllegalStateException("db down")).when(loginLogService)
                .record(any(), any(), anyBoolean(), any(), any());

        LoginResponse response = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);

        assertNotNull(response.accessToken());
        assertNotNull(response.refreshToken());
        verify(loginLogService).record(2L, "student01", true, CLIENT, "登录成功");
    }

    @Test
    void loginFailureShouldStillReturn40101WhenLoginLogWriteFails() {
        stubStudent(user(2L, "student01", 1));
        doThrow(new IllegalStateException("db down")).when(loginLogService)
                .record(any(), any(), anyBoolean(), any(), any());

        ErrorCode code = errorCodeOf(() -> authService.login(loginRequest("student01", "wrong-password"), CLIENT));

        assertEquals(ErrorCode.INVALID_CREDENTIALS, code);
        assertEquals(1L, redis.counters.get(STUDENT_FAIL_KEY).longValue());
    }

    // ------------------------------------------------------------------ 刷新 / 轮换

    @Test
    void refreshShouldRotateTokensConsumeOldRefreshAndKeepOldAccessValid() {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        String oldAccess = login.accessToken();
        String oldRefresh = login.refreshToken();

        LoginResponse refreshed = authService.refresh(refreshRequest(oldRefresh));

        assertNotNull(refreshed.accessToken());
        assertNotEquals(oldAccess, refreshed.accessToken());
        assertNotNull(refreshed.refreshToken());
        assertNotEquals(oldRefresh, refreshed.refreshToken());
        assertEquals("Bearer", refreshed.tokenType());
        assertEquals(7200L, refreshed.expiresIn());
        assertEquals(604800L, refreshed.refreshExpiresIn());
        assertEquals(2L, refreshed.user().id());
        assertEquals("student01", refreshed.user().username());
        assertEquals(List.of("STUDENT"), refreshed.roles());

        // 旧 refresh 已被 GETDEL 消费；新 refresh 写入并带 7 天 TTL
        assertFalse(redis.strings.containsKey(AuthRedisKeys.refresh(oldRefresh)));
        String newRefreshKey = AuthRedisKeys.refresh(refreshed.refreshToken());
        assertTrue(redis.strings.containsKey(newRefreshKey));
        assertEquals(Duration.ofDays(7), redis.ttls.get(newRefreshKey));
        assertEquals(1, countRefreshKeys());

        // 旧 access 不吊销：没有黑名单 key，且仍可正常解析
        assertTrue(redis.strings.keySet().stream()
                .noneMatch(key -> key.startsWith(AuthRedisKeys.BLACKLIST_PREFIX)));
        assertEquals(2L, tokenProvider.parse(oldAccess).userId());

        // 刷新不写登录日志、不更新 last_login_at；重新查库读取当前角色
        verify(loginLogService, times(1)).record(any(), anyString(), anyBoolean(), any(), anyString());
        verify(userMapper, times(1)).updateById(any(SysUser.class));
        verify(userMapper, times(2)).selectRoleCodes(2L);
        verify(userMapper, times(1)).selectById(2L);
    }

    @Test
    void replayedOldRefreshTokenShouldReturn40100() {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        String oldRefresh = login.refreshToken();

        LoginResponse rotated = authService.refresh(refreshRequest(oldRefresh));
        assertNotNull(rotated.refreshToken());

        ErrorCode replayCode = errorCodeOf(() -> authService.refresh(refreshRequest(oldRefresh)));

        assertEquals(ErrorCode.UNAUTHORIZED, replayCode);
        // 只有第一次刷新成功：查库/读取角色只发生一次
        verify(userMapper, times(1)).selectById(2L);
        verify(userMapper, times(2)).selectRoleCodes(2L); // 登录 + 一次刷新
        assertEquals(1, countRefreshKeys());
        verify(loginLogService, times(1)).record(any(), anyString(), anyBoolean(), any(), anyString());
    }

    @Test
    void unknownRefreshTokenShouldReturn40100WithoutQueryingUser() {
        ErrorCode code = errorCodeOf(() -> authService.refresh(
                refreshRequest("00000000-0000-0000-0000-000000000000")));

        assertEquals(ErrorCode.UNAUTHORIZED, code);
        verify(userMapper, never()).selectById(any());
        verify(loginLogService, never()).record(any(), any(), anyBoolean(), any(), any());
        assertEquals(0, countRefreshKeys());
    }

    @Test
    void refreshForMissingUserShouldReturn40100AndConsumeOldToken() {
        SysUser student = user(2L, "student01", 1);
        when(userMapper.selectOne(any())).thenReturn(student);
        when(userMapper.selectRoleCodes(2L)).thenReturn(List.of("STUDENT"));
        // 用户随后被逻辑删除：selectById 返回 null
        when(userMapper.selectById(2L)).thenReturn(null);
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        String oldRefresh = login.refreshToken();

        ErrorCode code = errorCodeOf(() -> authService.refresh(refreshRequest(oldRefresh)));

        assertEquals(ErrorCode.UNAUTHORIZED, code);
        assertFalse(redis.strings.containsKey(AuthRedisKeys.refresh(oldRefresh)));
        assertEquals(0, countRefreshKeys());
        verify(userMapper).selectById(2L);
        verify(userMapper, times(1)).selectRoleCodes(2L);
    }

    @Test
    void refreshForDisabledUserShouldReturn40301AndConsumeOldToken() {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        String oldRefresh = login.refreshToken();

        // 管理员禁用账号后，refresh 重新查库发现 status=0
        stubStudent(user(2L, "student01", 0));

        ErrorCode code = errorCodeOf(() -> authService.refresh(refreshRequest(oldRefresh)));

        assertEquals(ErrorCode.ACCOUNT_DISABLED, code);
        assertFalse(redis.strings.containsKey(AuthRedisKeys.refresh(oldRefresh)));
        assertEquals(0, countRefreshKeys());
        verify(userMapper, times(1)).selectById(2L);
        // 刷新失败不写登录日志；仅登录时写过一次
        verify(loginLogService, times(1)).record(any(), anyString(), anyBoolean(), any(), anyString());
    }

    @Test
    void refreshShouldReloadCurrentRolesFromDatabase() throws Exception {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);

        // 角色变更后刷新：新 access 与新 refresh 中的角色都应即时生效
        when(userMapper.selectRoleCodes(2L)).thenReturn(List.of("TEACHER", "STUDENT"));

        LoginResponse refreshed = authService.refresh(refreshRequest(login.refreshToken()));

        assertEquals(List.of("TEACHER", "STUDENT"), refreshed.roles());
        assertEquals(List.of("TEACHER", "STUDENT"), tokenProvider.parse(refreshed.accessToken()).roles());
        JsonNode refreshJson = objectMapper.readTree(
                redis.strings.get(AuthRedisKeys.refresh(refreshed.refreshToken())));
        assertEquals("TEACHER", refreshJson.get("roles").get(0).asText());
        assertEquals("STUDENT", refreshJson.get("roles").get(1).asText());
    }

    // ------------------------------------------------------------------ 登出 / 黑名单

    @Test
    void logoutShouldBlacklistAccessTokenWithRemainingTtlAndRevokeRefreshToken() {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        JwtPayload payload = tokenProvider.parse(login.accessToken());

        authService.logout("Bearer " + login.accessToken(), login.refreshToken());

        String blacklistKey = AuthRedisKeys.blacklist(payload.jti());
        assertEquals("1", redis.strings.get(blacklistKey));
        Duration ttl = redis.ttls.get(blacklistKey);
        assertNotNull(ttl);
        assertTrue(ttl.getSeconds() >= 7190 && ttl.getSeconds() <= 7200,
                "黑名单 TTL 应约为 access token 剩余秒数（7200），实际=" + ttl.getSeconds());
        assertFalse(redis.strings.containsKey(AuthRedisKeys.refresh(login.refreshToken())));
        assertEquals(0, countRefreshKeys());
    }

    @Test
    void logoutWithoutRefreshTokenShouldOnlyBlacklistAccessToken() {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        JwtPayload payload = tokenProvider.parse(login.accessToken());

        authService.logout("Bearer " + login.accessToken(), null);

        assertTrue(redis.strings.containsKey(AuthRedisKeys.blacklist(payload.jti())));
        // 未提供 refreshToken：refresh 仍有效至 7 天（已知限制）
        assertTrue(redis.strings.containsKey(AuthRedisKeys.refresh(login.refreshToken())));
        assertEquals(1, countRefreshKeys());
    }

    @Test
    void logoutWithMissingOrMalformedAccessTokenShouldReturn40100() {
        assertEquals(ErrorCode.UNAUTHORIZED, errorCodeOf(() -> authService.logout(null, null)));
        assertEquals(ErrorCode.UNAUTHORIZED, errorCodeOf(() -> authService.logout("Basic abc", null)));
        assertEquals(ErrorCode.UNAUTHORIZED, errorCodeOf(() -> authService.logout("Bearer ", null)));
        assertEquals(ErrorCode.UNAUTHORIZED, errorCodeOf(() -> authService.logout("Bearer not-a-jwt", null)));
        assertTrue(redis.strings.isEmpty(), "非法 access token 不应写入任何 Redis 状态");
    }

    @Test
    void logoutShouldPropagateRedisFailureSoGlobalHandlerReturns50000() {
        stubStudent(user(2L, "student01", 1));
        LoginResponse login = authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT);
        doThrow(new RedisConnectionFailureException("redis down"))
                .when(redis.valueOps).set(anyString(), anyString(), any(Duration.class));

        assertThrows(RedisConnectionFailureException.class,
                () -> authService.logout("Bearer " + login.accessToken(), login.refreshToken()));

        // 黑名单写入先失败：refresh 尚未被吊销（由全局异常处理器返回 50000）
        assertTrue(redis.strings.containsKey(AuthRedisKeys.refresh(login.refreshToken())));
    }

    @Test
    void loginShouldPropagateRedisFailureWithoutUpdatingLoginState() {
        stubStudent(user(2L, "student01", 1));
        when(redis.template.hasKey(anyString())).thenThrow(new RedisConnectionFailureException("redis down"));

        assertThrows(RedisConnectionFailureException.class,
                () -> authService.login(loginRequest("student01", RAW_PASSWORD), CLIENT));

        verify(userMapper, never()).updateById(any(SysUser.class));
        verify(loginLogService, never()).record(any(), any(), anyBoolean(), any(), any());
    }

    // ------------------------------------------------------------------ 辅助方法

    private SysUser user(Long id, String username, int status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setPassword(HASH);
        user.setRealName("李同学");
        user.setUserType("STUDENT");
        user.setStatus(status);
        return user;
    }

    private void stubStudent(SysUser user) {
        when(userMapper.selectOne(any())).thenReturn(user);
        when(userMapper.selectById(user.getId())).thenReturn(user);
        when(userMapper.selectRoleCodes(user.getId())).thenReturn(List.of("STUDENT"));
    }

    private LoginRequest loginRequest(String username, String password) {
        LoginRequest request = new LoginRequest();
        request.setUsername(username);
        request.setPassword(password);
        return request;
    }

    private RefreshRequest refreshRequest(String refreshToken) {
        RefreshRequest request = new RefreshRequest();
        request.setRefreshToken(refreshToken);
        return request;
    }

    private ErrorCode errorCodeOf(Executable executable) {
        BizException exception = assertThrows(BizException.class, executable);
        return exception.getErrorCode();
    }

    private int countRefreshKeys() {
        return (int) redis.strings.keySet().stream()
                .filter(key -> key.startsWith(AuthRedisKeys.REFRESH_PREFIX))
                .count();
    }

    /**
     * 仅覆盖认证链路用到的 Redis 命令（hasKey / delete / expire / set / getAndDelete / increment）的内存桩。
     */
    private static final class FakeRedis {

        private final Map<String, String> strings = new HashMap<>();
        private final Map<String, Long> counters = new HashMap<>();
        private final Map<String, Duration> ttls = new HashMap<>();
        private final ValueOperations<String, String> valueOps;
        private final StringRedisTemplate template;

        @SuppressWarnings("unchecked")
        private FakeRedis() {
            template = mock(StringRedisTemplate.class);
            valueOps = mock(ValueOperations.class);
            when(template.opsForValue()).thenReturn(valueOps);

            when(template.hasKey(anyString())).thenAnswer(invocation -> {
                String key = invocation.getArgument(0);
                return strings.containsKey(key) || counters.containsKey(key);
            });
            when(template.delete(anyString())).thenAnswer(invocation -> {
                String key = invocation.getArgument(0);
                ttls.remove(key);
                boolean removedString = strings.remove(key) != null;
                boolean removedCounter = counters.remove(key) != null;
                return removedString || removedCounter;
            });
            when(template.expire(anyString(), any(Duration.class))).thenAnswer(invocation -> {
                String key = invocation.getArgument(0);
                if (!strings.containsKey(key) && !counters.containsKey(key)) {
                    return false;
                }
                ttls.put(key, invocation.getArgument(1));
                return true;
            });

            doAnswer(invocation -> {
                String key = invocation.getArgument(0);
                strings.put(key, invocation.getArgument(1));
                ttls.put(key, invocation.getArgument(2));
                return null;
            }).when(valueOps).set(anyString(), anyString(), any(Duration.class));

            when(valueOps.getAndDelete(anyString())).thenAnswer(invocation -> {
                String key = invocation.getArgument(0);
                ttls.remove(key);
                return strings.remove(key);
            });

            when(valueOps.increment(anyString())).thenAnswer(invocation -> {
                String key = invocation.getArgument(0);
                return counters.merge(key, 1L, Long::sum);
            });
        }
    }
}
