import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { login as loginApi } from '@/api/auth'
import type { LoginResponse } from '@/api/auth'

const TOKEN_KEY = 'cs_token'
const USER_KEY = 'cs_user'
const ROLES_KEY = 'cs_roles'

function readJson<T>(key: string, fallback: T): T {
  const raw = localStorage.getItem(key)
  if (!raw) return fallback
  try {
    return JSON.parse(raw) as T
  } catch {
    return fallback
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem(TOKEN_KEY) ?? '')
  const user = ref<LoginResponse['user'] | null>(readJson<LoginResponse['user'] | null>(USER_KEY, null))
  const roles = ref<string[]>(readJson<string[]>(ROLES_KEY, []))

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => roles.value.includes('ADMIN'))

  async function login(username: string, password: string): Promise<void> {
    const { data } = await loginApi({ username, password })
    const result = data.data
    token.value = result.accessToken
    user.value = result.user
    roles.value = result.roles
    localStorage.setItem(TOKEN_KEY, result.accessToken)
    localStorage.setItem(USER_KEY, JSON.stringify(result.user))
    localStorage.setItem(ROLES_KEY, JSON.stringify(result.roles))
  }

  function logout(): void {
    token.value = ''
    user.value = null
    roles.value = []
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    localStorage.removeItem(ROLES_KEY)
  }

  return { token, user, roles, isLoggedIn, isAdmin, login, logout }
})
