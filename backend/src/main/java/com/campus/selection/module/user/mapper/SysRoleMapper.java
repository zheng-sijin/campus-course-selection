package com.campus.selection.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.selection.module.user.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

@Mapper
public interface SysRoleMapper extends BaseMapper<SysRole> {

    /**
     * 按角色编码批量查询角色（deleted=0），按 id ASC 返回；SQL 见 resources/mapper/SysRoleMapper.xml。
     * 调用方需保证 codes 非空。
     */
    List<SysRole> selectByCodes(@Param("codes") Collection<String> codes);

    /**
     * 全部角色，按 id ASC 排序（角色列表接口）。
     */
    List<SysRole> selectAllOrderById();
}
