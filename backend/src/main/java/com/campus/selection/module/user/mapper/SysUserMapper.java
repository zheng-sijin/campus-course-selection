package com.campus.selection.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.selection.module.user.entity.SysUser;
import com.campus.selection.module.user.vo.UserVO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 查询用户的角色编码列表，例如 ["ADMIN"]。
     */
    @Select("""
            SELECT r.code
            FROM sys_role r
            JOIN sys_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId} AND r.deleted = 0
            ORDER BY r.id
            """)
    List<String> selectRoleCodes(@Param("userId") Long userId);

    /**
     * 用户分页：keyword 对 username/realName 模糊匹配，role 为角色编码精确过滤，按 id DESC 排序。
     * SQL 见 resources/mapper/SysUserMapper.xml；roles 由 Service 通过 {@link #selectUserRoleCodes} 批量装配。
     */
    IPage<UserVO> selectUserPage(Page<UserVO> page,
                                 @Param("keyword") String keyword,
                                 @Param("role") String role);

    /**
     * 批量查询一组用户的角色编码（按 user_id、role_id 升序），避免分页结果逐条查询（N+1）。
     */
    List<UserRoleCode> selectUserRoleCodes(@Param("userIds") Collection<Long> userIds);

    /**
     * 批量绑定用户角色（sys_user_role）。
     */
    int insertUserRoles(@Param("userId") Long userId, @Param("roleIds") Collection<Long> roleIds);

    /**
     * 用户名是否已存在。用户名全局唯一（唯一索引 uk_user_username 不含 deleted），因此包含逻辑删除的数据；
     * 对应 SQL 见 resources/mapper/SysUserMapper.xml。
     */
    long countByUsername(@Param("username") String username);

    /**
     * 用户-角色编码行，仅用于批量装配 {@link UserVO#getRoles()}。
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    class UserRoleCode {

        private Long userId;

        private String code;
    }
}
