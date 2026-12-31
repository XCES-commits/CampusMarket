<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, SwitchButton, ArrowDown } from '@element-plus/icons-vue'
import { isLoggedIn, currentUser, clearSession } from './api/session'

/**
 * 全局外壳：顶栏（品牌 + 导航 + 搜索 + 用户区） + <router-view /> + 页脚。
 * 顶栏搜索框：输入关键词回车 → 跳到 /products?keyword=xxx，
 * ProductList 监听 route.query.keyword 并自动按关键词重新查询。
 */
const route = useRoute()
const router = useRouter()

const navItems = [
  { path: '/products', label: '首页' },
  { path: '/my-products', label: '我的闲置' },
  { path: '/my-orders', label: '我的订单' }
]

const kw = ref(route.query.keyword ? String(route.query.keyword) : '')
watch(
  () => route.query.keyword,
  (v) => {
    kw.value = v ? String(v) : ''
  }
)

function submitSearch() {
  const k = kw.value.trim()
  router.push({ path: '/products', query: k ? { keyword: k } : {} })
}

const avatarText = computed(() => {
  const name = currentUser.value?.nickname || currentUser.value?.username || '?'
  return name.slice(0, 1).toUpperCase()
})

const displayName = computed(() => currentUser.value?.nickname || currentUser.value?.username || '')

function isActive(path) {
  return route.path === path
}

// 未登录时点“登录 / 注册”：如果不是在公开的商品市场（或已在登录页），带上当前路径，登录后原路返回
const loginLink = computed(() => {
  if (route.path === '/login') return { path: '/login' }
  if (route.path === '/products' && !route.query.redirect) return { path: '/login' }
  return { path: '/login', query: { redirect: route.fullPath } }
})

function handleCommand(command) {
  if (command === 'logout') {
    clearSession()
    ElMessage.success('已退出登录')
    router.push('/products')
  }
}
</script>

<template>
  <div class="app-shell">
    <!-- 顶栏：白底，左侧品牌 + 导航，右侧搜索框 + 用户区 -->
    <header class="topbar">
      <div class="topbar-inner">
        <router-link to="/products" class="brand">
          <span class="brand-mark" aria-hidden="true">
            <svg viewBox="0 0 24 24" width="24" height="24" fill="none">
              <path d="M5 14c0-5 4-9 12-9 0 8-4 12-9 12-1.6 0-3-.9-3-3Z" fill="#fff" />
              <path d="M5 19c2.5-4 6-6.5 10-8" stroke="#4caf6a" stroke-width="1.8" stroke-linecap="round" />
            </svg>
          </span>
          <span class="brand-text">
            <strong>校园二手</strong>
            <small>CAMPUS MARKET</small>
          </span>
        </router-link>

        <nav class="nav" aria-label="主导航">
          <router-link
            v-for="item in navItems"
            :key="item.path"
            :to="item.path"
            class="nav-link"
            :class="{ active: isActive(item.path) }"
          >
            {{ item.label }}
          </router-link>
          <router-link :to="{ path: '/products', query: { publish: '1' } }" class="nav-link nav-publish">
            发布闲置
          </router-link>
        </nav>

        <div class="top-search">
          <el-icon class="top-search-ic"><Search /></el-icon>
          <input
            v-model="kw"
            type="text"
            maxlength="50"
            placeholder="搜索物品或卖家…"
            aria-label="搜索物品"
            @keyup.enter="submitSearch"
          />
          <button type="button" class="top-search-btn" aria-label="搜索" @click="submitSearch">
            <el-icon><Search /></el-icon>
          </button>
        </div>

        <div class="user-area">
          <template v-if="isLoggedIn">
            <el-dropdown trigger="click" @command="handleCommand">
              <span class="user-chip">
                <span class="avatar">{{ avatarText }}</span>
                <span class="user-name">{{ displayName }}</span>
                <el-icon class="user-caret"><ArrowDown /></el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item disabled>账号：{{ currentUser?.username }}</el-dropdown-item>
                  <el-dropdown-item divided command="logout">
                    <el-icon><SwitchButton /></el-icon> 退出登录
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <router-link v-if="route.path !== '/login'" :to="loginLink" class="login-cta">登录 / 注册</router-link>
          </template>
        </div>
      </div>
    </header>

    <!-- 页面出口：/products、/login、/my-products、/my-orders 在这里渲染 -->
    <main class="main">
      <router-view />
    </main>

    <footer class="footer">
      <span class="footer-brand"><i></i>校园二手交易平台 · 让闲置继续发光</span>
      <span class="footer-meta">© 2026 校园二手 · 让每一份闲置都有新价值 · SpringBoot / MyBatis-Plus / Vue 3</span>
    </footer>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(14px);
  border-bottom: 1px solid rgba(230, 238, 228, 0.9);
}

.topbar-inner {
  max-width: 1280px;
  margin: 0 auto;
  padding: 0 20px;
  height: 66px;
  display: flex;
  align-items: center;
  gap: 22px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-shrink: 0;
}

