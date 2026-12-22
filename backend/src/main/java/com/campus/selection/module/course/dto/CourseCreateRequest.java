package com.campus.selection.module.course.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class CourseCreateRequest {

    @NotBlank(message = "课程编号不能为空")
    @Size(max = 32, message = "课程编号长度不能超过 32")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "课程编号只能包含字母、数字、下划线和连字符")
    private String code;

    @NotBlank(message = "课程名称不能为空")
    @Size(max = 128, message = "课程名称长度不能超过 128")
    private String name;

    @NotNull(message = "学分不能为空")
    @DecimalMin(value = "0.5", message = "学分最小为 0.5")
    @DecimalMax(value = "10.0", message = "学分最大为 10.0")
    private BigDecimal credit;

    @NotNull(message = "学时不能为空")
    @Min(value = 8, message = "学时最小为 8")
    @Max(value = 256, message = "学时最大为 256")
    private Integer hours;

    @NotBlank(message = "课程类型不能为空")
    @Pattern(regexp = "REQUIRED|ELECTIVE|GENERAL", message = "课程类型只能是 REQUIRED/ELECTIVE/GENERAL")
    private String courseType;

    @NotNull(message = "开课学院不能为空")
    private Long departmentId;

    @Size(max = 2000, message = "课程简介长度不能超过 2000")
    private String description;
}
