import axios from 'axios'
import { ElMessage } from 'element-plus'

const request = axios.create({
  // 默认同源 /api（开发由 Vite 代理、生产由 Nginx 反代到网关）；可用 VITE_API_BASE 指向独立网关地址
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 15000,
})

request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

function isLoginRequest(config) {
  return !!config?.url && config.url.includes('/auth/login')
}

function extractMessage(error, fallback) {
  const data = error?.response?.data
  if (data && typeof data === 'object') {
    if (data.message) return data.message
    if (data.msg) return data.msg
  }
  return fallback
}

request.interceptors.response.use(
  (response) => {
    const data = response.data
    if (data && data.code && data.code !== 200) {
      ElMessage.error(data.message || '请求失败')
      return Promise.reject(new Error(data.message || '请求失败'))
    }
    return data
  },
  (error) => {
    const status = error?.response?.status
    const message = extractMessage(error, error.message || '网络错误')

    // 登录接口的 401 表示"用户名或密码错误"，交给登录页处理，不要触发全局登出跳转
    if (status === 401 && !isLoginRequest(error.config)) {
      localStorage.removeItem('token')
      localStorage.removeItem('userInfo')
      ElMessage.error('登录已过期，请重新登录')
      setTimeout(() => {
        window.location.href = '/login'
      }, 800)
      return Promise.reject(error)
    }

    if (!error?.response) {
      ElMessage.error('网络异常，请检查网络或稍后重试')
      return Promise.reject(error)
    }

    // 登录请求的错误提示统一由登录页展示，避免重复弹窗
    if (!isLoginRequest(error.config)) {
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export default request
