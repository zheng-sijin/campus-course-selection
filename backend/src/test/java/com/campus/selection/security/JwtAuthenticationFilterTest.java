package com.campus.selection.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * JwtAuthenticationFilter 单元测试：黑名单命中 / 未命中、Redis 异常 fail-open、非法 token。
 * 不启动 Spring 上下文，不连真实 Redis。
 */
class JwtAuthenticationFilterTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    private JwtTokenProvider tokenProvider;
    private StringRedisTemplate redisTemplate;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(SECRET);
        properties.setAccessTokenTtl(Duration.ofHours(2));
        properties.setRefreshTokenTtl(Duration.ofDays(7));
        properties.setIssuer("course-selection-test");
        tokenProvider = new JwtTokenProvider(properties);
        redisTemplate = mock(StringRedisTemplate.class);
        filter = new JwtAuthenticationFilter(tokenProvider, redisTemplate);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAuthenticateWhenTokenNotBlacklisted() throws Exception {
        String token = tokenProvider.createToken(2L, "student01", List.of("STUDENT"));
        String jti = tokenProvider.parse(token).jti();
        when(redisTemplate.hasKey(AuthRedisKeys.blacklist(jti))).thenReturn(false);
        MockHttpServletRequest request = requestWithToken(token);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertTrue(authentication.isAuthenticated());
        LoginUser principal = (LoginUser) authentication.getPrincipal();
        assertEquals(2L, principal.userId());
        assertEquals("student01", principal.username());
        assertEquals(List.of("STUDENT"), principal.roles());
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_STUDENT".equals(authority.getAuthority())));
        assertSame(request, chain.getRequest());
    }

    @Test
    void shouldClearContextWhenTokenIsBlacklisted() throws Exception {
        String token = tokenProvider.createToken(2L, "student01", List.of("STUDENT"));
        String jti = tokenProvider.parse(token).jti();
        when(redisTemplate.hasKey(AuthRedisKeys.blacklist(jti))).thenReturn(true);
        MockHttpServletRequest request = requestWithToken(token);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        // 过滤器清空上下文后继续放行，由 Security 的 EntryPoint 返回 HTTP 401 + 40100
        assertSame(request, chain.getRequest());
    }

    @Test
    void shouldFailOpenWhenRedisIsUnavailable() throws Exception {
        String token = tokenProvider.createToken(2L, "student01", List.of("STUDENT"));
        when(redisTemplate.hasKey(anyString())).thenThrow(new RedisConnectionFailureException("redis down"));
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(requestWithToken(token), new MockHttpServletResponse(), chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication, "Redis 异常时应降级放行（fail-open）");
        assertEquals("student01", ((LoginUser) authentication.getPrincipal()).username());
        assertNotNull(chain.getRequest(), "过滤器应继续执行后续过滤链");
    }

    @Test
    void shouldNotAuthenticateInvalidTokenAndNotTouchRedis() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(requestWithToken("not-a-jwt"), new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(redisTemplate);
        assertNotNull(chain.getRequest());
    }

    @Test
    void shouldPassThroughWhenNoAuthorizationHeader() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(redisTemplate);
        assertSame(request, chain.getRequest());
    }

    @Test
    void shouldSkipParsingWhenSecurityContextAlreadyAuthenticated() throws Exception {
        UsernamePasswordAuthenticationToken existing = new UsernamePasswordAuthenticationToken(
                new LoginUser(9L, "admin", List.of("ADMIN")),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(existing);
        String token = tokenProvider.createToken(2L, "student01", List.of("STUDENT"));

        filter.doFilter(requestWithToken(token), new MockHttpServletResponse(), new MockFilterChain());

        assertSame(existing, SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(redisTemplate);
    }

    private MockHttpServletRequest requestWithToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
