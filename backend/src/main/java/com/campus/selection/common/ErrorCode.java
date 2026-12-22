package com.campus.selection.common;

import lombok.Getter;

/**
 * 业务错误码。
 *
 * <p>编码规则：5 位数字，前 3 位为领域，后 2 位为具体原因。
 * 例如 41001 = 课程领域（410）的第 01 个原因。新增错误码时必须同步 docs/03-接口设计.md。</p>
 */
@Getter
public enum ErrorCode {

    SUCCESS(0, "成功"),

    // 400xx 参数与请求
    PARAM_ERROR(40000, "参数校验失败"),
    IDEMPOTENT_MISSING(40001, "缺少请求号 X-Request-Id"),

    // 401xx 认证
    UNAUTHORIZED(40100, "未登录或登录已过期"),
    INVALID_CREDENTIALS(40101, "用户名或密码错误"),
    LOGIN_LOCKED(40102, "登录失败次数过多，请 15 分钟后再试"),
    USERNAME_EXISTS(40103, "用户名已存在"),
    CANNOT_DISABLE_SELF(40104, "不能禁用当前登录账号"),

    // 403xx 授权
    FORBIDDEN(40300, "无权限访问"),
    ACCOUNT_DISABLED(40301, "账号已被禁用"),

    // 404xx 资源
    NOT_FOUND(40400, "资源不存在"),

    // 409xx 冲突
    DUPLICATE_REQUEST(40901, "重复请求，请勿重复提交"),
    COURSE_CODE_EXISTS(41001, "课程编号已存在"),
    COURSE_NOT_FOUND(41002, "课程不存在"),

    // 42xxx 选课领域（Step 3 起使用）
    SELECTION_DUPLICATED(42001, "已选过该教学班"),
    SELECTION_SAME_COURSE(42002, "同一课程只能选择一个教学班"),
    SELECTION_FULL(42003, "教学班名额已满"),
    SELECTION_TIME_CONFLICT(42004, "与已选课程时间冲突"),
    SELECTION_CREDIT_EXCEEDED(42005, "超过本学期学分上限"),
    SELECTION_PREREQUISITE_NOT_MET(42006, "先修课程未通过"),
    SELECTION_TERM_NOT_OPEN(42007, "当前不在选课时间内"),
    SELECTION_NOT_ALLOWED(42008, "当前账号不属于选课对象"),
    SELECTION_RECORD_NOT_FOUND(42009, "选课记录不存在"),
    SELECTION_LIMIT_REACHED(42010, "已达到同一课程类别的选课数量上限"),

    // 43xxx 限流
    RATE_LIMITED(43001, "请求过于频繁，请稍后重试"),

    // 44xxx AI
    AI_QUOTA_EXCEEDED(44001, "今日 AI 使用额度已用完"),
    AI_SERVICE_UNAVAILABLE(44002, "AI 服务暂时不可用，请稍后重试"),

    // 500xx 系统
    SYSTEM_ERROR(50000, "系统繁忙，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
