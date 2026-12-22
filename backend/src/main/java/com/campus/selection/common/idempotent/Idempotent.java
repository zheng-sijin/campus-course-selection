package com.campus.selection.common.idempotent;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口幂等注解：基于请求头 X-Request-Id + Redis SETNX 实现。
 *
 * <p>使用方式：在 Controller 方法上标注，前端每次提交生成一个新的 X-Request-Id；
 * 同一个请求号在过期窗口内重复提交会被拒绝（DUPLICATE_REQUEST）。</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {

    /** 幂等 key 前缀，为空时使用「类名#方法名」 */
    String keyPrefix() default "";

    /** 幂等窗口，单位秒 */
    long expireSeconds() default 30;

    /** 携带请求号的请求头名称 */
    String headerName() default "X-Request-Id";
}
