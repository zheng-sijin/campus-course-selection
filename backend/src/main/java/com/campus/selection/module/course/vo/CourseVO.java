package com.campus.selection.module.course.vo;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
public class CourseVO {

    private Long id;
    private String code;
    private String name;
    private BigDecimal credit;
    private Integer hours;
    private String courseType;
    private Long departmentId;
    private String departmentName;
    private String description;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
