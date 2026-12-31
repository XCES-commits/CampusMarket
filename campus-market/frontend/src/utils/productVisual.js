/**
 * 商品视觉（纯前端展示用）：
 * 后端 Product 没有图片字段，所以封面分两套：
 *   1) 种子里的 12 件商品：在 public/products/ 下配了对应的实拍风格封面（p01.webp ~ p12.webp），按商品 id 一一对应；
 *   2) 新发布的商品 / 没配图的商品：退回到「分类 3D 图标 + 马卡龙底色」的兜底封面（public/icons/*.png）。
 * 分类气泡、热门分类、商品卡片、详情弹窗共用这里的函数，保证颜色/图标一一对应。
 *
 * 用法：
 *   import { visualOf, coverOf } from '../utils/productVisual'
 *   visualOf(category 或 product) -> { key, name, icon: '/icons/xxx.png', tone: 'mint' }
 *   coverOf(product) -> '/products/p01.webp' 或 null（null 表示用兜底图标封面）
 */
const CATEGORY_VISUALS = {
  1: { key: 'digital', name: '数码', icon: '/icons/icon-headphones.png', tone: 'mint' },
  2: { key: 'books', name: '图书', icon: '/icons/icon-books.png', tone: 'butter' },
  3: { key: 'daily', name: '生活用品', icon: '/icons/icon-lamp.png', tone: 'peach' },
  4: { key: 'sports', name: '运动户外', icon: '/icons/icon-ball.png', tone: 'sky' },
  5: { key: 'craft', name: '乐器文创', icon: '/icons/icon-guitar.png', tone: 'lilac' }
}

const FALLBACK = { key: 'misc', name: '其他', icon: '/icons/icon-books.png', tone: 'mint' }

// 种子数据 12 件商品的封面图（id → public/products 文件名）
const PRODUCT_COVERS = {
  1: '/products/p01.webp', // 降噪蓝牙耳机
  2: '/products/p02.webp', // 机械键盘 87 键
  3: '/products/p03.webp', // iPad 9 代 64G
  4: '/products/p04.webp', // Wacom 数位板
  5: '/products/p05.webp', // 高等数学（第七版）
  6: '/products/p06.webp', // Java 核心技术卷 I
  7: '/products/p07.webp', // 考研英语真题汇编
  8: '/products/p08.webp', // 大学英语四级词汇
  9: '/products/p09.webp', // 折叠收纳箱 3 个
  10: '/products/p10.webp', // 不锈钢保温杯
  11: '/products/p11.webp', // 宿舍护眼小台灯
  12: '/products/p12.webp' // 篮球（斯伯丁）
}

export function visualOf(item) {
  if (!item) return FALLBACK
  // 商品对象带 categoryId：一定按 categoryId 查（不能拿商品自己的 id 查，否则 1~5 号商品会被错配成别的分类）
  if (item.categoryId != null) {
    if (CATEGORY_VISUALS[item.categoryId]) return CATEGORY_VISUALS[item.categoryId]
  } else if (CATEGORY_VISUALS[item.id]) {
    // 分类对象（/api/categories 返回的 { id, name }）没有 categoryId，用 id 查
    return CATEGORY_VISUALS[item.id]
  }
  // 兜底按分类名匹配：换一套分类 id 也能显示
  const name = item.categoryName || item.name
  const byName = Object.values(CATEGORY_VISUALS).find((v) => v.name === name)
  return byName || FALLBACK
}

export function coverOf(product) {
  if (!product || product.id == null) return null
  return PRODUCT_COVERS[product.id] || null
}
