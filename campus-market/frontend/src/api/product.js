import http from './http'
import { mockCategories, mockListProducts, mockGetProduct } from '../mock/products'

/**
 * 商品 API：与后端 /api/products 一一对应。
 * 页面只调用这些有名字的函数，不在组件里到处写 URL。
 *
 * 骨架阶段可切换 mock：frontend/.env.local 里写 VITE_USE_MOCK=true 时，
 * 列表 / 详情 / 分类 读 src/mock/products.js 的内存数据，不发网络请求；
 * 默认（未配置或 false）全部走真实 axios 接口。
 */
const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true'

function mockOnly(feature) {
  return Promise.reject(new Error(`当前是前端 mock 模式（VITE_USE_MOCK=true），${feature}需要连接真实后端`))
}

/** 分页 + 条件查询：{ page, size, keyword, category, categoryId, status, sellerId } */
export function listProducts(params) {
  if (USE_MOCK) return Promise.resolve(mockListProducts(params))
  return http.get('/products', { params })
}

/** 我的商品（需要登录；sellerId 由后端从 token 取） */
export function listMyProducts(params) {
  if (USE_MOCK) return mockOnly('“我的商品”')
  return http.get('/products/mine', { params })
}

/** 商品详情 */
export function getProduct(id) {
  if (USE_MOCK) {
    try {
      return Promise.resolve(mockGetProduct(id))
    } catch (err) {
      return Promise.reject(err)
    }
  }
  return http.get(`/products/${id}`)
}

/** 发布商品（需要登录） */
export function createProduct(data) {
  if (USE_MOCK) return mockOnly('发布商品')
  return http.post('/products', data)
}

/** 修改商品（需要登录，且只能改自己的） */
export function updateProduct(id, data) {
  if (USE_MOCK) return mockOnly('修改商品')
  return http.put(`/products/${id}`, data)
}

/** 删除商品（逻辑删除，需要登录且只能删自己的） */
export function deleteProduct(id) {
  if (USE_MOCK) return mockOnly('删除商品')
  return http.delete(`/products/${id}`)
}

/** 卖家下架（只有在售 → 已下架） */
export function offShelfProduct(id) {
  if (USE_MOCK) return mockOnly('下架商品')
  return http.post(`/products/${id}/off-shelf`)
}

/** 可用分类列表 */
export function listCategories() {
  if (USE_MOCK) return Promise.resolve(mockCategories.map((c) => ({ ...c })))
  return http.get('/categories')
}
