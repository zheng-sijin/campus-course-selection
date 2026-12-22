package com.campus.selection.module.user.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 不连数据库，用 MyBatis 自身解析新写的 Mapper XML：校验 XML 合法、namespace/statement 与接口方法对应、
 * resultType（含嵌套类）可解析，并确认自定义 SQL 未使用 ${} 拼接。
 */
class MapperXmlTest {

    private static final List<String> MAPPER_XMLS = List.of(
            "mapper/SysMenuMapper.xml",
            "mapper/SysRoleMapper.xml",
            "mapper/SysUserMapper.xml"
    );

    @Test
    void shouldParseUserMenuRoleMapperXml() {
        Configuration configuration = new Configuration();
        configuration.setMapUnderscoreToCamelCase(true);

        for (String resource : MAPPER_XMLS) {
            String sql = readResource(resource);
            assertFalse(sql.contains("${"), resource + " 不允许使用 ${} 拼接 SQL");
            try (InputStream in = classLoader().getResourceAsStream(resource)) {
                assertNotNull(in, "缺少 mapper XML: " + resource);
                new XMLMapperBuilder(in, configuration, resource, configuration.getSqlFragments()).parse();
            } catch (Exception e) {
                throw new AssertionError("解析 mapper XML 失败: " + resource, e);
            }
        }

        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysMenuMapper.selectEnabledMenusByUserId"));
        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysRoleMapper.selectByCodes"));
        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysRoleMapper.selectAllOrderById"));
        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysUserMapper.selectUserPage"));
        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysUserMapper.selectUserRoleCodes"));
        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysUserMapper.insertUserRoles"));
        assertTrue(configuration.hasStatement("com.campus.selection.module.user.mapper.SysUserMapper.countByUsername"));
    }

    @Test
    void menuAndRoleSqlShouldFilterDeletedRows() {
        String menuSql = readResource("mapper/SysMenuMapper.xml");
        assertTrue(menuSql.contains("m.deleted = 0"), "菜单 SQL 必须手写 deleted = 0");
        assertTrue(menuSql.contains("m.status = 1"), "菜单 SQL 必须过滤启用菜单");
        assertTrue(menuSql.contains("m.type IN (1, 2)"), "菜单 SQL 只返回目录与菜单");

        String roleSql = readResource("mapper/SysRoleMapper.xml");
        assertTrue(roleSql.contains("deleted = 0"), "角色 SQL 必须手写 deleted = 0");

        String userSql = readResource("mapper/SysUserMapper.xml");
        assertTrue(userSql.contains("u.deleted = 0"), "用户分页 SQL 必须手写 deleted = 0");
        // 用户名全局唯一（唯一索引不含 deleted），countByUsername 故意不加 deleted 条件
        assertTrue(userSql.contains("WHERE username = #{username}"), "用户名唯一性校验应忽略逻辑删除");
    }

    private static ClassLoader classLoader() {
        return MapperXmlTest.class.getClassLoader();
    }

    private static String readResource(String resource) {
        try (InputStream in = classLoader().getResourceAsStream(resource)) {
            assertNotNull(in, "缺少资源: " + resource);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new AssertionError("读取资源失败: " + resource, e);
        }
    }
}
