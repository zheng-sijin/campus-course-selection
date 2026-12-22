package com.campus.selection.module.auth;

import java.util.List;

/**
 * Redis 中 refresh token 对应的登录态快照，序列化为 JSON：
 * <pre>{"userId":2,"username":"student01","roles":["STUDENT"]}</pre>
 *
 * <p>只保存最小信息；刷新时会重新查库校验用户状态并读取当前角色。</p>
 */
public record RefreshTokenPayload(Long userId, String username, List<String> roles) {
}
