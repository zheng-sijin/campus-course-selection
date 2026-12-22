package com.campus.selection.module.auth;

import java.util.List;

/**
 * 登录 / 刷新令牌成功响应。
 *
 * <p>登录与刷新返回结构完全同构；expiresIn / refreshExpiresIn 单位为秒。</p>
 */
public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn,
        UserInfo user,
        List<String> roles
) {
    public record UserInfo(Long id, String username, String realName, String userType) {
    }
}
