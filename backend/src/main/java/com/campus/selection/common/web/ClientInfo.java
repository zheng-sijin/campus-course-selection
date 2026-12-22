package com.campus.selection.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;

/**
 * 客户端信息（用于登录日志、操作日志的 IP 与 User-Agent 记录）。
 *
 * <p>IP 优先取 {@code X-Forwarded-For} 的第一段，否则取 {@code getRemoteAddr()}；
 * 字段长度按数据库列上限截断，避免日志写入失败影响主流程。</p>
 */
public record ClientInfo(String ip, String userAgent) {

    public static ClientInfo from(HttpServletRequest request) {
        if (request == null) {
            return new ClientInfo(null, null);
        }
        return new ClientInfo(resolveIp(request), truncate(request.getHeader("User-Agent"), 255));
    }

    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = null;
        if (StringUtils.hasText(forwarded)) {
            ip = forwarded.split(",")[0].trim();
        }
        if (!StringUtils.hasText(ip)) {
            ip = request.getRemoteAddr();
        }
        return truncate(ip, 64);
    }

    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
