package com.campus.selection.common.audit;

import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.module.user.dto.UserCreateRequest;
import com.campus.selection.module.user.entity.SysOperationLog;
import com.campus.selection.module.user.service.OperationLogService;
import com.campus.selection.security.LoginUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.BindingResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 操作日志切面轻量单测（Mockito，不启动 Spring 上下文/真实 DB）：
 * 成功记录、异常重抛并记录失败、落库失败不影响主流程、容器参数跳过、请求体序列化失败降级、无 HTTP 上下文。
 */
@ExtendWith(MockitoExtension.class)
class OperationLogAspectTest {

    @Mock
    private OperationLogService operationLogService;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature signature;

    @Mock
    private BindingResult bindingResult;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private OperationLogAspect aspect;

    @BeforeEach
    void setUp() {
        aspect = new OperationLogAspect(operationLogService, objectMapper);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/users");
        request.setRemoteAddr("127.0.0.1");
        request.addHeader("X-Forwarded-For", "10.1.2.3, 10.0.0.1");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        LoginUser loginUser = new LoginUser(1L, "admin", List.of("ADMIN"));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                loginUser, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        MDC.put("traceId", "trace-abc-123");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
        MDC.clear();
    }

    @Test
    void shouldRecordSuccessfulOperationLogWithMaskedRequestBody() throws Throwable {
        UserCreateRequest request = createRequest();
        stubInvocation("create", new String[]{"request"}, new Object[]{request}, 5L);

        Object result = aspect.around(joinPoint, annotationOf("create"));

        assertEquals(5L, ((Long) result).longValue());
        SysOperationLog saved = captureSavedLog();
        assertEquals(1L, saved.getUserId().longValue());
        assertEquals("admin", saved.getUsername());
        assertEquals("SampleController.create", saved.getMethod());
        assertEquals("/api/users", saved.getPath());
        assertEquals("创建用户", saved.getAction());
        assertEquals("user", saved.getResource());
        assertEquals("10.1.2.3", saved.getIp());
        assertEquals(1, saved.getSuccess().intValue());
        assertNull(saved.getErrorMsg());
        assertEquals("trace-abc-123", saved.getTraceId());
        assertNotNull(saved.getCostMs());
        assertTrue(saved.getCostMs() >= 0);
        assertNotNull(saved.getRequestBody());
        assertTrue(saved.getRequestBody().contains("\"password\":\"***\""), saved.getRequestBody());
        assertFalse(saved.getRequestBody().contains("123456"), saved.getRequestBody());
        assertTrue(saved.getRequestBody().contains("\"username\":\"student02\""), saved.getRequestBody());
    }

    @Test
    void shouldRecordFailureAndRethrowOriginalException() throws Throwable {
        UserCreateRequest request = createRequest();
        stubInvocationRaw("create", new String[]{"request"}, new Object[]{request});
        BizException bizException = new BizException(ErrorCode.USERNAME_EXISTS);
        when(joinPoint.proceed()).thenThrow(bizException);

        BizException thrown = assertThrows(BizException.class, () -> aspect.around(joinPoint, annotationOf("create")));

        assertSame(bizException, thrown);
        SysOperationLog saved = captureSavedLog();
        assertEquals(0, saved.getSuccess().intValue());
        assertEquals("用户名已存在", saved.getErrorMsg());
        assertEquals(1L, saved.getUserId().longValue());
        assertEquals("admin", saved.getUsername());
        assertNotNull(saved.getRequestBody());
        assertTrue(saved.getRequestBody().contains("\"password\":\"***\""), saved.getRequestBody());
    }

    @Test
    void shouldFallbackToExceptionClassNameWhenErrorMessageBlank() throws Throwable {
        stubInvocationRaw("create", new String[]{"request"}, new Object[]{null});
        when(joinPoint.proceed()).thenThrow(new IllegalStateException());

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> aspect.around(joinPoint, annotationOf("create")));

