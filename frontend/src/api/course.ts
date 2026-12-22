import request from './request'
import type { ApiResult, PageResult } from '@/types/api'

export interface CourseVO {
  id: number
  code: string
  name: string
  credit: number
  hours: number
  courseType: string
  departmentId: number
  departmentName?: string
  description?: string
  status: number
  createdAt?: string
  updatedAt?: string
}

export interface CourseQuery {
  page: number
  size: number
  keyword?: string
  departmentId?: number
}

export function getCourses(params: CourseQuery) {
  return request.get<ApiResult<PageResult<CourseVO>>>('/courses', { params })
}

export function getCourse(id: number) {
  return request.get<ApiResult<CourseVO>>(`/courses/${id}`)
}
