// 前端 mock 数据（骨架阶段用）：与 A 的 seed_v2.sql 种子对齐（5 分类 / 12 商品 / 四态状态）。
// 字段名与后端 Product JSON 完全对齐：id, title, categoryId, categoryName, price,
// conditionLabel, status, description, sellerId, sellerNickname, createdAt, updatedAt。
//
// 用法：在 frontend 目录新建 .env.local 并写 VITE_USE_MOCK=true，npm run dev 后
// 商品列表 / 详情 / 分类 直接读这里的内存数组（不发网络请求）；
// 写操作（发布/编辑/删除/下单/AI）会提示“需要连接真实后端”。
// 默认不开启：VITE_USE_MOCK 不写或写 false 时，所有接口走真实 axios 请求。
export const mockCategories = [
  { id: 1, name: '数码', sortOrder: 1, enabled: 1 },
  { id: 2, name: '图书', sortOrder: 2, enabled: 1 },
  { id: 3, name: '生活用品', sortOrder: 3, enabled: 1 },
  { id: 4, name: '运动户外', sortOrder: 4, enabled: 1 },
  { id: 5, name: '乐器文创', sortOrder: 5, enabled: 1 }
]

const CATEGORY_NAME = { 1: '数码', 2: '图书', 3: '生活用品', 4: '运动户外', 5: '乐器文创' }

// [id, title, categoryId, price, conditionLabel, status, description, createdAt]
const RAW = [
  [1, '降噪蓝牙耳机', 1, 199, '九成新', '已锁定', '主动降噪，续航约 20 小时，附原装充电线与收纳盒，宿舍自用出售。', '2026-09-02 10:15:00'],
  [2, '机械键盘 87 键', 1, 129, '八成新', '在售', '红轴手感，键帽无打油，支持三模连接，适合编程与游戏。', '2026-09-05 14:20:00'],
  [3, 'iPad 9 代 64G', 1, 1350, '九成新', '在售', '银色 Wi-Fi 版，带保护壳与钢化膜，电池健康良好，无磕碰。', '2026-09-08 09:30:00'],
  [4, 'Wacom 数位板 CTL-4100', 1, 260, '八成新', '已下架', '绘画课使用，压感正常，附笔与备用笔尖，因升级设备暂不出售。', '2026-09-10 16:40:00'],
  [5, '高等数学（第七版）', 2, 25, '九成新', '已售出', '上册，书页干净无涂画，适合大一新生预习或复习。', '2026-09-12 08:50:00'],
  [6, 'Java 核心技术卷 I', 2, 38, '八成新', '在售', '基础篇，少量铅笔标注，配套源码可一并赠送。', '2026-09-14 19:05:00'],
  [7, '考研英语真题汇编', 2, 32, '七成新', '在售', '近十年真题，含解析册，适合备考同学。', '2026-09-16 13:10:00'],
  [8, '大学英语四级词汇', 2, 18, '九成新', '在售', '便携版，封面轻微磨损，内页整洁。', '2026-09-18 20:25:00'],
  [9, '折叠收纳箱 3 个', 3, 35, '九成新', '在售', '可叠放，适合宿舍整理衣物与书本，搬家清仓。', '2026-09-21 11:35:00'],
  [10, '不锈钢保温杯', 3, 28, '全新', '在售', '500ml，未拆封，校园活动奖品多余转出。', '2026-09-23 15:45:00'],
  [11, '宿舍护眼小台灯', 3, 22, '八成新', '在售', '三档调光，USB 供电，灯臂可调节，功能完好。', '2026-09-25 17:20:00'],
  [12, '篮球（斯伯丁）', 4, 85, '八成新', '在售', '室外场地使用过，气足纹路清晰，附打气筒。', '2026-09-28 18:00:00']
]

const MOCK_PRODUCTS = RAW.map(([id, title, categoryId, price, conditionLabel, status, description, createdAt]) => ({
  id,
  title,
  categoryId,
  categoryName: CATEGORY_NAME[categoryId],
  price,
  conditionLabel,
  status,
  description,
  sellerId: 1,
  sellerNickname: '校园卖家小林',
  createdAt,
  updatedAt: createdAt
}))

export function mockListProducts({ page = 1, size = 5, keyword, category, categoryId, status, sellerId } = {}) {
  let list = MOCK_PRODUCTS.slice()
  if (keyword) {
    const k = String(keyword).trim().toLowerCase()
    list = list.filter((p) => p.title.toLowerCase().includes(k) || (p.description || '').toLowerCase().includes(k))
  }
  if (category) {
    const hit = mockCategories.find((c) => c.name === String(category).trim())
    list = list.filter((p) => p.categoryId === (hit ? hit.id : -1))
  }
  if (categoryId) list = list.filter((p) => p.categoryId === Number(categoryId))
  if (status) list = list.filter((p) => p.status === String(status).trim())
  if (sellerId) list = list.filter((p) => p.sellerId === Number(sellerId))

  // 与后端一致：created_at DESC, id DESC
  list.sort((a, b) => (a.createdAt < b.createdAt ? 1 : a.createdAt > b.createdAt ? -1 : b.id - a.id))
  const p = Math.max(1, Number(page) || 1)
  const s = Math.max(1, Math.min(100, Number(size) || 5))
  const total = list.length
  return {
    records: list.slice((p - 1) * s, p * s),
    total,
    page: p,
    size: s,
    pages: Math.ceil(total / s)
  }
}

export function mockGetProduct(id) {
  const found = MOCK_PRODUCTS.find((p) => p.id === Number(id))
  if (!found) {
    const err = new Error('商品不存在')
    err.code = 404
    throw err
  }
  return { ...found }
}
