package com.campus.selection.module.user.vo;

import lombok.Getter;
import lombok.Setter;

/**
 * 角色列表项。description 可为空（non_null 下不出现）。
 */
@Getter
@Setter
public class RoleVO {

    private Long id;

    /** 角色编码（创建用户时 roles 传此值） */
    private String code;

    private String name;

    private String description;
}
