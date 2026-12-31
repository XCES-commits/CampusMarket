/**
 * 时间展示格式化（纯展示用，不改数据）：
 * 后端 LocalDateTime 默认按 ISO 输出 "2026-09-28T18:00:00"，页面上展示成 "2026-09-28 18:00:00" 更顺眼；
 * 若后端已返回 "2026-09-28 18:00:00" 或带毫秒/时区，也统一截到秒。
 */
export function formatTime(value) {
  if (!value) return '—'
  const s = String(value).replace('T', ' ').replace(/\.\d+$/, '').replace(/Z$/, '')
  return s.length > 19 ? s.slice(0, 19) : s
}
