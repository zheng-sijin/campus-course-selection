package com.campus.selection.module.auth;

import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.common.Result;
import com.campus.selection.common.web.ClientInfo;
import com.campus.selection.security.LoginUser;
import com.campus.selection.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@Tag(name = "认证")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "账号密码登录（返回 access token + refresh token）")
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return Result.ok(authService.login(request, ClientInfo.from(httpRequest)));
    }

    @Operation(summary = "刷新令牌（refresh token 轮换，旧 refresh 立即失效）")
    @PostMapping("/refresh")
    public Result<LoginResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return Result.ok(authService.refresh(request));
    }

    /**
     * 退出登录。请求体可选：{@code {}} 或 {@code {"refreshToken":"..."}}；无请求体时仅拉黑 access token。
     */
    @Operation(summary = "退出登录（access token 加入黑名单，可选吊销 refresh token）")
    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                               @Valid @RequestBody(required = false) LogoutRequest request) {
        authService.logout(authorization, request == null ? null : request.getRefreshToken());
        return Result.ok();
    }

    /**
     * 兼容「无请求体但 Content-Type 非 JSON」的场景：例如 Windows PowerShell 5.1 的
     * {@code Invoke-WebRequest -Method POST} 空体会默认发送 {@code application/x-www-form-urlencoded}，
     * Spring 对 {@code @RequestBody} 会先报不支持的媒体类型。
     *
     * <p>空请求体按「未提供 refreshToken 的登出」处理；若确实带了非 JSON 请求体，按参数错误 40000 处理。</p>
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleUnsupportedLogoutMediaType(HttpServletRequest request) {
        String uri = request.getRequestURI();
        boolean isLogout = uri != null && uri.endsWith("/auth/logout");
        // 只对「空体的退出登录」做兼容；登录/刷新带错 Content-Type 或登出带非空非 JSON 体，一律参数错误。
        // 注意：@ExceptionHandler 内抛出的异常不会走 GlobalExceptionHandler（会变成 HTTP 500），
        // 因此这里自行捕获并转换成统一 Result；contentLength != 0 把 chunked(-1) 也视为可能非空。
        if (!isLogout || request.getContentLengthLong() != 0) {
            return Result.fail(ErrorCode.PARAM_ERROR);
        }
        try {
            authService.logout(request.getHeader(HttpHeaders.AUTHORIZATION), null);
            return Result.ok();
        } catch (BizException e) {
            return Result.fail(e.getErrorCode(), e.getMessage());
        } catch (Exception e) {
            log.error("空体登出处理失败", e);
            return Result.fail(ErrorCode.SYSTEM_ERROR);
        }
    }

    @Operation(summary = "获取当前登录用户")
    @GetMapping("/me")
    public Result<LoginUser> me() {
        return Result.ok(SecurityUtils.currentUser());
    }
}
