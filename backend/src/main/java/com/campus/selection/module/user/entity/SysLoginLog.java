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
 * 登录日志（sys_login_log）。
 *
 * <p>仅落库，不在日志/响应中记录密码或 token。</p>
 */
@Getter
@Setter
@TableName("sys_login_log")
public class SysLoginLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联用户 id；用户名不存在或未定位到用户时为 null */
    private Long userId;

    private String username;

    /** true 成功 / false 失败（库中为 TINYINT 1/0） */
    private Boolean success;

    private String ip;

    private String userAgent;

    /** 结果说明，如「登录成功」「用户名或密码错误」 */
    private String message;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
