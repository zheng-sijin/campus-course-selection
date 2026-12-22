package com.campus.selection.module.user.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 接口契约序列化：UserVO 时间格式/可选字段/roles，MenuTreeVO 字段与 children。
 * 使用与 application.yml 等价的 non_null + yyyy-MM-dd HH:mm:ss 配置，无需启动 Spring。
 */
class ContractSerializationTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .setSerializationInclusion(JsonInclude.Include.NON_NULL);
    }

    @Test
    void userVoShouldSerializeContractFieldsAndTimeFormat() throws Exception {
        UserVO vo = new UserVO();
        vo.setId(4L);
        vo.setUsername("teacher02");
        vo.setRealName("赵老师");
        vo.setUserType("TEACHER");
        vo.setEmail("teacher02@campus.edu");
        vo.setStatus(1);
        vo.setRoles(List.of("TEACHER"));
        vo.setLastLoginAt(LocalDateTime.of(2026, 12, 22, 10, 5, 0));
        vo.setCreatedAt(LocalDateTime.of(2026, 12, 22, 9, 54, 31));
        vo.setUpdatedAt(LocalDateTime.of(2026, 12, 22, 10, 5, 0));

        String json = objectMapper.writeValueAsString(vo);

        assertTrue(json.contains("\"lastLoginAt\":\"2026-12-22 10:05:00\""), json);
        assertTrue(json.contains("\"createdAt\":\"2026-12-22 09:54:31\""), json);
        assertTrue(json.contains("\"updatedAt\":\"2026-12-22 10:05:00\""), json);
        assertTrue(json.contains("\"roles\":[\"TEACHER\"]"), json);
        assertTrue(json.contains("\"userType\":\"TEACHER\""), json);
        // phone 为 null：non_null 下不出现；password 字段不应存在于 UserVO
        assertFalse(json.contains("\"phone\""), json);
        assertFalse(json.contains("\"password\""), json);
    }

    @Test
    void userVoShouldOmitNullOptionalFieldsAndKeepEmptyRoles() throws Exception {
        UserVO vo = new UserVO();
        vo.setId(2L);
        vo.setUsername("student01");
        vo.setRealName("李同学");
        vo.setUserType("STUDENT");
        vo.setStatus(1);

        String json = objectMapper.writeValueAsString(vo);

        assertFalse(json.contains("\"email\""), json);
        assertFalse(json.contains("\"phone\""), json);
        assertFalse(json.contains("\"lastLoginAt\""), json);
        assertTrue(json.contains("\"roles\":[]"), json);
    }

    @Test
    void menuTreeVoShouldSerializeContractFieldsWithNestedChildren() throws Exception {
        MenuTreeVO child = new MenuTreeVO();
        child.setId(5L);
        child.setParentId(4L);
        child.setName("课程管理");
        child.setPath("/system/courses");
        child.setIcon("Notebook");
        child.setType(2);
        child.setSort(1);

        MenuTreeVO root = new MenuTreeVO();
        root.setId(4L);
        root.setParentId(0L);
        root.setName("系统管理");
        root.setPath("/system");
        root.setIcon("Setting");
        root.setType(1);
        root.setSort(9);
        root.getChildren().add(child);

        String json = objectMapper.writeValueAsString(root);

        assertTrue(json.contains("\"id\":4"), json);
        assertTrue(json.contains("\"parentId\":0"), json);
        assertTrue(json.contains("\"name\":\"系统管理\""), json);
        assertTrue(json.contains("\"path\":\"/system\""), json);
        assertTrue(json.contains("\"icon\":\"Setting\""), json);
        assertTrue(json.contains("\"type\":1"), json);
        assertTrue(json.contains("\"sort\":9"), json);
        assertTrue(json.contains("\"children\":[{\"id\":5"), json);
        assertTrue(json.contains("\"children\":[]"), json);
        assertFalse(json.contains("permission"), "菜单树不返回 permission 字段");
    }

    @Test
    void menuTreeVoShouldOmitNullPathAndIcon() throws Exception {
        MenuTreeVO leaf = new MenuTreeVO();
        leaf.setId(3L);
        leaf.setParentId(0L);
        leaf.setName("选课中心");
        leaf.setType(2);
        leaf.setSort(3);

        String json = objectMapper.writeValueAsString(leaf);

        assertFalse(json.contains("\"path\""), json);
        assertFalse(json.contains("\"icon\""), json);
        assertTrue(json.contains("\"children\":[]"), json);
    }
}
