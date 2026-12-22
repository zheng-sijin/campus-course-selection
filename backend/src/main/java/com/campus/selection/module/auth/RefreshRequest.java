package com.campus.selection.module.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 刷新令牌请求。
 */
@Getter
@Setter
public class RefreshRequest {

    @NotBlank(message = "refreshToken 不能为空")
    @Size(max = 128, message = "refreshToken 长度不能超过 128")
    private String refreshToken;
}
