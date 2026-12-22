package com.campus.selection.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.selection.module.user.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    /**
     * 查询用户可通过角色访问的启用菜单（仅 type in (1,2)，status=1，deleted=0），按 sort ASC, id ASC 排序。
     *
     * <p>父节点被禁用/未授权时不会出现在结果中，其子节点由 {@code MenuService} 组装树时作为孤儿丢弃。
     * SQL 见 resources/mapper/SysMenuMapper.xml。</p>
     */
    List<SysMenu> selectEnabledMenusByUserId(@Param("userId") Long userId);
}
