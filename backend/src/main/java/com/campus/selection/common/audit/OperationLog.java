package com.campus.selection.common.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解：标注在 Controller 方法上，由 {@link OperationLogAspect} 在方法执行后（无论成功或异常）落库 sys_operation_log。
 *
 * <p>与 {@code @Idempotent} 同时使用时：幂等切面 {@code @Order(1)} 先执行（重复请求被提前拦截、不写操作日志），
 * 本切面 {@code @Order(2)} 记录真正进入后续链路的请求（含业务异常与被 @PreAuthorize 拒绝的请求）。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {

    /** 业务动作，如 "新增课程" */
    String action();

    /** 业务资源标识，如 "course" / "user" */
    String resource();
}
