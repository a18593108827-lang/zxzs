import http from './http'

export interface Plan {
  id: number
  name: string
  priceFen: number
  dailyQuota: number
}
export interface Order {
  id: number
  userId: number
  planId: number
  channel: 'alipay' | 'wechat'
  amountFen: number
  status: 'pending' | 'paid' | 'cancelled' | 'refunded'
  outTradeNo: string
  qrCode?: string
  createdAt: string
  paidAt?: string
}

export const payApi = {
  plans: () => http.get<any, Plan[]>('/pay/plans'),
  createOrder: (data: { planId: number; channel: 'alipay' | 'wechat' }) =>
    http.post<any, Order>('/pay/orders', data),
  queryOrder: (outTradeNo: string) =>
    http.get<any, Order>(`/pay/orders/${outTradeNo}`),
  myOrders: () => http.get<any, Order[]>('/pay/orders/mine'),
  myQuota: () =>
    http.get<any, { ymd: string; total: number; used: number; remain: number }>(
      '/pay/quota/today'
    )
}
