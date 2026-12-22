package com.campus.selection.security;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * JWT 配置，对应 application.yml 中的 app.jwt.*。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    /** HS256 密钥，长度必须 >= 32 字节。生产环境通过环境变量 JWT_SECRET 注入。 */
    private String secret;

    /** access token 有效期 */
    private Duration accessTokenTtl = Duration.ofHours(2);

    /** refresh token 有效期（不透明 UUID，只存 Redis；默认 7 天） */
    private Duration refreshTokenTtl = Duration.ofDays(7);

    /** 签发者 */
    private String issuer = "course-selection";
}
