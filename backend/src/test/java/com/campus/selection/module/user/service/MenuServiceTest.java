package com.campus.selection.module.user.service;

import com.campus.selection.module.user.entity.SysMenu;
import com.campus.selection.module.user.mapper.SysMenuMapper;
import com.campus.selection.module.user.vo.MenuTreeVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 菜单树：角色可见菜单、父节点禁用/孤儿丢弃、同级 sort ASC / id ASC、空菜单、空 path/icon。
 */
@ExtendWith(MockitoExtension.class)
class MenuServiceTest {

    @Mock
    private SysMenuMapper menuMapper;

    private MenuService menuService;

    @BeforeEach
    void setUp() {
        menuService = new MenuService(menuMapper);
    }

    @Test
    void shouldBuildMenuTreeForAdminWithChildrenAndContractFields() {
        // 模拟 SQL 按 sort ASC, id ASC 返回：子节点（sort=1,2）先于父节点（sort=9）出现
        when(menuMapper.selectEnabledMenusByUserId(1L)).thenReturn(List.of(
                menu(1, 0, "数据看板", "/dashboard", "DataBoard", 2, 1),
                menu(2, 0, "课程中心", "/courses", "Reading", 2, 2),
                menu(3, 0, "选课中心", "/selections", "Tickets", 2, 3),
                menu(5, 4, "课程管理", "/system/courses", "Notebook", 2, 1),
                menu(6, 4, "用户管理", "/system/users", "User", 2, 2),
                menu(4, 0, "系统管理", "/system", "Setting", 1, 9)
        ));

        List<MenuTreeVO> tree = menuService.getMenuTree(1L);

        assertEquals(4, tree.size());
        assertEquals(List.of(1L, 2L, 3L, 4L), tree.stream().map(MenuTreeVO::getId).toList());

        MenuTreeVO dashboard = tree.get(0);
        assertEquals(0L, dashboard.getParentId().longValue());
        assertEquals("数据看板", dashboard.getName());
        assertEquals("/dashboard", dashboard.getPath());
        assertEquals("DataBoard", dashboard.getIcon());
        assertEquals(2, dashboard.getType().intValue());
        assertEquals(1, dashboard.getSort().intValue());
        assertTrue(dashboard.getChildren().isEmpty());

        MenuTreeVO system = tree.get(3);
        assertEquals(4L, system.getId().longValue());
        assertEquals(0L, system.getParentId().longValue());
        assertEquals("系统管理", system.getName());
        assertEquals("/system", system.getPath());
        assertEquals("Setting", system.getIcon());
        assertEquals(1, system.getType().intValue());
        assertEquals(9, system.getSort().intValue());
        assertEquals(List.of(5L, 6L), system.getChildren().stream().map(MenuTreeVO::getId).toList());
        assertEquals(4L, system.getChildren().get(0).getParentId().longValue());
        assertEquals("课程管理", system.getChildren().get(0).getName());
        assertTrue(system.getChildren().get(0).getChildren().isEmpty());
        verify(menuMapper).selectEnabledMenusByUserId(1L);
    }

    @Test
    void shouldDropOrphanMenusWhenParentIsDisabledOrInvisible() {
        // 父节点 4（系统管理）被禁用或未授权 → SQL 不返回它；其子节点 5/6 与孙节点 7 都不能成为根节点
        when(menuMapper.selectEnabledMenusByUserId(2L)).thenReturn(List.of(
                menu(1, 0, "数据看板", "/dashboard", "DataBoard", 2, 1),
                menu(5, 4, "课程管理", "/system/courses", "Notebook", 2, 1),
                menu(6, 4, "用户管理", "/system/users", "User", 2, 2),
                menu(7, 5, "课程审计", "/system/courses/audit", null, 2, 1)
        ));

        List<MenuTreeVO> tree = menuService.getMenuTree(2L);

        assertEquals(List.of(1L), tree.stream().map(MenuTreeVO::getId).toList());
        assertTrue(tree.get(0).getChildren().isEmpty());
    }

    @Test
    void shouldSortSiblingsBySortAscThenIdAscRegardlessOfInputOrder() {
        // 输入顺序故意打乱：验证排序由 Service 兜底保证，不依赖 SQL 的返回顺序
        when(menuMapper.selectEnabledMenusByUserId(3L)).thenReturn(List.of(
                menu(8, 4, "用户管理", "/system/users", "User", 2, 2),
                menu(2, 0, "课程中心", "/courses", "Reading", 2, 2),
                menu(4, 0, "系统管理", "/system", "Setting", 1, 9),
                menu(1, 0, "数据看板", "/dashboard", "DataBoard", 2, 1),
                menu(6, 0, "选课中心", "/selections", "Tickets", 2, 2),
                menu(7, 4, "课程管理", "/system/courses", "Notebook", 2, 1),
                menu(9, 8, "用户审计", "/system/users/audit", null, 2, 1)
        ));

        List<MenuTreeVO> tree = menuService.getMenuTree(3L);

        // 根节点：1(sort1) → 2(sort2,id2) → 6(sort2,id6) → 4(sort9)；sort 相同按 id 升序
        assertEquals(List.of(1L, 2L, 6L, 4L), tree.stream().map(MenuTreeVO::getId).toList());
        // 4 的子节点：7(sort1) 在 8(sort2) 前；孙节点 9 挂在 8 下
        MenuTreeVO system = tree.get(3);
        assertEquals(List.of(7L, 8L), system.getChildren().stream().map(MenuTreeVO::getId).toList());
        assertEquals(List.of(9L), system.getChildren().get(1).getChildren().stream().map(MenuTreeVO::getId).toList());
        assertEquals(8L, system.getChildren().get(1).getChildren().get(0).getParentId().longValue());
    }

    @Test
    void shouldReturnEmptyTreeWhenNoMenus() {
        when(menuMapper.selectEnabledMenusByUserId(9L)).thenReturn(List.of());

        assertTrue(menuService.getMenuTree(9L).isEmpty());
    }

    @Test
    void shouldReturnEmptyTreeWhenMapperReturnsNull() {
        when(menuMapper.selectEnabledMenusByUserId(10L)).thenReturn(null);

        assertTrue(menuService.getMenuTree(10L).isEmpty());
    }

    @Test
    void shouldKeepNullPathAndIconAndEmptyChildrenForLeaf() {
        when(menuMapper.selectEnabledMenusByUserId(5L)).thenReturn(List.of(
                menu(4, 0, "系统管理", null, null, 1, 9)
        ));

        List<MenuTreeVO> tree = menuService.getMenuTree(5L);

        assertEquals(1, tree.size());
        MenuTreeVO system = tree.get(0);
        assertNull(system.getPath());
        assertNull(system.getIcon());
        assertNotNull(system.getChildren());
        assertTrue(system.getChildren().isEmpty());
    }

    private static SysMenu menu(long id, long parentId, String name, String path, String icon, int type, int sort) {
        SysMenu menu = new SysMenu();
        menu.setId(id);
        menu.setParentId(parentId);
        menu.setName(name);
        menu.setPath(path);
        menu.setIcon(icon);
        menu.setType(type);
        menu.setSort(sort);
        menu.setStatus(1);
        return menu;
    }
}
