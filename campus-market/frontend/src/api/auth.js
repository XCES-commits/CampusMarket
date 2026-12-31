import http from './http'

/**
 * 认证接口（与 A 的后端 AuthController 对齐，见冻结契约第三节）
 *   POST /api/auth/login    → Result<{ token, user: { id, username, nickname } }>
 *   POST /api/auth/register → Result<{ id, username, nickname }>（注意：注册只返回用户，不发 token）
 *
 * 注册后由 LoginView 紧接着调用一次 login() 拿到 token，实现「注册即登录」。
 * 后端没有 /api/auth/me：登录态里的 user 来自登录响应，token 失效由 401 统一处理。
 */

/** 登录：成功返回 { token, user } */
export function login(payload) {
  return http.post('/auth/login', payload)
}

/** 注册：成功返回 { id, username, nickname }，不含 token */
export function register(payload) {
  return http.post('/auth/register', payload)
}
