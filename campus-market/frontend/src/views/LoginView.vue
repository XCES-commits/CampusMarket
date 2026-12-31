<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, Avatar } from '@element-plus/icons-vue'
import { login, register } from '../api/auth'
import { setSession } from '../api/session'

/**
 * 登录 / 注册页（交易闭环 4.1，对接 A 的 JWT 登录接口）。
 *
 * 在整条链的位置：
 *   本页表单 → api/auth.js 的 login()/register()
 *   → Vite 代理 /api → 后端 AuthController → AuthServiceImpl（BCrypt 校验 + 签发 JWT）
 *   → 登录返回 { token, user: { id, username, nickname } }
 *   → setSession() 写入 localStorage → 跳回 redirect 或 /products
 *
 * 注意：后端 /api/auth/register 只返回用户信息、不返回 token，
 * 所以注册成功后这里自动再用同一账号调用一次 login()，拿到 token 才算“注册并登录”。
 *
 * 登录态存哪：src/api/session.js（token + user 两个 localStorage key），
 * 之后每个请求由 http.js 的请求拦截器自动加 Authorization: Bearer <token>。
 */
const route = useRoute()
const router = useRouter()

// 当前页签：'login' 登录 | 'register' 注册
const mode = ref('login')
const loading = ref(false)

const loginFormRef = ref()
const registerFormRef = ref()

const loginForm = reactive({ username: '', password: '' })
const registerForm = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: ''
})

const USERNAME_RE = /^[A-Za-z0-9_]{3,50}$/

function validateUsername(rule, value, callback) {
  const v = (value || '').trim()
  if (!v) callback(new Error('请输入用户名'))
  else if (!USERNAME_RE.test(v)) callback(new Error('用户名为 3-50 位字母、数字或下划线'))
  else callback()
}

function validatePassword(rule, value, callback) {
  if (!value) callback(new Error('请输入密码'))
  else if (value.length < 6 || value.length > 64) callback(new Error('密码长度为 6-64 位'))
  else callback()
}

function validateConfirm(rule, value, callback) {
  if (!value) callback(new Error('请再次输入密码'))
  else if (value !== registerForm.password) callback(new Error('两次输入的密码不一致'))
  else callback()
}

const loginRules = {
  username: [{ validator: validateUsername, trigger: 'blur' }],
  password: [{ validator: validatePassword, trigger: 'blur' }]
}

const registerRules = {
  username: [{ validator: validateUsername, trigger: 'blur' }],
  nickname: [{ max: 50, message: '昵称不能超过 50 个字符', trigger: 'blur' }],
  password: [{ validator: validatePassword, trigger: 'blur' }],
  confirmPassword: [{ validator: validateConfirm, trigger: 'blur' }]
}

// 登录后跳回哪：优先 route.query.redirect，只允许站内相对路径（防止开放重定向）
const redirectTarget = computed(() => {
  const r = route.query.redirect
  if (typeof r === 'string' && r.startsWith('/') && !r.startsWith('//') && !r.startsWith('/login')) {
    return r
  }
  return '/products'
})

function switchMode(next) {
  if (loading.value) return
  mode.value = next
  // 切换页签时清掉上一个表单的校验红字，输入内容保留
  loginFormRef.value?.clearValidate()
  registerFormRef.value?.clearValidate()
}

async function handleLogin() {
  if (loading.value) return
  try {
    await loginFormRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    const data = await login({
      username: loginForm.username.trim(),
      password: loginForm.password
    })
    setSession(data.token, data.user)
    ElMessage.success(`欢迎回来，${data.user?.nickname || data.user?.username || ''}`)
    router.replace(redirectTarget.value)
  } catch (err) {
    ElMessage.error(err.message || '登录失败，请检查账号或密码')
  } finally {
    loading.value = false
  }
}

