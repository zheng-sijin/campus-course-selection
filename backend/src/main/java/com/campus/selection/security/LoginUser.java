package com.campus.selection.security;

import java.util.List;

/**
 * 当前登录用户（放入 SecurityContext 的 principal）。
 */
public record LoginUser(Long userId, String username, List<String> roles) {
}
