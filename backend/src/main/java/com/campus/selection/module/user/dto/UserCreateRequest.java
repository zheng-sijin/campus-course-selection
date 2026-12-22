package com.campus.selection.module.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 创建用户请求（ADMIN）。roles 为角色编码数组（如 ["TEACHER"]），不是角色 id；重复项由 Service 去重。
 */
@Getter
@Setter
public class UserCreateRequest {

    @NotBlank(message = "用户名不能为空")
    @Size(max = 64, message = "用户名长度不能超过 64")
    private String username;

    @NotBlank(message = "真实姓名不能为空")
    @Size(max = 64, message = "真实姓名长度不能超过 64")
    private String realName;

    @NotBlank(message = "账号类型不能为空")
    @Pattern(regexp = "STUDENT|TEACHER|ADMIN", message = "账号类型只能是 STUDENT/TEACHER/ADMIN")
    private String userType;

    @NotEmpty(message = "角色不能为空")
    private List<@NotBlank(message = "角色编码不能为空") String> roles;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度需为 6~64 位")
    private String password;

    @Email(message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱长度不能超过 128")
    private String email;

    @Size(max = 32, message = "手机号长度不能超过 32")
    private String phone;
}
