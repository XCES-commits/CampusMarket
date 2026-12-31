import { createRouter, createWebHistory } from 'vue-router'
import { isLoggedIn } from '../api/session'

import ProductList from '../views/ProductList.vue'
import LoginView from '../views/LoginView.vue'
import MyProductsView from '../views/MyProductsView.vue'
import MyOrdersView from '../views/MyOrdersView.vue'

/**
 * 路由（前端 Controller 的一部分）：路径 → 页面。
 *   /             → 重定向到 /products
 *   /products     → 商品市场（游客可看）
 *   /login        → 登录/注册
 *   /my-products  → 我的商品（需要登录，没登录跳 /login?redirect=...）
 *   /my-orders    → 我的订单（需要登录）
 */
const routes = [
  { path: '/', redirect: '/products' },
  { path: '/products', name: 'products', component: ProductList, meta: { title: '商品市场' } },
  { path: '/login', name: 'login', component: LoginView, meta: { title: '登录 / 注册', guestOnly: true } },
  { path: '/my-products', name: 'my-products', component: MyProductsView, meta: { title: '我的商品', requiresAuth: true } },
  { path: '/my-orders', name: 'my-orders', component: MyOrdersView, meta: { title: '我的订单', requiresAuth: true } },
  { path: '/:pathMatch(.*)*', redirect: '/products' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to) => {
  document.title = `${to.meta.title || '校园二手交易平台'} · Campus Market`
  if (to.meta.requiresAuth && !isLoggedIn.value) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.guestOnly && isLoggedIn.value) {
    return { path: '/products' }
  }
  return true
})

export default router
