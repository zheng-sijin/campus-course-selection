package com.campus.selection.common.idempotent;

import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

/**
 * 幂等切面：Redis SET NX 抢占请求号。
 *
 * <p>注意事项：
 * 1) 未携带 X-Request-Id 时直接放行（不阻断普通调用），核心选课链路由数据库唯一索引兜底；
 * 2) 幂等窗口内即使第一次请求执行失败，key 也不会被删除，需要重试的客户端应换一个请求号。</p>
 */
@Slf4j
@Aspect
@Order(1)
@Component
@RequiredArgsConstructor
public class IdempotentAspect {

    private final StringRedisTemplate stringRedisTemplate;

    @Around("@annotation(com.campus.selection.common.idempotent.Idempotent)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Idempotent idempotent = signature.getMethod().getAnnotation(Idempotent.class);
        if (idempotent == null) {
            return joinPoint.proceed();
        }

        HttpServletRequest request = currentRequest();
        if (request == null) {
            return joinPoint.proceed();
        }

        String requestId = request.getHeader(idempotent.headerName());
        if (!StringUtils.hasText(requestId)) {
            return joinPoint.proceed();
        }
        if (requestId.length() > 64) {
            throw new BizException(ErrorCode.PARAM_ERROR, "请求号过长（最多 64 字符）");
        }

        String prefix = idempotent.keyPrefix();
        if (!StringUtils.hasText(prefix)) {
            prefix = signature.getDeclaringType().getSimpleName() + "#" + signature.getName();
        }
        String key = "idempotent:" + prefix + ":" + requestId;
        Boolean acquired = stringRedisTemplate.opsForValue()
                .setIfAbsent(key, "1", Duration.ofSeconds(idempotent.expireSeconds()));
        if (!Boolean.TRUE.equals(acquired)) {
            log.info("幂等拦截 key={}", key);
            throw new BizException(ErrorCode.DUPLICATE_REQUEST);
        }
        return joinPoint.proceed();
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }
}
