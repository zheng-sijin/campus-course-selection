package com.campus.selection.module.auth;

import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.common.GlobalExceptionHandler;
import com.campus.selection.common.web.ClientInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AuthController 的 MVC 层契约测试（MockMvc standalone，不启动 Spring 上下文，不连 DB/Redis）。
 *
 * <p>覆盖：refresh 与登录响应字段、logout 请求体各种形态（JSON / 空对象 / 无请求体 /
 * 空 form-urlencoded / 非法 JSON / 超长和空白 token）、参数校验 40000、BizException 的 HTTP 200 语义、
 * 以及登录时 ClientInfo 透传。</p>
 */
class AuthControllerWebTest {

    private AuthService authService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        authService = mock(AuthService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    // ------------------------------------------------------------------ 登录

    @Test
    void loginShouldReturnRefreshFieldsAndPassClientInfo() throws Exception {
        when(authService.login(any(LoginRequest.class), any(ClientInfo.class))).thenReturn(sampleResponse());

        mockMvc.perform(post("/auth/login")
                        .header("X-Forwarded-For", "203.0.113.9, 10.0.0.1")
                        .header("User-Agent", "JUnit-Agent")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"student01\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").value("access-1"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(7200))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh-1"))
                .andExpect(jsonPath("$.data.refreshExpiresIn").value(604800))
                .andExpect(jsonPath("$.data.user.id").value(2))
                .andExpect(jsonPath("$.data.roles[0]").value("STUDENT"));

        ArgumentCaptor<ClientInfo> clientCaptor = ArgumentCaptor.forClass(ClientInfo.class);
        verify(authService).login(any(LoginRequest.class), clientCaptor.capture());
        assertEquals("203.0.113.9", clientCaptor.getValue().ip());
        assertEquals("JUnit-Agent", clientCaptor.getValue().userAgent());
    }

    @Test
    void loginWithBlankPasswordShouldReturn40000() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"student01\",\"password\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).login(any(), any());
    }

    @Test
    void emptyFormLoginShouldReturn40000WithoutCallingLogout() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content(""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).logout(any(), any());
    }

    // ------------------------------------------------------------------ 刷新

    @Test
    void refreshShouldReturnSameShapeAsLogin() throws Exception {
        when(authService.refresh(any(RefreshRequest.class))).thenReturn(sampleResponse());

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"refresh-old\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").value("access-1"))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh-1"))
                .andExpect(jsonPath("$.data.refreshExpiresIn").value(604800))
                .andExpect(jsonPath("$.data.expiresIn").value(7200))
                .andExpect(jsonPath("$.data.user.username").value("student01"))
                .andExpect(jsonPath("$.data.roles[0]").value("STUDENT"));

        ArgumentCaptor<RefreshRequest> captor = ArgumentCaptor.forClass(RefreshRequest.class);
        verify(authService).refresh(captor.capture());
        assertEquals("refresh-old", captor.getValue().getRefreshToken());
    }

    @Test
    void refreshWithBlankTokenShouldReturn40000() throws Exception {
        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).refresh(any());
    }

    @Test
    void refreshWithInvalidTokenShouldBeHttp200With40100() throws Exception {
        when(authService.refresh(any(RefreshRequest.class))).thenThrow(new BizException(ErrorCode.UNAUTHORIZED));

        mockMvc.perform(post("/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"used-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40100));
    }

    // ------------------------------------------------------------------ 登出

    @Test
    void logoutWithJsonBodyShouldRevokeRefreshToken() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"refresh-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(authService).logout("Bearer access-1", "refresh-1");
    }

    @Test
    void logoutWithEmptyJsonObjectShouldSucceed() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(authService).logout("Bearer access-1", null);
    }

    @Test
    void logoutWithNoBodyShouldSucceed() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(authService).logout("Bearer access-1", null);
    }

    @Test
    void logoutWithEmptyFormUrlEncodedBodyShouldSucceed() throws Exception {
        // Windows PowerShell 5.1 的 POST 空体会默认带 application/x-www-form-urlencoded
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content(""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(authService).logout("Bearer access-1", null);
    }

    @Test
    void emptyFormLogoutShouldConvertServiceFailureToCode50000() throws Exception {
        doThrow(new IllegalStateException("redis down")).when(authService).logout(any(), any());

        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content(""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(50000));
    }

    @Test
    void emptyFormLogoutShouldConvertBizExceptionToItsCode() throws Exception {
        doThrow(new BizException(ErrorCode.UNAUTHORIZED)).when(authService).logout(any(), any());

        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content(""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40100));
    }

    @Test
    void logoutWithNonEmptyFormUrlEncodedBodyShouldReturn40000() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .content("refreshToken=refresh-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).logout(anyString(), any());
    }

    @Test
    void logoutWithOverlongRefreshTokenShouldReturn40000() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + "x".repeat(129) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).logout(anyString(), any());
    }

    @Test
    void logoutWithBlankRefreshTokenShouldReturn40000() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).logout(anyString(), any());
    }

    @Test
    void logoutWithMalformedJsonShouldReturn40000() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer access-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad-json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(40000));

        verify(authService, never()).logout(anyString(), any());
    }

    private LoginResponse sampleResponse() {
        return new LoginResponse(
                "access-1",
                "Bearer",
                7200L,
                "refresh-1",
                604800L,
                new LoginResponse.UserInfo(2L, "student01", "李同学", "STUDENT"),
                List.of("STUDENT"));
    }
}
