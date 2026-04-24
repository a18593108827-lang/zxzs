import axios, { type AxiosInstance } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useAuthStore } from '@/stores/auth'

const http: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE,
  timeout: 30000
})

http.interceptors.request.use((cfg) => {
  const auth = useAuthStore()
  if (auth.token) cfg.headers['Authorization'] = `Bearer ${auth.token}`
  return cfg
})

http.interceptors.response.use(
  (res) => {
    const data = res.data
    if (data && typeof data === 'object' && 'code' in data) {
      if (data.code === 0 || data.code === 200) return data.data
      if (data.code === 401) {
        useAuthStore().logout()
        router.push('/login')
      }
      ElMessage.error(data.message || data.msg || '请求失败')
      return Promise.reject(data)
    }
    return data
  },
  (err) => {
    if (err?.response?.status === 401) {
      useAuthStore().logout()
      router.push('/login')
    }
    ElMessage.error(err?.response?.data?.message || err?.response?.data?.msg || err.message || '网络错误')
    return Promise.reject(err)
  }
)

export default http
