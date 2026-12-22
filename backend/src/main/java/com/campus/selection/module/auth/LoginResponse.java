package com.campus.selection.module.auth;

import java.util.List;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UserInfo user,
        List<String> roles
) {
    public record UserInfo(Long id, String username, String realName, String userType) {
    }
}