/* 叶绿色圆角 App 图标：白色叶片 */
.brand-mark {
  width: 36px;
  height: 36px;
  border-radius: 12px;
  background: linear-gradient(140deg, #62c17c 0%, #3f9d5c 100%);
  display: grid;
  place-items: center;
  box-shadow: 0 6px 14px rgba(63, 157, 92, 0.28);
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.1;
}

.brand-text strong {
  font-size: 19px;
  font-weight: 800;
  letter-spacing: 0.6px;
  color: var(--ink);
}

.brand-text small {
  font-size: 8.5px;
  letter-spacing: 1.8px;
  color: var(--muted);
  margin-top: 4px;
  font-weight: 700;
}

.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
  min-width: 0;
}

.nav-link {
  position: relative;
  padding: 10px 14px;
  font-size: 14px;
  font-weight: 600;
  color: #52665a;
  white-space: nowrap;
  border-radius: 10px;
  transition: color 0.15s ease, background-color 0.15s ease;
}

.nav-link:hover {
  color: var(--mint-deep);
  background: var(--mint-softer);
}

.nav-link.active {
  color: var(--mint-deep);
  font-weight: 800;
}

/* 选中项下方的绿色短横线（参考稿里的首页下划线） */
.nav-link.active::after {
  content: '';
  position: absolute;
  left: 14px;
  right: 14px;
  bottom: 2px;
  height: 3px;
  border-radius: 3px;
  background: var(--mint);
}

.nav-publish {
  color: var(--mint-strong);
}

/* 顶栏搜索框：灰底胶囊 + 右侧绿色搜索按钮 */
.top-search {
  display: flex;
  align-items: center;
  width: 250px;
  height: 40px;
  flex-shrink: 0;
  padding: 0 4px 0 12px;
  border-radius: 12px;
  background: #f2f5ef;
  border: 1px solid transparent;
  transition: border-color 0.15s ease, background-color 0.15s ease, box-shadow 0.15s ease;
}

.top-search:focus-within {
  background: #fff;
  border-color: var(--mint);
  box-shadow: 0 0 0 3px rgba(76, 175, 106, 0.14);
}

.top-search-ic {
  font-size: 16px;
  color: #8fa394;
  flex-shrink: 0;
}

.top-search input {
  flex: 1;
  min-width: 0;
  height: 100%;
  padding: 0 8px;
  border: none;
  outline: none;
  background: transparent;
  font-family: inherit;
  font-size: 13px;
  color: var(--ink);
}

.top-search input::placeholder {
  color: #9aada0;
}

.top-search-btn {
  width: 34px;
  height: 32px;
  flex-shrink: 0;
  border: none;
  border-radius: 9px;
  background: var(--mint);
  color: #fff;
  font-size: 15px;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: background-color 0.15s ease;
}

.top-search-btn:hover {
  background: var(--mint-strong);
}

.user-area {
  flex-shrink: 0;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 3px 10px 3px 3px;
  border-radius: var(--r-pill);
  color: var(--ink);
  cursor: pointer;
  outline: none;
  font-size: 13px;
  font-weight: 600;
  max-width: 190px;
  transition: background-color 0.15s ease;
}

.user-chip:hover {
  background: var(--mint-softer);
}

.avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(140deg, #d9f0df 0%, #b9e2c4 100%);
  color: var(--mint-deep);
  display: grid;
  place-items: center;
  font-weight: 800;
  font-size: 14px;
  flex-shrink: 0;
  border: 2px solid #fff;
  box-shadow: 0 0 0 1px var(--line);
}

.user-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-caret {
  font-size: 12px;
  color: #8fa394;
}

.login-cta {
  display: inline-flex;
  align-items: center;
  height: 38px;
  padding: 0 18px;
  border-radius: var(--r-pill);
  background: var(--mint);
  color: #fff;
  font-size: 13.5px;
  font-weight: 700;
  letter-spacing: 0.4px;
  box-shadow: 0 6px 16px rgba(76, 175, 106, 0.28);
  transition: transform 0.15s ease, box-shadow 0.15s ease, background-color 0.15s ease;
}

.login-cta:hover {
  background: var(--mint-strong);
  transform: translateY(-1px);
  box-shadow: 0 8px 20px rgba(76, 175, 106, 0.34);
}

.main {
  flex: 1;
}

.footer {
  padding: 22px 20px 28px;
  margin-top: 10px;
  border-top: 1px solid var(--line);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  color: var(--muted);
  font-size: 12px;
  text-align: center;
}

.footer-brand {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  font-weight: 700;
  color: #5c7566;
}

.footer-brand i {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: linear-gradient(140deg, #62c17c, #3f9d5c);
}

.footer-meta {
  font-size: 11px;
  letter-spacing: 0.4px;
  color: #9db0a3;
}

/* 窄屏：搜索框收进首页，导航换行横向滚动 */
@media (max-width: 1040px) {
  .top-search {
    width: 190px;
  }
}

@media (max-width: 900px) {
  .top-search {
    display: none;
  }
}

@media (max-width: 820px) {
  .topbar-inner {
    height: auto;
    flex-wrap: wrap;
    gap: 6px 12px;
    padding: 10px 14px;
  }

  .brand {
    flex: 1;
  }

  .nav {
    order: 3;
    flex-basis: 100%;
    overflow-x: auto;
    gap: 0;
    padding-bottom: 2px;
  }

  .nav-link {
    padding: 8px 12px;
    font-size: 13.5px;
  }

  .nav-link.active::after {
    left: 12px;
    right: 12px;
    bottom: 1px;
  }

  .brand-text small {
    display: none;
  }
}
</style>
