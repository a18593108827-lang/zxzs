import http from './http'

export const adminApi = {
  users: (params: { keyword?: string; page: number; size: number }) =>
    http.get<any, { total: number; records: any[] }>('/admin/users', { params }),
  updateUser: (id: number, data: { status?: number; role?: string }) =>
    http.put(`/admin/users/${id}`, data),
  resetPwd: (id: number, pwd: string) =>
    http.post(`/admin/users/${id}/reset-pwd`, { pwd }),

  orders: (params: { status?: string; page: number; size: number }) =>
    http.get<any, { total: number; records: any[] }>('/admin/orders', { params }),

  stats: () =>
    http.get<any, {
      userCount: number
      todayOrders: number
      todayRevenueFen: number
      todayChatCount: number
      kbDatasetCount: number
      kbFileCount: number
    }>('/admin/stats'),

  quotaOverview: (params: { page: number; size: number; ymd?: string }) =>
    http.get<any, { total: number; records: any[] }>('/admin/quota', { params }),

  kbOverview: (params: { page: number; size: number }) =>
    http.get<any, { total: number; records: any[] }>('/admin/kb', { params })
}
