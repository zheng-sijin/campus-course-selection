package com.campus.selection.module.user.controller;

import com.campus.selection.common.Result;
import com.campus.selection.module.user.service.UserService;
import com.campus.selection.module.user.vo.RoleVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "角色")
@RestController
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleController {

    private final UserService userService;

    @Operation(summary = "角色列表（管理员）")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public Result<List<RoleVO>> list() {
        return Result.ok(userService.listRoles());
    }
}
