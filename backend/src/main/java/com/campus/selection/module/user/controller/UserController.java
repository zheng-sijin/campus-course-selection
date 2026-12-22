package com.campus.selection.module.user.controller;

import com.campus.selection.common.PageResult;
import com.campus.selection.common.Result;
import com.campus.selection.common.audit.OperationLog;
import com.campus.selection.common.idempotent.Idempotent;
import com.campus.selection.module.user.dto.UserCreateRequest;
import com.campus.selection.module.user.dto.UserStatusRequest;
import com.campus.selection.module.user.service.UserService;
import com.campus.selection.module.user.vo.UserVO;
import com.campus.selection.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户管理")
@Validated
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "用户分页列表（管理员）")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public Result<PageResult<UserVO>> page(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") @Min(value = 1, message = "页码最小为 1") long page,
            @Parameter(description = "每页条数，1-100") @RequestParam(defaultValue = "10") @Min(value = 1, message = "每页条数最小为 1") @Max(value = 100, message = "每页条数最大为 100") long size,
            @Parameter(description = "用户名/姓名模糊搜索") @RequestParam(required = false) String keyword,
            @Parameter(description = "角色编码精确过滤（ADMIN/STUDENT/TEACHER）") @RequestParam(required = false) String role) {
        return Result.ok(userService.page(page, size, keyword, role));
    }

    @Operation(summary = "创建用户（管理员）")
    @PreAuthorize("hasRole('ADMIN')")
    @Idempotent(keyPrefix = "user:create", expireSeconds = 30)
    @OperationLog(action = "创建用户", resource = "user")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody UserCreateRequest request) {
        return Result.ok(userService.create(request));
    }

    @Operation(summary = "启用/禁用用户（管理员）")
    @PreAuthorize("hasRole('ADMIN')")
    @OperationLog(action = "修改用户状态", resource = "user")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request) {
        userService.updateStatus(id, request.getStatus(), SecurityUtils.currentUserId());
        return Result.ok();
    }
}
