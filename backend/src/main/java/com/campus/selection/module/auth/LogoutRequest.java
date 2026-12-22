package com.campus.selection.module.auth;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 登出请求（请求体可选）。
 *
 * <p>refreshToken 可不传；若提供则要求非空且长度不超过 128，同时吊销该 refresh token。</p>
 */
@Getter
@Setter
public class LogoutRequest {

    @Size(max = 128, message = "refreshToken 长度不能超过 128")
    @Pattern(regexp = "(?s).*\\S.*", message = "refreshToken 不能为空")
    private String refreshToken;
}
