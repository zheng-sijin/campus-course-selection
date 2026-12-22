package com.campus.selection.security;

/**
 * 认证相关 Redis key 约定（登录态）。
 *
 * <p>过滤器（黑名单校验）与认证服务（refresh / 失败计数 / 锁定）共用同一份前缀，
 * 避免两处硬编码字符串漂移。</p>
 */
public final class AuthRedisKeys {

    /** refresh token -> JSON {userId, username, roles}，TTL 7 天 */
    public static final String REFRESH_PREFIX = "auth:refresh:";

    /** 已登出 access token 的 jti -> 1，TTL = token 剩余有效期 */
    public static final String BLACKLIST_PREFIX = "auth:blacklist:";

    /** 登录失败计数，首次失败起 300s 窗口 */
    public static final String FAIL_PREFIX = "auth:fail:";

    /** 登录锁定标记，锁定 900s */
    public static final String LOCK_PREFIX = "auth:lock:";

    private AuthRedisKeys() {
    }

    public static String refresh(String refreshToken) {
        return REFRESH_PREFIX + refreshToken;
    }

    public static String blacklist(String jti) {
        return BLACKLIST_PREFIX + jti;
    }

    public static String fail(String username) {
        return FAIL_PREFIX + username;
    }

    public static String lock(String username) {
        return LOCK_PREFIX + username;
    }
}
