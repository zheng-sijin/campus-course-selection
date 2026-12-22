package com.campus.selection.module.user.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 纯 Bean Validation 单测（不启动 Spring 上下文）：验证 Issue #3 §7.2 / §7.3 的字段校验与错误提示。
 */
class UserRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void validCreateRequestShouldPass() {
        assertTrue(messages(validCreateRequest()).isEmpty());
    }

    @Test
    void createRequestShouldRejectInvalidUserType() {
        UserCreateRequest request = validCreateRequest();
        request.setUserType("GUEST");

        assertEquals(Set.of("账号类型只能是 STUDENT/TEACHER/ADMIN"), messages(request));
    }

    @Test
    void createRequestShouldRejectBadPasswordLength() {
        UserCreateRequest tooShort = validCreateRequest();
        tooShort.setPassword("12345");
        assertEquals(Set.of("密码长度需为 6~64 位"), messages(tooShort));

        UserCreateRequest tooLong = validCreateRequest();
        tooLong.setPassword("a".repeat(65));
        assertEquals(Set.of("密码长度需为 6~64 位"), messages(tooLong));
    }

    @Test
    void createRequestShouldRejectBlankUsernameAndOverlongRealName() {
        UserCreateRequest request = validCreateRequest();
        request.setUsername("   ");
        request.setRealName("名".repeat(65));

        Set<String> messages = messages(request);
        assertTrue(messages.contains("用户名不能为空"), messages.toString());
        assertTrue(messages.contains("真实姓名长度不能超过 64"), messages.toString());
    }

    @Test
    void createRequestShouldRejectEmptyRolesAndBlankRoleElement() {
        UserCreateRequest empty = validCreateRequest();
        empty.setRoles(List.of());
        assertEquals(Set.of("角色不能为空"), messages(empty));

        UserCreateRequest nullRoles = validCreateRequest();
        nullRoles.setRoles(null);
        assertEquals(Set.of("角色不能为空"), messages(nullRoles));

        UserCreateRequest blankElement = validCreateRequest();
        blankElement.setRoles(List.of("STUDENT", "  "));
        assertEquals(Set.of("角色编码不能为空"), messages(blankElement));
    }

    @Test
    void createRequestShouldRejectInvalidEmailAndOverlongPhone() {
        UserCreateRequest request = validCreateRequest();
        request.setEmail("not-an-email");
        request.setPhone("1".repeat(33));

        Set<String> messages = messages(request);
        assertTrue(messages.contains("邮箱格式不正确"), messages.toString());
        assertTrue(messages.contains("手机号长度不能超过 32"), messages.toString());
    }

    @Test
    void createRequestShouldAllowMissingOptionalEmailAndPhone() {
        UserCreateRequest request = validCreateRequest();
        request.setEmail(null);
        request.setPhone(null);

        assertTrue(messages(request).isEmpty());
    }

    @Test
    void statusRequestShouldAcceptOnlyZeroOrOne() {
        assertTrue(messages(statusRequest(0)).isEmpty());
        assertTrue(messages(statusRequest(1)).isEmpty());
        assertEquals(Set.of("状态不能为空"), messages(statusRequest(null)));
        assertEquals(Set.of("状态只能是 0（禁用）或 1（启用）"), messages(statusRequest(2)));
        assertEquals(Set.of("状态只能是 0（禁用）或 1（启用）"), messages(statusRequest(-1)));
    }

    // ---------------------------------------------------------------- helpers

    private static <T> Set<String> messages(T request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    private static UserCreateRequest validCreateRequest() {
        UserCreateRequest request = new UserCreateRequest();
        request.setUsername("student02");
        request.setRealName("张同学");
        request.setUserType("STUDENT");
        request.setRoles(List.of("STUDENT"));
        request.setPassword("123456");
        request.setEmail("student02@campus.edu");
        request.setPhone("13800000000");
        return request;
    }

    private static UserStatusRequest statusRequest(Integer status) {
        UserStatusRequest request = new UserStatusRequest();
        request.setStatus(status);
        return request;
    }
}
