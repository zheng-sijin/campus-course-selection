package com.campus.selection.module.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.selection.module.course.entity.Course;
import com.campus.selection.module.course.vo.CourseVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    /**
     * 课程分页列表（带学院名称），SQL 见 resources/mapper/CourseMapper.xml。
     */
    IPage<CourseVO> selectCoursePage(Page<CourseVO> page,
                                     @Param("keyword") String keyword,
                                     @Param("departmentId") Long departmentId);

    CourseVO selectCourseDetail(@Param("id") Long id);
}
