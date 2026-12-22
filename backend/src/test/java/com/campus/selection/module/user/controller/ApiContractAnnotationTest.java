package com.campus.selection.module.user.controller;

import com.campus.selection.common.audit.OperationLog;
import com.campus.selection.common.idempotent.Idempotent;
import com.campus.selection.module.course.controller.CourseController;
import com.campus.selection.module.course.dto.CourseCreateRequest;
import com.campus.selection.module.user.dto.UserCreateRequest;
import com.campus.selection.module.user.dto.UserStatusRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 契约注解守护（反射校验，不启动 Spring）：
 * 管理员接口 @PreAuthorize("hasRole('ADMIN')")、创建用户幂等键/30s、@OperationLog 的 action/resource、路由路径。
 */
class ApiContractAnnotationTest {

    @Test
    void userControllerShouldProtectAllEndpointsAndDeclareCreateContracts() throws Exception {
        assertEquals("/users", UserController.class.getAnnotation(RequestMapping.class).value()[0]);

        Method page = UserController.class.getMethod("page", long.class, long.class, String.class, String.class);
        Method create = UserController.class.getMethod("create", UserCreateRequest.class);
        Method updateStatus = UserController.class.getMethod("updateStatus", Long.class, UserStatusRequest.class);

        for (Method method : List.of(page, create, updateStatus)) {
            PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
            assertNotNull(preAuthorize, method.getName() + " 必须标注 @PreAuthorize");
            assertEquals("hasRole('ADMIN')", preAuthorize.value(), method.getName());
        }
        assertNotNull(page.getAnnotation(GetMapping.class));
        assertNotNull(create.getAnnotation(PostMapping.class));
        assertNotNull(updateStatus.getAnnotation(PutMapping.class));

        Idempotent idempotent = create.getAnnotation(Idempotent.class);
        assertNotNull(idempotent, "POST /users 必须幂等");
        assertEquals("user:create", idempotent.keyPrefix());
        assertEquals(30L, idempotent.expireSeconds());
        assertOperationLog(create, "创建用户", "user");
        assertOperationLog(updateStatus, "修改用户状态", "user");
    }

    @Test
    void courseCreateShouldCarryOperationLogAndKeepExistingContract() throws Exception {
        Method create = CourseController.class.getMethod("create", CourseCreateRequest.class);

        assertOperationLog(create, "新增课程", "course");
        PreAuthorize preAuthorize = create.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasRole('ADMIN')", preAuthorize.value());
        Idempotent idempotent = create.getAnnotation(Idempotent.class);
        assertNotNull(idempotent);
        assertEquals("course:create", idempotent.keyPrefix());
        assertEquals(30L, idempotent.expireSeconds());
    }

    @Test
    void roleAndMenuControllersShouldDeclareExpectedRoutesAndPermissions() throws Exception {
        assertEquals("/roles", RoleController.class.getAnnotation(RequestMapping.class).value()[0]);
        Method list = RoleController.class.getMethod("list");
        assertNotNull(list.getAnnotation(GetMapping.class));
        PreAuthorize preAuthorize = list.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        assertEquals("hasRole('ADMIN')", preAuthorize.value());

        assertEquals("/auth", MenuController.class.getAnnotation(RequestMapping.class).value()[0]);
        Method menus = MenuController.class.getMethod("menus");
        GetMapping getMapping = menus.getAnnotation(GetMapping.class);
        assertNotNull(getMapping);
        assertEquals("/menus", getMapping.value()[0]);
        assertNull(menus.getAnnotation(PreAuthorize.class), "菜单接口任意已登录角色均可访问，不应限制 ADMIN");
    }

    private static void assertOperationLog(Method method, String action, String resource) {
        OperationLog annotation = method.getAnnotation(OperationLog.class);
        assertNotNull(annotation, method.getName() + " 必须标注 @OperationLog");
        assertEquals(action, annotation.action());
        assertEquals(resource, annotation.resource());
    }
}
