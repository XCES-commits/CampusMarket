import http from './http'

/**
 * 订单 API：与 C 后端 /api/orders 一一对应（冻结契约第三节，全部需要登录）
 * 后端从 token 解析当前用户，前端绝不传 buyerId / sellerId。
 */

/** 买家下单：{ productId, remark? }；重复下单 / 商品非在售 → code=409 */
export function createOrder(data) {
  return http.post('/orders', data)
}

/**
 * 我的订单：GET /api/orders/mine?status=
 * 契约只约定了 status；额外带上 role 是为了兼容“按角色过滤”的实现，
 * 页面里还会用订单的 buyerId / sellerId 与当前用户比对做二次分组（见 MyOrdersView.roleOf）。
 */
export function listMyOrders(params) {
  return http.get('/orders/mine', { params })
}

/** 订单详情（只有买卖双方能看，他人 403） */
export function getOrder(id) {
  return http.get(`/orders/${id}`)
}

/** 买家取消（仅待确认；商品回在售） */
export function cancelOrder(id) {
  return http.post(`/orders/${id}/cancel`)
}

/** 卖家拒绝（仅待确认；商品回在售） */
export function rejectOrder(id) {
  return http.post(`/orders/${id}/reject`)
}

/** 卖家确认（仅待确认；商品保持已锁定） */
export function confirmOrder(id) {
  return http.post(`/orders/${id}/confirm`)
}

/** 买家确认完成（仅已确认；商品变已售出） */
export function completeOrder(id) {
  return http.post(`/orders/${id}/complete`)
}
