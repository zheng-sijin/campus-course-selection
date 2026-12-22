package com.campus.selection.module.course.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.selection.common.BizException;
import com.campus.selection.common.ErrorCode;
import com.campus.selection.common.PageResult;
import com.campus.selection.module.course.dto.CourseCreateRequest;
import com.campus.selection.module.course.entity.Course;
import com.campus.selection.module.course.mapper.CourseMapper;
import com.campus.selection.module.course.vo.CourseVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseMapper courseMapper;

    public PageResult<CourseVO> page(long page, long size, String keyword, Long departmentId) {
        Page<CourseVO> pageParam = new Page<>(page, size);
        IPage<CourseVO> result = courseMapper.selectCoursePage(pageParam, keyword, departmentId);
        return PageResult.of(result);
    }

    /**
     * 课程详情：使用 Caffeine 一级缓存（5 分钟）。
     * Step 6 会在此基础上增加 Redis 二级缓存与延迟双删。
     */
    @Cacheable(cacheNames = "courseDetail", key = "#id")
    public CourseVO detail(Long id) {
        CourseVO vo = courseMapper.selectCourseDetail(id);
        if (vo == null) {
            throw new BizException(ErrorCode.COURSE_NOT_FOUND);
        }
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CourseCreateRequest request) {
        Long count = courseMapper.selectCount(Wrappers.<Course>lambdaQuery()
                .eq(Course::getCode, request.getCode()));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.COURSE_CODE_EXISTS);
        }

        Course course = new Course();
        course.setCode(request.getCode());
        course.setName(request.getName());
        course.setCredit(request.getCredit());
        course.setHours(request.getHours());
        course.setCourseType(request.getCourseType());
        course.setDepartmentId(request.getDepartmentId());
        course.setDescription(request.getDescription());
        course.setStatus(1);
        courseMapper.insert(course);
        return course.getId();
    }
}
