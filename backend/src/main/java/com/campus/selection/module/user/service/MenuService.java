package com.campus.selection.module.user.service;

import com.campus.selection.module.user.entity.SysMenu;
import com.campus.selection.module.user.mapper.SysMenuMapper;
import com.campus.selection.module.user.vo.MenuTreeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单服务：按当前用户角色组装可见菜单树。
 */
@Service
@RequiredArgsConstructor
public class MenuService {

    /** 同级排序：sort ASC, id ASC（空值排最后） */
    private static final Comparator<MenuTreeVO> SIBLING_ORDER = Comparator
            .comparing(MenuTreeVO::getSort, Comparator.nullsLast(Integer::compareTo))
            .thenComparing(MenuTreeVO::getId, Comparator.nullsLast(Long::compareTo));

    private final SysMenuMapper menuMapper;

    /**
     * 查询并组装当前用户可见菜单树。
     *
     * <p>规则：只包含启用（status=1）、未删除、type in (1,2) 的菜单；父节点不可见（被禁用/未授权）时，
     * 其子节点即使被单独授权也不返回（不产生孤儿节点）；根节点 parentId=0；同级按 sort ASC, id ASC；
     * 无菜单时返回空数组。</p>
     */
    public List<MenuTreeVO> getMenuTree(Long userId) {
        List<SysMenu> menus = menuMapper.selectEnabledMenusByUserId(userId);
        if (menus == null || menus.isEmpty()) {
            return new ArrayList<>();
        }

        // 第一遍：建立 id → 节点 的索引（父节点可能晚于子节点出现，必须先建全量索引再挂载）
        Map<Long, MenuTreeVO> nodeMap = new LinkedHashMap<>();
        for (SysMenu menu : menus) {
            if (menu.getId() != null) {
                nodeMap.put(menu.getId(), toVO(menu));
            }
        }

        // 第二遍：挂载到父节点；父节点不在可见集合中 → 丢弃孤儿节点（含其整棵子树）
        List<MenuTreeVO> roots = new ArrayList<>();
        for (SysMenu menu : menus) {
            if (menu.getId() == null) {
                continue;
            }
            MenuTreeVO node = nodeMap.get(menu.getId());
            Long parentId = menu.getParentId();
            if (parentId == null || parentId == 0L) {
                roots.add(node);
                continue;
            }
            MenuTreeVO parent = nodeMap.get(parentId);
            if (parent != null) {
                parent.getChildren().add(node);
            }
        }

        // SQL 已按 sort ASC, id ASC 排序；这里再兜底排序，保证契约不依赖 SQL 的返回顺序
        roots.sort(SIBLING_ORDER);
        for (MenuTreeVO root : roots) {
            sortChildren(root);
        }
        return roots;
    }

    private void sortChildren(MenuTreeVO node) {
        if (node.getChildren().isEmpty()) {
            return;
        }
        node.getChildren().sort(SIBLING_ORDER);
        for (MenuTreeVO child : node.getChildren()) {
            sortChildren(child);
        }
    }

    private MenuTreeVO toVO(SysMenu menu) {
        MenuTreeVO vo = new MenuTreeVO();
        vo.setId(menu.getId());
        vo.setParentId(menu.getParentId());
        vo.setName(menu.getName());
        vo.setPath(menu.getPath());
        vo.setIcon(menu.getIcon());
        vo.setType(menu.getType());
        vo.setSort(menu.getSort());
        return vo;
    }
}
