import axios from 'axios'
import { ElMessage } from 'element-plus'

// 本地开发用 /api（走 Vite 代理）；部署到 Vercel 时由 VITE_API_BASE_URL 指向后端域名
const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 10000
})

// 每次请求带上后端签发的会话 token，权限判断以 token 为准
request.interceptors.request.use(config => {
  const token = localStorage.getItem('authToken')
  if (token) config.headers['X-Auth-Token'] = token
  return config
})

request.interceptors.response.use(
  response => {
    const data = response.data
    // 会话失效：后端返回 code=401，清掉本地身份并回登录页
    if (data && data.code === 401) {
      localStorage.removeItem('authToken')
      localStorage.removeItem('userId')
      localStorage.removeItem('username')
      localStorage.removeItem('role')
      if (window.location.pathname !== '/login') window.location.href = '/login'
    }
    return data
  },
  error => {
    console.error('请求失败:', error)
    ElMessage.error('网络错误或服务器未响应')
    return Promise.reject(error)
  }
)

export default request
