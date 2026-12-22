package com.campus.selection.module.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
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
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 用户管理与角色列表（ADMIN）。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * 用户分页：keyword 模糊匹配 username/realName（空白忽略），role 按角色编码精确过滤（空白忽略、未知角色返回空页）。
     * 返回记录按 id DESC；roles 为角色编码列表（按角色 id 升序，无角色时为 []）。
     */
    public PageResult<UserVO> page(long page, long size, String keyword, String role) {
        String normalizedKeyword = StringUtils.hasText(keyword) ? keyword.trim() : null;
        String normalizedRole = StringUtils.hasText(role) ? role.trim().toUpperCase(Locale.ROOT) : null;

        Page<UserVO> pageParam = new Page<>(page, size);
        IPage<UserVO> userPage = userMapper.selectUserPage(pageParam, normalizedKeyword, normalizedRole);
        List<UserVO> records = userPage.getRecords();
        if (records != null && !records.isEmpty()) {
            fillRoles(records);
        }
        return PageResult.of(userPage);
    }

    /**
     * 创建用户：校验角色编码全部存在 → 校验用户名唯一 → 写 sys_user（BCrypt 密码）+ 批量写 sys_user_role。
     * 返回新用户 id；不创建 student_info/teacher_info 档案（契约已知限制）。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(UserCreateRequest request) {
        // 角色编码校验先于用户名唯一性校验：未知角色属于参数校验失败（40000）
        List<SysRole> roles = resolveRoles(request.getRoles());

        String username = request.getUsername().trim();
        if (userMapper.countByUsername(username) > 0) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName().trim());
        user.setUserType(request.getUserType());
        user.setEmail(normalizeOptional(request.getEmail()));
        user.setPhone(normalizeOptional(request.getPhone()));
        user.setStatus(1);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发创建同名用户：唯一索引 uk_user_username 兜底（逻辑删除的用户名同样占用唯一索引）
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }

        List<Long> roleIds = roles.stream().map(SysRole::getId).toList();
        userMapper.insertUserRoles(user.getId(), roleIds);
        return user.getId();
    }

    /**
     * 启用/禁用用户：禁用自己返回 40104；用户不存在（或已逻辑删除）返回 40400；已处于目标状态时幂等成功。
     *
     * @param currentUserId 当前登录用户 id（由 Controller 从 SecurityUtils 获取后显式传入，便于单测）
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status, Long currentUserId) {
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(1).equals(status)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "状态只能是 0（禁用）或 1（启用）");
        }
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (Integer.valueOf(0).equals(status) && Objects.equals(id, currentUserId)) {
            throw new BizException(ErrorCode.CANNOT_DISABLE_SELF);
        }
        if (Objects.equals(user.getStatus(), status)) {
            // 已处于目标状态：幂等成功，不重复写库
            return;
        }
        SysUser update = new SysUser();
        update.setId(id);
        update.setStatus(status);
        userMapper.updateById(update);
    }

    /**
     * 角色列表，按 id 升序。
     */
    public List<RoleVO> listRoles() {
        List<SysRole> roles = roleMapper.selectAllOrderById();
        if (roles == null || roles.isEmpty()) {
            return new ArrayList<>();
        }
        List<RoleVO> result = new ArrayList<>(roles.size());
        for (SysRole role : roles) {
            RoleVO vo = new RoleVO();
            vo.setId(role.getId());
            vo.setCode(role.getCode());
            vo.setName(role.getName());
            vo.setDescription(role.getDescription());
            result.add(vo);
        }
        return result;
    }

    /**
     * 校验并解析角色编码：去重、去掉首尾空白；任一编码不存在 → 40000「角色不存在: XXX」。
     */
    private List<SysRole> resolveRoles(List<String> requestedRoles) {
        if (requestedRoles == null || requestedRoles.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "角色不能为空");
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String code : requestedRoles) {
            if (StringUtils.hasText(code)) {
                // 角色编码统一 trim + 大写，与 GET /users?role= 的归一化及 /roles 返回的 code 保持一致
                codes.add(code.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (codes.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "角色不能为空");
        }

        List<SysRole> roles = roleMapper.selectByCodes(codes);
        Map<String, SysRole> roleByCode = new LinkedHashMap<>();
        if (roles != null) {
            for (SysRole role : roles) {
                if (role.getCode() != null) {
                    roleByCode.putIfAbsent(role.getCode().toUpperCase(Locale.ROOT), role);
                }
            }
        }
        List<SysRole> resolved = new ArrayList<>(codes.size());
        for (String code : codes) {
            SysRole role = roleByCode.get(code);
            if (role == null || role.getId() == null) {
                throw new BizException(ErrorCode.PARAM_ERROR, "角色不存在: " + code);
            }
            resolved.add(role);
        }
        return resolved;
    }

    /**
     * 批量装配用户角色编码，避免分页结果逐条查询（N+1）。
     */
    private void fillRoles(List<UserVO> records) {
        List<Long> userIds = records.stream()
                .map(UserVO::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, List<String>> rolesByUser = new LinkedHashMap<>();
        if (!userIds.isEmpty()) {
            List<SysUserMapper.UserRoleCode> rows = userMapper.selectUserRoleCodes(userIds);
            if (rows != null) {
                for (SysUserMapper.UserRoleCode row : rows) {
                    if (row.getUserId() == null || row.getCode() == null) {
                        continue;
                    }
                    rolesByUser.computeIfAbsent(row.getUserId(), key -> new ArrayList<>()).add(row.getCode());
                }
            }
        }
        for (UserVO vo : records) {
            List<String> roles = rolesByUser.get(vo.getId());
            vo.setRoles(roles == null ? new ArrayList<>() : roles);
        }
    }

    private String normalizeOptional(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
