package com.campus.selection.module.user.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 菜单/权限点（sys_menu）。Step 1 只读取 type in (1,2) 的目录与菜单，按钮权限点（type=3）不返回。
 */
@Getter
@Setter
@TableName("sys_menu")
public class SysMenu {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 父级菜单 id，0 为根 */
    private Long parentId;

    private String name;

    /** 前端路由路径，可空 */
    private String path;

    /** 权限标识，如 course:view */
    private String permission;

    /** Element Plus 图标名，可空 */
    private String icon;

    /** 1 目录 / 2 菜单 / 3 按钮 */
    private Integer type;

    private Integer sort;

    /** 1 启用 / 0 停用 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
