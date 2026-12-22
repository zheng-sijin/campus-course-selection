package com.campus.selection.module.user.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.common.PageResult;
import com.campus.selection.module.user.dto.UserCreateRequest;
import com.campus.selection.module.user.entity.SysRole;
import com.campus.selection.module.user.entity.SysUser;
import com.campus.selection.module.user.mapper.SysRoleMapper;
import com.campus.selection.module.user.mapper.SysUserMapper;
import com.campus.selection.module.user.vo.RoleVO;
import com.campus.selection.module.user.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 用户管理：创建成功/重复用户名/角色不存在/去重/禁用自己/状态幂等/40400/分页角色装配/角色列表。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private SysUserMapper userMapper;

    @Mock
    private SysRoleMapper roleMapper;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userMapper, roleMapper, passwordEncoder);
    }

    @Test
    void createShouldInsertUserWithBcryptPasswordAndBindRoles() {
        UserCreateRequest request = validCreateRequest("STUDENT");
        when(roleMapper.selectByCodes(new LinkedHashSet<>(List.of("STUDENT"))))
                .thenReturn(List.of(role(2L, "STUDENT", "学生")));
        when(userMapper.countByUsername("student02")).thenReturn(0L);
        stubInsertAssignsId(5L);

        Long id = userService.create(request);

        assertEquals(5L, id.longValue());
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        SysUser inserted = captor.getValue();
        assertEquals("student02", inserted.getUsername());
        assertEquals("张同学", inserted.getRealName());
        assertEquals("STUDENT", inserted.getUserType());
        assertEquals("student02@campus.edu", inserted.getEmail());
        assertEquals("13800000000", inserted.getPhone());
        assertEquals(1, inserted.getStatus().intValue());
        // 密码 BCrypt 入库，绝不明文
        assertNotEquals("123456", inserted.getPassword());
        assertTrue(passwordEncoder.matches("123456", inserted.getPassword()));
        verify(userMapper).insertUserRoles(5L, List.of(2L));
    }

    @Test
    void createShouldTrimInputAndStoreBlankOptionalFieldsAsNull() {
        UserCreateRequest request = validCreateRequest("STUDENT");
        request.setUsername("  student03  ");
        request.setRealName("  王同学  ");
        request.setEmail("");
        request.setPhone("   ");
        when(roleMapper.selectByCodes(anyCollection())).thenReturn(List.of(role(2L, "STUDENT", "学生")));
        when(userMapper.countByUsername("student03")).thenReturn(0L);
        stubInsertAssignsId(7L);

        Long id = userService.create(request);

        assertEquals(7L, id.longValue());
        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        SysUser inserted = captor.getValue();
        assertEquals("student03", inserted.getUsername());
        assertEquals("王同学", inserted.getRealName());
        assertNull(inserted.getEmail());
        assertNull(inserted.getPhone());
    }

    @Test
    void createShouldRejectDuplicateUsername() {
        UserCreateRequest request = validCreateRequest("STUDENT");
        when(roleMapper.selectByCodes(anyCollection())).thenReturn(List.of(role(2L, "STUDENT", "学生")));
        when(userMapper.countByUsername("student02")).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> userService.create(request));

        assertEquals(ErrorCode.USERNAME_EXISTS, ex.getErrorCode());
        assertEquals(40103, ex.getErrorCode().getCode());
        verify(userMapper, never()).insert(any(SysUser.class));
        verify(userMapper, never()).insertUserRoles(anyLong(), anyCollection());
    }

    @Test
    void createShouldTranslateDuplicateKeyExceptionToUsernameExists() {
        UserCreateRequest request = validCreateRequest("STUDENT");
        when(roleMapper.selectByCodes(anyCollection())).thenReturn(List.of(role(2L, "STUDENT", "学生")));
        when(userMapper.countByUsername("student02")).thenReturn(0L);
        when(userMapper.insert(any(SysUser.class))).thenThrow(new DuplicateKeyException("uk_user_username"));

        BizException ex = assertThrows(BizException.class, () -> userService.create(request));

        assertEquals(ErrorCode.USERNAME_EXISTS, ex.getErrorCode());
        assertEquals(40103, ex.getErrorCode().getCode());
        verify(userMapper, never()).insertUserRoles(anyLong(), anyCollection());
    }

    @Test
    void createShouldRejectUnknownRoleWithRoleCodeInMessage() {
        UserCreateRequest request = validCreateRequest("STUDENT", "GHOST");
        when(roleMapper.selectByCodes(anyCollection())).thenReturn(List.of(role(2L, "STUDENT", "学生")));

        BizException ex = assertThrows(BizException.class, () -> userService.create(request));

        assertEquals(ErrorCode.PARAM_ERROR, ex.getErrorCode());
        assertEquals(40000, ex.getErrorCode().getCode());
        assertEquals("角色不存在: GHOST", ex.getMessage());
        verify(userMapper, never()).countByUsername(any());
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void createShouldDeduplicateRoleCodesBeforeLookupAndBinding() {
        UserCreateRequest request = validCreateRequest("TEACHER", "TEACHER");
        when(roleMapper.selectByCodes(new LinkedHashSet<>(List.of("TEACHER"))))
                .thenReturn(List.of(role(3L, "TEACHER", "教师")));
        when(userMapper.countByUsername("student02")).thenReturn(0L);
        stubInsertAssignsId(6L);

        Long id = userService.create(request);

        assertEquals(6L, id.longValue());
        verify(userMapper).insertUserRoles(6L, List.of(3L));
    }

    @Test
    void createShouldRejectEmptyRoles() {
        UserCreateRequest request = validCreateRequest();
        request.setRoles(List.of());

        BizException ex = assertThrows(BizException.class, () -> userService.create(request));

        assertEquals(ErrorCode.PARAM_ERROR, ex.getErrorCode());
        verifyNoInteractions(roleMapper, userMapper);
    }

    @Test
    void updateStatusShouldDisableOtherUser() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, 1));

        userService.updateStatus(2L, 0, 1L);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals(2L, captor.getValue().getId().longValue());
        assertEquals(0, captor.getValue().getStatus().intValue());
    }

    @Test
    void updateStatusShouldRejectDisablingCurrentUser() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, 1));

        BizException ex = assertThrows(BizException.class, () -> userService.updateStatus(1L, 0, 1L));

        assertEquals(ErrorCode.CANNOT_DISABLE_SELF, ex.getErrorCode());
        assertEquals(40104, ex.getErrorCode().getCode());
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateStatusShouldBeIdempotentWhenStatusUnchanged() {
        when(userMapper.selectById(2L)).thenReturn(user(2L, 0));

        userService.updateStatus(2L, 0, 1L);

        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateStatusShouldAllowEnablingSelf() {
        // 契约只禁止「禁用自己」；启用自己（例如数据修复场景）不拦截
        when(userMapper.selectById(1L)).thenReturn(user(1L, 0));

        userService.updateStatus(1L, 1, 1L);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).updateById(captor.capture());
        assertEquals(1, captor.getValue().getStatus().intValue());
    }

    @Test
    void updateStatusShouldThrowNotFoundWhenUserMissing() {
        when(userMapper.selectById(99L)).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> userService.updateStatus(99L, 0, 1L));

        assertEquals(ErrorCode.NOT_FOUND, ex.getErrorCode());
        assertEquals(40400, ex.getErrorCode().getCode());
        assertEquals("用户不存在", ex.getMessage());
        verify(userMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    void updateStatusShouldRejectInvalidStatusValue() {
        BizException ex = assertThrows(BizException.class, () -> userService.updateStatus(2L, 2, 1L));

        assertEquals(ErrorCode.PARAM_ERROR, ex.getErrorCode());
        verifyNoInteractions(userMapper);
    }

    @Test
    void pageShouldNormalizeFiltersAndFillRolesInBatch() {
        Page<UserVO> dbPage = new Page<>(1, 10);
        dbPage.setRecords(List.of(userVO(4L, "teacher02"), userVO(2L, "student01"), userVO(9L, "nobody")));
        dbPage.setTotal(3);
        when(userMapper.selectUserPage(any(), eq("stu"), eq("STUDENT"))).thenReturn(dbPage);
        when(userMapper.selectUserRoleCodes(List.of(4L, 2L, 9L))).thenReturn(List.of(
                new SysUserMapper.UserRoleCode(4L, "ADMIN"),
                new SysUserMapper.UserRoleCode(4L, "TEACHER"),
                new SysUserMapper.UserRoleCode(2L, "STUDENT")));

        PageResult<UserVO> result = userService.page(1, 10, "  stu  ", " student ");

        assertEquals(3L, result.getTotal());
        assertEquals(1L, result.getPage());
        assertEquals(10L, result.getSize());
        assertEquals(1L, result.getPages());
        assertEquals(List.of("ADMIN", "TEACHER"), result.getRecords().get(0).getRoles());
        assertEquals(List.of("STUDENT"), result.getRecords().get(1).getRoles());
        assertEquals(List.of(), result.getRecords().get(2).getRoles());
        verify(userMapper).selectUserRoleCodes(List.of(4L, 2L, 9L));
    }

    @Test
    void pageShouldIgnoreBlankFiltersAndSkipRoleQueryForEmptyPage() {
        Page<UserVO> dbPage = new Page<>(2, 5);
        dbPage.setRecords(List.of());
        dbPage.setTotal(0);
        when(userMapper.selectUserPage(any(), isNull(), isNull())).thenReturn(dbPage);

        PageResult<UserVO> result = userService.page(2, 5, "   ", "  ");

        assertTrue(result.getRecords().isEmpty());
        assertEquals(0L, result.getTotal());
        assertEquals(2L, result.getPage());
        assertEquals(5L, result.getSize());
        verify(userMapper, never()).selectUserRoleCodes(anyCollection());
    }

    @Test
    void listRolesShouldMapRolesInIdOrder() {
        when(roleMapper.selectAllOrderById()).thenReturn(List.of(
                role(1L, "ADMIN", "系统管理员", "维护课程、教学班、学期与用户"),
                role(2L, "STUDENT", "学生", "浏览课程、选课、退课、查课表"),
                role(3L, "TEACHER", "教师", null)));

        List<RoleVO> roles = userService.listRoles();

        assertEquals(List.of("ADMIN", "STUDENT", "TEACHER"), roles.stream().map(RoleVO::getCode).toList());
        assertEquals(1L, roles.get(0).getId().longValue());
        assertEquals("系统管理员", roles.get(0).getName());
        assertEquals("维护课程、教学班、学期与用户", roles.get(0).getDescription());
        assertNull(roles.get(2).getDescription());
    }

    // ---------------------------------------------------------------- helpers

    private void stubInsertAssignsId(long id) {
        doAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(id);
            return 1;
        }).when(userMapper).insert(any(SysUser.class));
    }

    private static UserCreateRequest validCreateRequest(String... roles) {
        UserCreateRequest request = new UserCreateRequest();
        request.setUsername("student02");
        request.setRealName("张同学");
        request.setUserType("STUDENT");
        request.setRoles(new ArrayList<>(List.of(roles)));
        request.setPassword("123456");
        request.setEmail("student02@campus.edu");
        request.setPhone("13800000000");
        return request;
    }

    private static SysRole role(long id, String code, String name) {
        return role(id, code, name, null);
    }

    private static SysRole role(long id, String code, String name, String description) {
        SysRole role = new SysRole();
        role.setId(id);
        role.setCode(code);
        role.setName(name);
        role.setDescription(description);
        return role;
    }

    private static SysUser user(long id, int status) {
        SysUser user = new SysUser();
        user.setId(id);
        user.setStatus(status);
        user.setUsername("user" + id);
        return user;
    }

    private static UserVO userVO(long id, String username) {
        UserVO vo = new UserVO();
        vo.setId(id);
        vo.setUsername(username);
        return vo;
    }
}
