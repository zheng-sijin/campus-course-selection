package com.campus.selection.module.user.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户列表项。roles 为角色编码列表（按角色 id 升序，可能为 []）；时间统一 yyyy-MM-dd HH:mm:ss。
 */
@Getter
@Setter
public class UserVO {

    private Long id;

    private String username;

    private String realName;

    /** STUDENT / TEACHER / ADMIN */
    private String userType;

    private String email;

    private String phone;

    /** 1 正常 / 0 禁用 */
    private Integer status;

    /** 角色编码列表，按角色 id 升序；无角色时为 [] */
    private List<String> roles = new ArrayList<>();

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastLoginAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;
}
