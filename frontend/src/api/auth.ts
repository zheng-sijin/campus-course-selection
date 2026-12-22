import request from './request'
import type { ApiResult } from '@/types/api'

export interface LoginPayload {
  username: string
  password: string
}

export interface LoginUserInfo {
  id: number
  username: string
  realName: string
  userType: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: LoginUserInfo
  roles: string[]
}

export interface CurrentUser {
  userId: number
  username: string
  roles: string[]
}

export function login(payload: LoginPayload) {
  return request.post<ApiResult<LoginResponse>>('/auth/login', payload)
}

export function getMe() {
  return request.get<ApiResult<CurrentUser>>('/auth/me')
}
