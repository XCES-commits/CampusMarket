import http from './http'

/**
 * AI 发布助手：只生成“描述 + 标签”建议，不保存商品。
 * 返回 { description, tags, degraded, reason }
 *   degraded=false → 模型正常返回
 *   degraded=true  → 已使用离线模板，reason 说明原因（AI_TIMEOUT / AI_DISABLED / AI_INVALID_RESPONSE ...）
 */
export function publishAssist(payload) {
  return http.post('/ai/publish-assist', payload)
}
