package com.campus.selection.module.auth;

import com.campus.selection.security.AuthRedisKeys;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 * 登录失败计数与锁定（Redis）。
 *
 * <p>规则（与 Issue #3 一致）：</p>
 * <ul>
 *   <li>{@code auth:fail:{username}}：登录失败计数，首次失败起 300s 窗口；</li>
 *   <li>连续 5 次错误密码 → 写入 {@code auth:lock:{username}}（900s）并删除计数；</li>
 *   <li>登录成功删除失败计数；锁定期间返回 40102。</li>
 * </ul>
 *
 * <p>用户名做 trim + 小写归一化后再拼 key：数据库用户名比较不区分大小写/首尾空格，
 * 若按原始输入拼 key，攻击者可通过大小写或空格变体绕过锁定。</p>
 */
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    /** 首次失败起的计数窗口 */
    public static final Duration FAIL_WINDOW = Duration.ofSeconds(300);

    /** 锁定持续时间 */
    public static final Duration LOCK_DURATION = Duration.ofSeconds(900);

    /** 触发锁定的失败次数 */
    public static final int MAX_FAILURES = 5;

    private final StringRedisTemplate redisTemplate;

    /**
     * 当前用户名是否处于锁定状态。
     */
    public boolean isLocked(String username) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(AuthRedisKeys.lock(normalize(username))));
    }

    /**
     * 记录一次登录失败。返回本次失败是否触发了锁定（第 5 次返回 true，但调用方仍返回 40101）。
     */
    public boolean recordFailure(String username) {
        String keyUsername = normalize(username);
        String failKey = AuthRedisKeys.fail(keyUsername);
        Long failures = redisTemplate.opsForValue().increment(failKey);
        if (failures == null) {
            return false;
        }
        if (failures == 1L) {
            // 只在首次失败时设置窗口，后续失败不续期
            redisTemplate.expire(failKey, FAIL_WINDOW);
        }
        if (failures < MAX_FAILURES) {
            return false;
        }
        // 达到阈值：写锁定并清空计数
        redisTemplate.opsForValue().set(AuthRedisKeys.lock(keyUsername), "1", LOCK_DURATION);
        redisTemplate.delete(failKey);
        return true;
    }

    /**
     * 登录成功后清空失败计数（锁定状态下不会走到登录成功分支）。
     */
    public void reset(String username) {
        redisTemplate.delete(AuthRedisKeys.fail(normalize(username)));
    }

    private String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
