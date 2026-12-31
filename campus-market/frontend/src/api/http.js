import axios from 'axios'
import { getToken, clearSession } from './session'

/**
 * Axios 实例：所有接口请求的统一出口。
 *   - baseURL='/api'：浏览器只请求 5173，由 Vite 代理转发到后端 8080（开发环境无跨域问题）
 *   - 请求拦截器：自动带上 Authorization: Bearer <token>
 *   - 响应拦截器：后端统一返回 { code, message, data }
 *       code === 200 → 直接拆出 data 返回给业务代码
 *       code !== 200 → 抛出 Error(message)，页面 catch 后用 ElMessage 提示
 *       code === 401 → 清掉失效登录态并跳转登录页
 */
const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

function redirectToLogin() {
  clearSession()
  const { pathname, search } = window.location
  if (pathname !== '/login') {
    window.location.assign('/login?redirect=' + encodeURIComponent(pathname + search))
  }
}

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (!body || typeof body.code === 'undefined') {
      return Promise.reject(new Error('服务端返回格式不正确'))
    }
    if (body.code === 200) {
      return body.data
    }
    const err = new Error(body.message || '请求失败')
    err.code = body.code
    if (body.code === 401) {
      redirectToLogin()
    }
    return Promise.reject(err)
  },
  (error) => {
    let message = '网络异常：请确认后端服务已启动（默认 http://127.0.0.1:8080）'
    if (error.code === 'ECONNABORTED') {
      message = '请求超时，请稍后重试'
    } else if (error.response) {
      // 非 2xx（如后端未启动时代理返回 500、或网关错误）：优先用后端返回的 message
      const data = error.response.data
      message = (data && typeof data === 'object' && data.message)
        ? data.message
        : `请求失败（HTTP ${error.response.status}）`
    }
    const err = new Error(message)
    err.code = 'NETWORK'
    return Promise.reject(err)
  }
)

export default http
