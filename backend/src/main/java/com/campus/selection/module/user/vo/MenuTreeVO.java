package com.campus.selection.module.user.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * 菜单树节点。字段严格按接口契约：id / parentId / name / path / icon / type / sort / children。
 *
 * <p>path、icon 可为空（全局 non_null 序列化下不出现）；children 叶子节点为空数组而非 null。</p>
 */
@Getter
@Setter
public class MenuTreeVO {

    private Long id;

    /** 父节点 id，根节点为 0 */
    private Long parentId;

    private String name;

    /** 前端路由路径，可能为空 */
    private String path;

    /** Element Plus 图标名，可能为空 */
    private String icon;

    /** 1 目录 / 2 菜单（不返回 3 按钮） */
    private Integer type;

    private Integer sort;

    /** 子节点；叶子节点为空数组 */
    private List<MenuTreeVO> children = new ArrayList<>();
}
