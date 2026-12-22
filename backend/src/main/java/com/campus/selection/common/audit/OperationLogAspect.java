package com.campus.selection.common.audit;

import com.campus.selection.common.TraceIdFilter;
import com.campus.selection.common.web.ClientInfo;
import com.campus.selection.module.user.entity.SysOperationLog;
import com.campus.selection.module.user.service.OperationLogService;
import com.campus.selection.security.LoginUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 操作日志切面：拦截 {@link OperationLog} 标注的 Controller 方法，在方法返回/抛异常后落库 sys_operation_log。
 *
 * <p>关键约定：</p>
 * <ul>
 *   <li>切面顺序 {@code @Order(2)}：在 {@code @Idempotent}（{@code @Order(1)}）之后，幂等重复请求不写操作日志；
 *       在方法级 {@code @PreAuthorize}（Spring Security 拦截器 order=200）之外，被拒绝的请求也会记录为失败操作。</li>
 *   <li>无论成功或异常都会记录；异常记录后原样重抛，不改变业务响应。</li>
 *   <li>请求参数按参数名组装为 JSON 并递归脱敏；HttpServletRequest/HttpServletResponse/BindingResult 等
 *       容器对象不参与序列化。</li>
 *   <li>日志构造/落库失败只打 WARN，绝不影响主流程（落库在 {@code OperationLogService} 的 REQUIRES_NEW 独立事务中）。</li>
 * </ul>
 */
@Slf4j
@Aspect
@Order(2)
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private static final int MAX_METHOD_LENGTH = 200;
    private static final int MAX_PATH_LENGTH = 255;
    private static final int MAX_ACTION_LENGTH = 64;
    private static final int MAX_RESOURCE_LENGTH = 64;
    private static final int MAX_USERNAME_LENGTH = 64;
    private static final int MAX_IP_LENGTH = 64;
    private static final int MAX_ERROR_MSG_LENGTH = 500;
    private static final int MAX_TRACE_ID_LENGTH = 64;
    /** sys_operation_log.request_body 为 TEXT，截断到 4000 字符可安全容纳（utf8mb4 最坏 4 字节/字符） */
    private static final int MAX_REQUEST_BODY_LENGTH = 4000;

    private final OperationLogService operationLogService;
    private final ObjectMapper objectMapper;

    @Around("@annotation(operationLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLog operationLog) throws Throwable {
        long startMs = System.currentTimeMillis();
        Throwable error = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            long costMs = System.currentTimeMillis() - startMs;
            recordSafely(joinPoint, operationLog, costMs, error);
        }
    }

    /**
     * 记录日志；任何异常（序列化失败、数据库异常等）都只打 WARN，不影响主流程与原始异常。
     */
    private void recordSafely(ProceedingJoinPoint joinPoint, OperationLog operationLog, long costMs, Throwable error) {
        try {
            SysOperationLog entity = buildLog(joinPoint, operationLog, costMs, error);
            operationLogService.save(entity);
            if (log.isDebugEnabled()) {
                log.debug("操作日志已记录 action={} resource={} success={} costMs={}",
                        operationLog.action(), operationLog.resource(), entity.getSuccess(), costMs);
            }
        } catch (Exception e) {
            log.warn("操作日志记录失败，不影响主流程: action={} error={}", operationLog.action(), e.getMessage(), e);
        }
    }

    private SysOperationLog buildLog(ProceedingJoinPoint joinPoint, OperationLog annotation, long costMs, Throwable error) {
        SysOperationLog entity = new SysOperationLog();
        entity.setAction(ClientInfo.truncate(annotation.action(), MAX_ACTION_LENGTH));
        entity.setResource(ClientInfo.truncate(annotation.resource(), MAX_RESOURCE_LENGTH));
        entity.setMethod(resolveMethod(joinPoint));
        entity.setRequestBody(buildRequestBody(joinPoint));
        entity.setSuccess(error == null ? 1 : 0);
        entity.setErrorMsg(error == null ? null : resolveErrorMsg(error));
        entity.setCostMs((int) Math.min(costMs, Integer.MAX_VALUE));

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser loginUser) {
            entity.setUserId(loginUser.userId());
            entity.setUsername(ClientInfo.truncate(loginUser.username(), MAX_USERNAME_LENGTH));
        }

        HttpServletRequest request = currentRequest();
        if (request != null) {
            entity.setPath(ClientInfo.truncate(request.getRequestURI(), MAX_PATH_LENGTH));
            entity.setIp(ClientInfo.truncate(ClientInfo.from(request).ip(), MAX_IP_LENGTH));
        }
        String traceId = MDC.get(TraceIdFilter.TRACE_ID_KEY);
        if (!StringUtils.hasText(traceId) && request != null) {
            traceId = request.getHeader(TraceIdFilter.TRACE_ID_HEADER);
        }
        entity.setTraceId(ClientInfo.truncate(traceId, MAX_TRACE_ID_LENGTH));
        return entity;
    }

    private String resolveMethod(ProceedingJoinPoint joinPoint) {
        Signature signature = joinPoint.getSignature();
        String method = signature.getDeclaringType().getSimpleName() + "." + signature.getName();
        return ClientInfo.truncate(method, MAX_METHOD_LENGTH);
    }

    /**
     * 把 Controller 方法参数（排除容器对象）按参数名组装成 Map 后序列化并递归脱敏；失败时返回 null，不抛异常。
     */
    private String buildRequestBody(ProceedingJoinPoint joinPoint) {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0) {
            return null;
        }
        String[] parameterNames = joinPoint.getSignature() instanceof MethodSignature methodSignature
                ? methodSignature.getParameterNames() : null;
        Map<String, Object> params = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (isIgnorableArgument(arg)) {
                continue;
            }
            String name = parameterNames != null && i < parameterNames.length && StringUtils.hasText(parameterNames[i])
                    ? parameterNames[i] : "arg" + i;
            params.put(name, arg);
        }
        if (params.isEmpty()) {
            return null;
        }
        try {
            String json = SensitiveDataMasker.toMaskedJson(params, objectMapper);
            return ClientInfo.truncate(json, MAX_REQUEST_BODY_LENGTH);
        } catch (Exception e) {
            log.warn("操作日志请求参数序列化失败，requestBody 置空: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 判断参数是否应跳过序列化：null、Servlet 容器对象、数据绑定结果、WebRequest、文件上传、流等。
     */
    private boolean isIgnorableArgument(Object arg) {
        if (arg == null) {
            return true;
        }
        return arg instanceof ServletRequest
                || arg instanceof ServletResponse
                || arg instanceof HttpSession
                || arg instanceof BindingResult
                || arg instanceof Errors
                || arg instanceof WebRequest
                || arg instanceof MultipartFile
                || arg instanceof Principal
                || arg instanceof InputStream
                || arg instanceof OutputStream;
    }

    private String resolveErrorMsg(Throwable error) {
        String message = error.getMessage();
        if (!StringUtils.hasText(message)) {
            message = error.getClass().getSimpleName();
        }
        return ClientInfo.truncate(message, MAX_ERROR_MSG_LENGTH);
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }
}
