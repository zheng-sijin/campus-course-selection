package com.campus.selection.security;

import java.util.Date;
import java.util.List;

/**
 * JWT 解析结果。
 */
public record JwtPayload(
        Long userId,
        String username,
        List<String> roles,
        String jti,
        Date expiresAt
) {
}
