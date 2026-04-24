import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi, type LoginResp, type UserInfo } from '@/api/auth'

function parseUser(): UserInfo | null {
  const raw = localStorage.getItem('user')
  if (!raw || raw === 'undefined') return null
  try { return JSON.parse(raw) } catch { return null }
}

function toUser(r: LoginResp): UserInfo {
  return { id: r.userId, username: r.username, role: r.role }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem('token') || '')
  const user = ref<UserInfo | null>(parseUser())

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => user.value?.role === 'admin')

  function setAuth(t: string, u: UserInfo) {
    token.value = t
    user.value = u
    localStorage.setItem('token', t)
    localStorage.setItem('user', JSON.stringify(u))
  }

  async function login(username: string, password: string) {
    const res = await authApi.login({ username, password })
    const u = toUser(res)
    setAuth(res.token, u)
    return u
  }

  async function register(username: string, password: string) {
    const res = await authApi.register({ username, password })
    const u = toUser(res)
    setAuth(res.token, u)
    return u
  }

  async function fetchMe() {
    const res = await authApi.me()
    const u = toUser(res)
    user.value = u
    localStorage.setItem('user', JSON.stringify(u))
    return u
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('user')
  }

  return { token, user, isLoggedIn, isAdmin, login, register, logout, fetchMe, setAuth }
})