async function handleRegister() {
  if (loading.value) return
  try {
    await registerFormRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    const username = registerForm.username.trim()
    const password = registerForm.password
    // 第一步：注册（后端返回 { id, username, nickname }，不含 token）
    await register({
      username,
      password,
      nickname: registerForm.nickname.trim() || undefined
    })
    // 第二步：拿刚注册的账号自动登录，后端签发 JWT 并返回 { token, user }
    try {
      const data = await login({ username, password })
      setSession(data.token, data.user)
      ElMessage.success('注册成功，已自动登录')
      router.replace(redirectTarget.value)
    } catch (loginErr) {
      // 注册已成功但自动登录失败（极少见，例如后端瞬时异常）：回到登录页签，用户名已填好
      registerForm.password = ''
      registerForm.confirmPassword = ''
      loginForm.username = username
      loginForm.password = ''
      mode.value = 'login'
      ElMessage.warning(`注册成功，请手动登录（${loginErr.message || '自动登录失败'}）`)
    }
  } catch (err) {
    ElMessage.error(err.message || '注册失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="page login-page">
    <div class="auth-card">
      <!-- 左侧：品牌区 -->
      <aside class="auth-side">
        <span class="side-blob sb1" aria-hidden="true"></span>
        <span class="side-blob sb2" aria-hidden="true"></span>
        <div class="logo">校</div>
        <h1>校园集市</h1>
        <p class="slogan">CAMPUS MARKET · 校园二手交易平台</p>
        <ul class="points">
          <li><i>1</i><span>闲置好物，校内面交更放心</span></li>
          <li><i>2</i><span>下单 → 确认 → 完成，三步交易闭环</span></li>
          <li><i>3</i><span>AI 助手帮你生成商品描述草稿</span></li>
        </ul>
        <div class="side-art" aria-hidden="true">
          <span class="sa sa1"><img src="/icons/icon-books.png" alt="" /></span>
          <span class="sa sa2"><img src="/icons/icon-headphones.png" alt="" /></span>
        </div>
      </aside>

      <!-- 右侧：表单区 -->
      <section class="auth-main">
        <div class="auth-eyebrow">MEMBER ACCESS · 会员登录</div>
        <div class="tabs" role="tablist">
          <button
            type="button"
            role="tab"
            class="tab"
            :class="{ active: mode === 'login' }"
            :aria-selected="mode === 'login'"
            @click="switchMode('login')"
          >
            登录
          </button>
          <button
            type="button"
            role="tab"
            class="tab"
            :class="{ active: mode === 'register' }"
            :aria-selected="mode === 'register'"
            @click="switchMode('register')"
          >
            注册
          </button>
        </div>

        <!-- 登录表单：v-show 切换而不是销毁重建，输入内容切回来还在 -->
        <el-form
          v-show="mode === 'login'"
          ref="loginFormRef"
          :model="loginForm"
          :rules="loginRules"
          label-position="top"
          size="large"
          status-icon
          @submit.prevent="handleLogin"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="loginForm.username"
              :prefix-icon="User"
              placeholder="请输入用户名"
              maxlength="50"
              autocomplete="username"
              clearable
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="loginForm.password"
              :prefix-icon="Lock"
              type="password"
              placeholder="请输入密码"
              maxlength="64"
              show-password
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            class="submit-btn"
            :loading="loading"
            native-type="submit"
            @click="handleLogin"
          >
            登录
          </el-button>
          <p class="switch-tip">
            还没有账号？
            <el-button link type="primary" @click="switchMode('register')">立即注册</el-button>
          </p>
        </el-form>

        <!-- 注册表单 -->
        <el-form
          v-show="mode === 'register'"
          ref="registerFormRef"
          :model="registerForm"
          :rules="registerRules"
          label-position="top"
          size="large"
          status-icon
          @submit.prevent="handleRegister"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="registerForm.username"
              :prefix-icon="User"
              placeholder="3-50 位字母、数字或下划线"
              maxlength="50"
              autocomplete="username"
              clearable
            />
          </el-form-item>
          <el-form-item label="昵称（选填）" prop="nickname">
            <el-input
              v-model="registerForm.nickname"
              :prefix-icon="Avatar"
              placeholder="展示给其他同学的名字，不填则用用户名"
              maxlength="50"
              clearable
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="registerForm.password"
              :prefix-icon="Lock"
              type="password"
              placeholder="6-64 位"
              maxlength="64"
              show-password
              autocomplete="new-password"
            />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input
              v-model="registerForm.confirmPassword"
              :prefix-icon="Lock"
              type="password"
              placeholder="再输入一次密码"
              maxlength="64"
              show-password
              autocomplete="new-password"
              @keyup.enter="handleRegister"
            />
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            class="submit-btn"
            :loading="loading"
            native-type="submit"
            @click="handleRegister"
          >
            注册并登录
          </el-button>
          <p class="switch-tip">
            已有账号？
            <el-button link type="primary" @click="switchMode('login')">返回登录</el-button>
          </p>
        </el-form>
      </section>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  justify-content: center;
  padding-top: 34px;
}

.auth-card {
  width: min(920px, 100%);
  display: grid;
  grid-template-columns: 0.95fr 1.05fr;
  border-radius: 34px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 30px 70px rgba(23, 54, 44, 0.16);
}

/* 左栏：薄荷绿渐变 + 白色柔光圆 + 漂浮 3D 小贴纸 */
.auth-side {
  position: relative;
  padding: 44px 38px;
  color: #fff;
  background: linear-gradient(160deg, #6ac482 0%, #3f9d5c 52%, #2c8148 100%);
  display: flex;
  flex-direction: column;
  justify-content: center;
  overflow: hidden;
}

.side-blob {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.12);
  pointer-events: none;
}

.side-blob.sb1 {
  width: 240px;
  height: 240px;
  top: -90px;
  right: -70px;
}

.side-blob.sb2 {
  width: 160px;
  height: 160px;
  bottom: -70px;
  left: -50px;
  background: rgba(255, 210, 87, 0.22);
}

.auth-side > *:not(.side-blob):not(.side-art) {
  position: relative;
  z-index: 1;
}

.logo {
  width: 56px;
  height: 56px;
  border-radius: 18px;
  background: var(--butter);
  color: var(--ink);
  font-weight: 800;
  font-size: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 20px;
  box-shadow: 0 10px 20px rgba(10, 70, 52, 0.25);
}

.auth-side h1 {
  margin: 0 0 6px;
  font-size: 32px;
  font-weight: 800;
  letter-spacing: 1px;
}

.slogan {
  margin: 0 0 26px;
  color: rgba(255, 255, 255, 0.82);
  font-size: 11.5px;
  font-weight: 600;
  letter-spacing: 1.4px;
}

.points {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
  font-size: 13.5px;
}

.points li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  line-height: 1.55;
  color: rgba(255, 255, 255, 0.94);
}

.points li i {
  flex-shrink: 0;
  width: 20px;
  height: 20px;
  margin-top: 1px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.22);
  color: #fff;
  font-style: normal;
  font-size: 11px;
  font-weight: 800;
  display: grid;
  place-items: center;
}

