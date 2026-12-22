package com.campus.selection.module.auth;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * 认证核心服务。
 *
 * <p>覆盖：密码登录（失败计数/锁定 + 登录日志）、refresh token 轮换（GETDEL 原子消费）、
 * 登出（access token jti 进黑名单 + 可选吊销 refresh）。</p>
 *
 * <p>本类不加 {@code @Transactional}：认证以 Redis 状态为主；登录日志由
 * {@link LoginLogService} 以 REQUIRES_NEW 独立事务写入，且落库失败不影响登录响应。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String BLACKLIST_VALUE = "1";
    private static final String LOGIN_SUCCESS_MESSAGE = "登录成功";

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final JwtProperties jwtProperties;
    private final StringRedisTemplate redisTemplate;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService loginAttemptService;
    private final LoginLogService loginLogService;

    /**
     * 账号密码登录。
     *
     * <p>顺序：锁定检查 → 密码校验（失败计数）→ 禁用校验（不计失败）→ 清空计数/更新登录时间/签发令牌/写日志。
     * 第 5 次错误仍返回 40101 并写入锁定；第 6 次起（含正确密码）返回 40102。</p>
     */
    public LoginResponse login(LoginRequest request, ClientInfo clientInfo) {
        // 与锁定 key 的 trim 归一化保持一致；MySQL collation 不忽略尾随空格，查库前必须 trim
        String username = request.getUsername() == null ? "" : request.getUsername().trim();

        // 锁定检查在密码校验之前：锁定期间即使密码正确也返回 40102
        if (loginAttemptService.isLocked(username)) {
            recordLoginLogSafely(null, username, false, clientInfo, ErrorCode.LOGIN_LOCKED.getMessage());
            throw new BizException(ErrorCode.LOGIN_LOCKED);
        }

        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, username));

        // 统一提示「用户名或密码错误」，不暴露账号是否存在；不存在的用户名同样计数以防枚举
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            loginAttemptService.recordFailure(username);
            recordLoginLogSafely(user == null ? null : user.getId(), username, false, clientInfo,
                    ErrorCode.INVALID_CREDENTIALS.getMessage());
            throw new BizException(ErrorCode.INVALID_CREDENTIALS);
        }

        // 密码正确但账号被禁用：不计入失败次数，记录失败登录日志
        if (!isEnabled(user)) {
            recordLoginLogSafely(user.getId(), username, false, clientInfo, ErrorCode.ACCOUNT_DISABLED.getMessage());
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }

        // 登录成功：清空失败计数 -> 更新最近登录时间 -> 签发令牌 -> 写成功日志
        loginAttemptService.reset(username);
        List<String> roles = currentRoles(user.getId());
        updateLastLoginAt(user.getId());
        String accessToken = tokenProvider.createToken(user.getId(), user.getUsername(), roles);
        String refreshToken = refreshTokenService.issue(user.getId(), user.getUsername(), roles);
        recordLoginLogSafely(user.getId(), user.getUsername(), true, clientInfo, LOGIN_SUCCESS_MESSAGE);

        return buildResponse(accessToken, refreshToken, user, roles);
    }

    /**
     * 刷新令牌：GETDEL 原子消费旧 refresh → 查库校验用户状态并重新读取角色 → 签发新 access + 新 refresh。
     *
     * <p>旧 access token 不吊销（自然过期）；不写登录日志；旧 refresh 一旦被消费，即使后续因
     * 用户不存在/被禁用而失败也不会恢复。</p>
     */
    public LoginResponse refresh(RefreshRequest request) {
        RefreshTokenPayload payload = refreshTokenService.consume(request.getRefreshToken());
        if (payload == null || payload.userId() == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }

        SysUser user = userMapper.selectById(payload.userId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (!isEnabled(user)) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }

        // 角色变更即时生效：重新查库读取当前角色
        List<String> roles = currentRoles(user.getId());
        String accessToken = tokenProvider.createToken(user.getId(), user.getUsername(), roles);
        String refreshToken = refreshTokenService.issue(user.getId(), user.getUsername(), roles);

        return buildResponse(accessToken, refreshToken, user, roles);
    }

    /**
     * 登出：把当前 access token 的 jti 写入黑名单（TTL=剩余秒数）；若提供 refresh token 则吊销。
     *
     * <p>重复登出由过滤器依据黑名单直接返回 HTTP 401 + 40100，不会进入本方法。</p>
     *
     * @param authorizationHeader 原始 Authorization 请求头（Bearer xxx）
     * @param refreshToken        可选；不存在也视为成功（幂等）
     */
    public void logout(String authorizationHeader, String refreshToken) {
        JwtPayload payload = parseAccessToken(authorizationHeader);
        long remainingSeconds = remainingSeconds(payload.expiresAt());
        if (StringUtils.hasText(payload.jti()) && remainingSeconds > 0) {
            redisTemplate.opsForValue().set(
                    AuthRedisKeys.blacklist(payload.jti()),
                    BLACKLIST_VALUE,
                    Duration.ofSeconds(remainingSeconds));
        }
        if (StringUtils.hasText(refreshToken)) {
            refreshTokenService.revoke(refreshToken);
        }
    }

    private JwtPayload parseAccessToken(String authorizationHeader) {
        if (!StringUtils.hasText(authorizationHeader) || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        String token = authorizationHeader.substring(BEARER_PREFIX.length()).trim();
        if (!StringUtils.hasText(token)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        try {
            return tokenProvider.parse(token);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
    }

    /**
     * token 剩余有效秒数（向上取整，至少覆盖剩余毫秒，避免黑名单比 token 先过期）。
     */
    private long remainingSeconds(Date expiresAt) {
        if (expiresAt == null) {
            return 0;
        }
        long remainingMillis = expiresAt.getTime() - System.currentTimeMillis();
        if (remainingMillis <= 0) {
            return 0;
        }
        return (remainingMillis + 999) / 1000;
    }

    private boolean isEnabled(SysUser user) {
        return Integer.valueOf(1).equals(user.getStatus());
    }

    private List<String> currentRoles(Long userId) {
        List<String> roles = userMapper.selectRoleCodes(userId);
        return roles == null ? List.of() : roles;
    }

    private void updateLastLoginAt(Long userId) {
        SysUser update = new SysUser();
        update.setId(userId);
        update.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(update);
    }

    private LoginResponse buildResponse(String accessToken, String refreshToken, SysUser user, List<String> roles) {
        return new LoginResponse(
                accessToken,
                "Bearer",
                jwtProperties.getAccessTokenTtl().toSeconds(),
                refreshToken,
                jwtProperties.getRefreshTokenTtl().toSeconds(),
                new LoginResponse.UserInfo(user.getId(), user.getUsername(), user.getRealName(), user.getUserType()),
                roles);
    }

    /**
     * 登录日志 best-effort：落库异常只打 WARN，绝不改变登录/锁定结果。
     */
    private void recordLoginLogSafely(Long userId, String username, boolean success, ClientInfo clientInfo,
                                      String message) {
        try {
            loginLogService.record(userId, username, success, clientInfo, message);
        } catch (Exception e) {
            log.warn("登录日志写入失败（已忽略，不影响登录结果）: username={}, success={}", username, success, e);
        }
    }
}