        assertNotNull(thrown);
        SysOperationLog saved = captureSavedLog();
        assertEquals(0, saved.getSuccess().intValue());
        assertEquals("IllegalStateException", saved.getErrorMsg());
        assertNull(saved.getRequestBody());
    }

    @Test
    void shouldNotAffectMainFlowWhenOperationLogSaveFails() throws Throwable {
        stubInvocation("create", new String[]{"request"}, new Object[]{createRequest()}, 5L);
        doThrow(new RuntimeException("database down")).when(operationLogService).save(any(SysOperationLog.class));

        Object result = aspect.around(joinPoint, annotationOf("create"));

        assertEquals(5L, ((Long) result).longValue());
        verify(operationLogService).save(any(SysOperationLog.class));
    }

    @Test
    void shouldSkipServletAndBindingResultArgumentsInRequestBody() throws Throwable {
        UserCreateRequest request = createRequest();
        MockHttpServletRequest servletRequest = new MockHttpServletRequest("POST", "/api/users");
        MockHttpServletResponse servletResponse = new MockHttpServletResponse();
        stubInvocation("create",
                new String[]{"servletRequest", "servletResponse", "bindingResult", "request"},
                new Object[]{servletRequest, servletResponse, bindingResult, request}, 5L);

        Object result = aspect.around(joinPoint, annotationOf("create"));

        assertEquals(5L, ((Long) result).longValue());
        SysOperationLog saved = captureSavedLog();
        String body = saved.getRequestBody();
        assertNotNull(body);
        JsonNode json = objectMapper.readTree(body);
        assertEquals(1, json.size(), body);
        assertTrue(json.has("request"), body);
        assertFalse(json.has("servletRequest"), body);
        assertFalse(json.has("servletResponse"), body);
        assertFalse(json.has("bindingResult"), body);
        assertEquals("***", json.get("request").get("password").asText());
        assertEquals("student02", json.get("request").get("username").asText());
    }

    @Test
    void shouldStillSaveLogWhenRequestBodyCannotBeSerialized() throws Throwable {
        Object unserializable = new Object() {
            @SuppressWarnings("unused")
            public String getBoom() {
                throw new IllegalStateException("getter boom");
            }
        };
        stubInvocation("create", new String[]{"request"}, new Object[]{unserializable}, 5L);

        Object result = aspect.around(joinPoint, annotationOf("create"));

        assertEquals(5L, ((Long) result).longValue());
        SysOperationLog saved = captureSavedLog();
        assertNull(saved.getRequestBody());
        assertEquals(1, saved.getSuccess().intValue());
        assertEquals("SampleController.create", saved.getMethod());
    }

    @Test
    void shouldRecordLogWhenNoHttpOrSecurityContext() throws Throwable {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
        MDC.clear();
        stubInvocation("create", new String[]{"request"}, new Object[]{null}, 5L);

        Object result = aspect.around(joinPoint, annotationOf("create"));

        assertEquals(5L, ((Long) result).longValue());
        SysOperationLog saved = captureSavedLog();
        assertNull(saved.getUserId());
        assertNull(saved.getUsername());
        assertNull(saved.getPath());
        assertNull(saved.getIp());
        assertNull(saved.getTraceId());
        assertNull(saved.getRequestBody());
        assertEquals("SampleController.create", saved.getMethod());
        assertEquals(1, saved.getSuccess().intValue());
    }

    // ---------------------------------------------------------------- helpers

    private UserCreateRequest createRequest() {
        UserCreateRequest request = new UserCreateRequest();
        request.setUsername("student02");
        request.setRealName("张同学");
        request.setUserType("STUDENT");
        request.setRoles(List.of("STUDENT"));
        request.setPassword("123456");
        return request;
    }

    private void stubInvocation(String methodName, String[] parameterNames, Object[] args, Object result) throws Throwable {
        stubInvocationRaw(methodName, parameterNames, args);
        when(joinPoint.proceed()).thenReturn(result);
    }

    private void stubInvocationRaw(String methodName, String[] parameterNames, Object[] args) throws Throwable {
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getDeclaringType()).thenReturn(SampleController.class);
        when(signature.getName()).thenReturn(methodName);
        when(signature.getParameterNames()).thenReturn(parameterNames);
        when(joinPoint.getArgs()).thenReturn(args);
    }

    private SysOperationLog captureSavedLog() {
        ArgumentCaptor<SysOperationLog> captor = ArgumentCaptor.forClass(SysOperationLog.class);
        verify(operationLogService).save(captor.capture());
        return captor.getValue();
    }

    private static OperationLog annotationOf(String methodName) throws NoSuchMethodException {
        return SampleController.class.getMethod(methodName, UserCreateRequest.class).getAnnotation(OperationLog.class);
    }

    /**
     * 测试用 Controller 桩：注解与真实 Controller 使用相同声明方式。
     */
    static class SampleController {

        @OperationLog(action = "创建用户", resource = "user")
        public Long create(UserCreateRequest request) {
            return 5L;
        }
    }
}
