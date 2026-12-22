package com.campus.selection.common;

import lombok.Getter;
import lombok.Setter;
import org.slf4j.MDC;

/**
 * 统一响应体。
 *
 * <p>约定：业务成功 code=0；业务失败通过 {@link ErrorCode} 表达，HTTP 状态码保持 200；
 * 仅在认证/授权过滤器阶段返回 401/403 的真实 HTTP 状态码。</p>
 */
@Getter
@Setter
public class Result<T> {

    private int code;
    private String message;
    private T data;
    private String traceId;
    private long timestamp;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> result = new Result<>();
        result.code = ErrorCode.SUCCESS.getCode();
        result.message = ErrorCode.SUCCESS.getMessage();
        result.data = data;
        result.traceId = MDC.get(TraceIdFilter.TRACE_ID_KEY);
        result.timestamp = System.currentTimeMillis();
        return result;
    }

    public static <T> Result<T> fail(ErrorCode errorCode) {
        return fail(errorCode, errorCode.getMessage());
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return fail(errorCode.getCode(), message);
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> result = new Result<>();
        result.code = code;
        result.message = message;
        result.traceId = MDC.get(TraceIdFilter.TRACE_ID_KEY);
        result.timestamp = System.currentTimeMillis();
        return result;
    }
}
