package com.campus.selection.module.user.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 操作日志（sys_operation_log）：由 {@code @OperationLog} 切面在接口执行后落库，Step 1 不提供查询接口。
 *
 * <p>resource 列由 V3 迁移新增；request_body 为脱敏后的请求参数 JSON。</p>
 */
@Getter
@Setter
@TableName("sys_operation_log")
public class SysOperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 操作人 id，匿名/无登录态时为空 */
    private Long userId;

    /** 操作人账号 */
    private String username;

    /** 类名.方法名，如 UserController.create */
    private String method;

    /** 请求路径，如 /api/users */
    private String path;

    /** 业务动作，如 新增课程 */
    private String action;

    /** 业务资源标识，如 course/user */
    private String resource;

    /** 请求参数 JSON（password/token/secret 等敏感字段已脱敏为 ***） */
    private String requestBody;

    /** 客户端 IP（X-Forwarded-For 第一段，否则 remoteAddr） */
    private String ip;

    /** 耗时（毫秒） */
    private Integer costMs;

    /** 1 成功 / 0 失败 */
    private Integer success;

    /** 失败原因（异常 message，截断至 500 字符） */
    private String errorMsg;

    /** 链路追踪 id，与日志/响应头 X-Trace-Id 一致 */
    private String traceId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