.side-art {
  position: absolute;
  right: 24px;
  top: 34px;
  display: flex;
  align-items: flex-start;
  gap: 8px;
  z-index: 1;
}

.side-art .sa {
  display: grid;
  place-items: center;
  background: #fff;
  border-radius: 18px;
  box-shadow: 0 12px 24px rgba(8, 70, 52, 0.22);
}

.side-art .sa1 {
  width: 54px;
  height: 54px;
  transform: rotate(-8deg);
}

.side-art .sa2 {
  width: 64px;
  height: 64px;
  border-radius: 20px;
  transform: rotate(7deg) translateY(14px);
}

.side-art img {
  width: 78%;
  height: auto;
  mix-blend-mode: multiply;
}

.auth-main {
  padding: 38px 44px 32px;
}

.auth-eyebrow {
  display: inline-flex;
  align-items: center;
  margin-bottom: 16px;
  padding: 4px 12px;
  border-radius: var(--r-pill);
  background: var(--mint-soft);
  color: var(--mint-deep);
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 1.4px;
}

/* 胶囊分段页签 */
.tabs {
  display: flex;
  gap: 6px;
  margin-bottom: 22px;
  padding: 5px;
  border-radius: var(--r-pill);
  background: #f2f7f0;
}

.tab {
  flex: 1;
  border: none;
  background: transparent;
  padding: 10px 0;
  border-radius: var(--r-pill);
  font-size: 15px;
  font-weight: 700;
  color: #6d857c;
  cursor: pointer;
  transition: all 0.18s ease;
}

.tab.active {
  background: #fff;
  color: var(--mint-deep);
  box-shadow: 0 6px 14px rgba(23, 54, 44, 0.1);
}

.submit-btn {
  width: 100%;
  height: 46px;
  margin-top: 6px;
  font-weight: 800;
  font-size: 15px;
  letter-spacing: 2px;
  box-shadow: 0 10px 22px rgba(23, 184, 132, 0.3);
}

.switch-tip {
  margin: 14px 0 0;
  text-align: center;
  font-size: 13px;
  color: var(--muted);
}

.switch-tip .el-button {
  padding: 0 2px;
  vertical-align: baseline;
  font-weight: 700;
}

@media (max-width: 760px) {
  .login-page {
    padding-top: 14px;
  }

  .auth-card {
    grid-template-columns: 1fr;
    border-radius: 28px;
  }

  .auth-side {
    padding: 26px 24px;
  }

  .points,
  .side-art {
    display: none;
  }

  .auth-side h1 {
    font-size: 24px;
  }

  .slogan {
    margin-bottom: 0;
  }

  .auth-main {
    padding: 24px 22px 24px;
  }
}
</style>
