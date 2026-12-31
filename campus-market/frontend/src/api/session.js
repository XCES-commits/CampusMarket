import { computed, ref } from 'vue'

/**
 * 登录态（Model 层）：token 与最小用户信息。
 * 存在 localStorage，刷新页面后仍保持登录；退出登录 = 清空这里。
 * 注意：不在任何地方 console.log(token)，也不把密码存到前端。
 */
const TOKEN_KEY = 'campus_market_token'
const USER_KEY = 'campus_market_user'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

const tokenRef = ref(localStorage.getItem(TOKEN_KEY) || '')
const userRef = ref(readUser())

export function getToken() {
  return tokenRef.value
}

export function setSession(token, user) {
  tokenRef.value = token || ''
  userRef.value = user || null
  if (token) localStorage.setItem(TOKEN_KEY, token)
  if (user) localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function updateUser(user) {
  userRef.value = user || null
  if (user) localStorage.setItem(USER_KEY, JSON.stringify(user))
}

export function clearSession() {
  tokenRef.value = ''
  userRef.value = null
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export const isLoggedIn = computed(() => !!tokenRef.value)
export const currentUser = computed(() => userRef.value)
