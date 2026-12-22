package com.campus.selection.module.course.controller;

import com.campus.selection.common.PageResult;
import com.campus.selection.common.Result;
import com.campus.selection.common.audit.OperationLog;
import com.campus.selection.common.idempotent.Idempotent;
import com.campus.selection.module.course.dto.CourseCreateRequest;
import com.campus.selection.module.course.service.CourseService;
import com.campus.selection.module.course.vo.CourseVO;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "课程")
@Validated
@RestController
@RequestMapping("/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;

    @Operation(summary = "课程分页列表")
    @GetMapping
    public Result<PageResult<CourseVO>> page(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") @Min(value = 1, message = "页码最小为 1") long page,
            @Parameter(description = "每页条数，1-100") @RequestParam(defaultValue = "10") @Min(value = 1, message = "每页条数最小为 1") @Max(value = 100, message = "每页条数最大为 100") long size,
            @Parameter(description = "按课程名称/编号模糊搜索") @RequestParam(required = false) String keyword,
            @Parameter(description = "按开课学院过滤") @RequestParam(required = false) Long departmentId) {
        return Result.ok(courseService.page(page, size, keyword, departmentId));
    }

    @Operation(summary = "课程详情")
    @GetMapping("/{id}")
    public Result<CourseVO> detail(@PathVariable Long id) {
        return Result.ok(courseService.detail(id));
    }

    @Operation(summary = "新增课程（管理员）")
    @PreAuthorize("hasRole('ADMIN')")
    @Idempotent(keyPrefix = "course:create", expireSeconds = 30)
    @OperationLog(action = "新增课程", resource = "course")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody CourseCreateRequest request) {
        return Result.ok(courseService.create(request));
    }
}
