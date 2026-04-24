import http from './http'

export interface LoginResp {
  token: string
  tokenName?: string
  userId: number
  username: string
  role: 'admin' | 'user'
}
export interface UserInfo {
  id: number
  username: string
  role: 'admin' | 'user'
}

export const authApi = {
  login: (data: { username: string; password: string }) =>
    http.post<any, LoginResp>('/auth/login', data),
  register: (data: { username: string; password: string }) =>
    http.post<any, LoginResp>('/auth/register', data),
  me: () => http.get<any, LoginResp>('/auth/me'),
  logout: () => http.post('/auth/logout')
}
