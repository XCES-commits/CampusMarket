<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Search, Refresh, Plus, EditPen, Delete, WarningFilled, ShoppingCart,
  CircleCheckFilled, ArrowRight, Clock, Goods, List, Shop, Sunny
} from '@element-plus/icons-vue'
import {
  listProducts, listCategories, getProduct, deleteProduct, offShelfProduct
} from '../api/product'
import { createOrder } from '../api/order'
import { isLoggedIn, currentUser } from '../api/session'
import { formatTime } from '../utils/format'
import { visualOf, coverOf } from '../utils/productVisual'
import ProductFormDialog from '../components/ProductFormDialog.vue'

/**
 * 首页 / 商品市场（页面 View + 页面级 Controller 逻辑）：
 *   - 列表数据来自后端 GET /api/products（设 VITE_USE_MOCK=true 时可切 src/mock/products.js 的 mock 列表）
 *   - 搜索 / 分类筛选 / 状态筛选 / 分页 / 详情 / 下单 / 编辑 / 删除
 *   - 三态齐全：loading（骨架屏）、空态、错误态（带重试按钮）
 *   - 版式（对齐参考稿）：左边主栏 = 横幅插画 → 分类卡片 → 商品列表面板；
 *     右边侧栏 = 个人卡片（发布/快捷入口）→ 毕业季推广 → 交易小贴士 → 环保小横幅
 */
const router = useRouter()
const route = useRoute()

const STATUS_OPTIONS = ['在售', '已锁定', '已售出', '已下架']

// 列表顶部页签：每个页签本质上就是给 status 筛选赋一个值（全部/在售/已售出）
const TABS = [
  { key: 'all', label: '推荐闲置', status: '' },
  { key: 'onsale', label: '在售好物', status: '在售' },
  { key: 'sold', label: '已成交', status: '已售出' }
]

// 状态 → 胶囊配色 class（在售绿 / 锁定黄 / 售出灰 / 下架红）
const STATUS_CLASS = { 在售: 'onsale', 已锁定: 'locked', 已售出: 'sold', 已下架: 'off' }
const statusClass = (status) => STATUS_CLASS[status] || 'off'

// 列表卡片里时间只显示「月-日 时:分」，完整时间在详情弹窗里看
const shortTime = (value) => {
  const s = formatTime(value)
  return s === '—' ? s : s.slice(5, 16)
}

const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(12)
const loading = ref(false)
const loadError = ref('')
const categories = ref([])
// 全量商品（只用来统计「热门分类」的在售数量，不直接展示）
const allProducts = ref([])
// 初始关键词直接从地址栏取（顶栏搜索跳过来时 /products?keyword=xxx），保证首屏就按关键词查
const filters = reactive({
  keyword: route.query.keyword ? String(route.query.keyword) : '',
  categoryId: null,
  status: ''
})

const formVisible = ref(false)
const editing = ref(null)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

const isOwner = (row) => !!(currentUser.value && row && row.sellerId === currentUser.value.id)
const initialOf = (name) => (name || '同').slice(0, 1).toUpperCase()

// 请求序号：只认最后一次发出的列表请求，早发晚到的旧响应直接丢弃（防止快速切换筛选时旧数据覆盖新数据）
let listSeq = 0
let detailSeq = 0

async function fetchProducts() {
  const seq = ++listSeq
  loading.value = true
  loadError.value = ''
  try {
    const data = await listProducts({
      page: page.value,
      size: pageSize.value,
      keyword: filters.keyword.trim() || undefined,
      categoryId: filters.categoryId || undefined,
      status: filters.status || undefined
    })
    if (seq !== listSeq) return // 已有更新的请求发出，丢弃本次过期响应
    rows.value = data.records || []
    total.value = data.total || 0
    const maxPage = Math.max(1, data.pages || 1)
    if (page.value > maxPage) {
      page.value = maxPage
      // 必须 await：否则外层 finally 会在内层请求完成前就把 loading 关掉
      return await fetchProducts()
    }
  } catch (err) {
    if (seq !== listSeq) return
    loadError.value = err.message || '加载失败'
    rows.value = []
    total.value = 0
  } finally {
    if (seq === listSeq) loading.value = false
  }
}

async function loadCategories() {
  try {
    categories.value = await listCategories()
  } catch (err) {
    ElMessage.error(err.message || '分类加载失败')
  }
}

// 热门分类：统计每个分类下「在售」的商品数，取前 4 个
async function loadStats() {
  try {
    const data = await listProducts({ page: 1, size: 100 })
    allProducts.value = data.records || []
  } catch {
    // 统计失败不影响主列表，只是热门分类数量会显示 0
  }
}

const hotCategories = computed(() => {
  const counts = {}
  for (const p of allProducts.value) {
    if (p.status === '在售') counts[p.categoryId] = (counts[p.categoryId] || 0) + 1
  }
  return categories.value
    .map((c) => ({ ...c, onSale: counts[c.id] || 0 }))
    .sort((a, b) => b.onSale - a.onSale)
    .slice(0, 4)
})

const currentCategory = computed(
  () => categories.value.find((c) => c.id === filters.categoryId) || null
)
const hasFilter = computed(() => !!(filters.keyword.trim() || filters.categoryId || filters.status))
const activeTab = computed(() => filters.status || '')

const loginLink = computed(() => {
  if (route.path === '/products' && !route.query.redirect) return { path: '/login' }
  return { path: '/login', query: { redirect: route.fullPath } }
})

function scrollToListings() {
  document.getElementById('listings')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function handleSearch() {
  page.value = 1
  fetchProducts()
  // 把关键词同步到地址栏，顶栏搜索框和首页列表共用同一个来源
  const k = filters.keyword.trim()
  const cur = route.query.keyword ? String(route.query.keyword) : ''
  if (k !== cur) {
    router.replace({ path: '/products', query: k ? { keyword: k } : {} })
  }
}

// 顶栏搜索框改地址栏 → 这里同步进 filters 并重新查询
watch(
  () => route.query.keyword,
  (v) => {
    const k = v ? String(v) : ''
    if (k === filters.keyword.trim()) return // 首页输入框自己触发时已在 handleSearch 里查过，不重复请求
    filters.keyword = k
    page.value = 1
    fetchProducts()
  }
)

// 顶栏「发布闲置」跳到 /products?publish=1 → 打开发布弹窗并把参数从地址栏去掉
watch(
  () => route.query.publish,
  (v) => {
    if (v !== '1') return
    openCreate()
    if (isLoggedIn.value) {
      const q = { ...route.query }
      delete q.publish
      router.replace({ path: '/products', query: q })
    }
  },
  { immediate: true }
)

// 点分类：按该分类重新查（再点一次当前分类 = 取消分类筛选）
function pickCategory(id) {
  filters.categoryId = filters.categoryId === id ? null : id
  page.value = 1
  fetchProducts()
}

function pickTab(tab) {
  if (filters.status === tab.status) return
  filters.status = tab.status
  page.value = 1
  fetchProducts()
}

function clearKeyword() {
  filters.keyword = ''
  page.value = 1
  if (route.query.keyword) router.replace({ path: '/products' })
  fetchProducts()
}

function clearCategory() {
  filters.categoryId = null
  page.value = 1
  fetchProducts()
}

function clearStatus() {
  filters.status = ''
  page.value = 1
  fetchProducts()
}

function resetFilters() {
  filters.keyword = ''
  filters.categoryId = null
  filters.status = ''
  page.value = 1
  if (route.query.keyword) router.replace({ path: '/products' })
  fetchProducts()
}

function viewAll() {
  resetFilters()
  scrollToListings()
}

function handleSizeChange(size) {
  pageSize.value = size
  page.value = 1
  fetchProducts()
}

function goLogin() {
  // 带上当前完整路径，登录成功后 LoginView 会按 redirect 跳回来（筛选条件不丢）
  router.push({ path: '/login', query: { redirect: route.fullPath || '/products' } })
}

function openCreate() {
  if (!isLoggedIn.value) {
    ElMessage.info('请先登录后再发布闲置')
    goLogin()
    return
  }
  editing.value = null
  formVisible.value = true
}

function openEdit(row) {
  editing.value = { ...row }
  formVisible.value = true
}

async function refreshAll() {
  await Promise.all([fetchProducts(), loadStats()])
}

function handleSaved() {
  refreshAll()
}

async function showDetail(row) {
  detail.value = { ...row }
  detailVisible.value = true
  detailLoading.value = true
  const seq = ++detailSeq
  try {
    const data = await getProduct(row.id)
    if (seq === detailSeq) detail.value = data // 连点两条商品时，只认最后点击的那条
  } catch (err) {
    if (seq === detailSeq) ElMessage.error(err.message || '商品详情加载失败')
  } finally {
    if (seq === detailSeq) detailLoading.value = false
  }
}

const detailCover = computed(() => coverOf(detail.value))
const detailIsOwner = computed(() => isOwner(detail.value))

const detailDisabledReason = computed(() => {
  if (!detail.value) return ''
  if (detailIsOwner.value) return '这是你发布的商品，不能对自己的商品下单'
  if (!isLoggedIn.value) return '登录后即可下单'
  if (detail.value.status !== '在售') return `商品当前为「${detail.value.status}」，暂时无法下单`
  return ''
})

const detailCanOrder = computed(() => {
  if (!detail.value) return false
  return isLoggedIn.value && !detailIsOwner.value && detail.value.status === '在售'
})

async function handleOrder() {
  if (!detailCanOrder.value) return
  let remark = ''
  try {
    const res = await ElMessageBox.prompt('可以给卖家留一句话（选填，最多 255 字），例如面交时间地点：', '确认下单', {
      confirmButtonText: '确认下单',
      cancelButtonText: '再想想',
      inputPlaceholder: '例如：周六下午图书馆门口面交',
      inputValidator: (value) => !value || value.length <= 255 || '留言不能超过 255 个字符'
    })
    remark = (res.value || '').trim()
  } catch {
    return
  }
  try {
    await createOrder({ productId: detail.value.id, remark: remark || undefined })
    ElMessage.success('下单成功！商品已为你锁定，等待卖家确认')
    detailVisible.value = false
    await refreshAll()
    router.push({ path: '/my-orders', query: { role: 'buyer' } })
  } catch (err) {
    ElMessage.error(err.message || '下单失败')
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除商品「${row.title}」吗？删除后将不再显示。`, '删除确认', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteProduct(row.id)
    ElMessage.success('商品已删除')
    if (rows.value.length === 1 && page.value > 1) {
      page.value -= 1
    }
    await refreshAll()
  } catch (err) {
    ElMessage.error(err.message || '删除失败')
  }
}

async function handleOffShelf(row) {
  try {
    await ElMessageBox.confirm(`确定下架商品「${row.title}」吗？下架后买家将无法下单。`, '下架确认', {
      type: 'warning',
      confirmButtonText: '确认下架',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await offShelfProduct(row.id)
    ElMessage.success('商品已下架')
    detailVisible.value = false
    await refreshAll()
  } catch (err) {
    ElMessage.error(err.message || '下架失败')
  }
}

function editFromDetail() {
  detailVisible.value = false
  openEdit(detail.value)
}

onMounted(() => {
  fetchProducts()
  loadCategories()
  loadStats()
})
</script>

<template>
  <div class="page home">
    <div class="home-grid">
      <!-- ==================== 左列：主内容 ==================== -->
      <div class="col-main">
        <!-- 横幅：插画（猫猫 + 纸箱 + 路牌）+ 左侧标语 -->
        <section class="banner">
          <img class="banner-img" src="/images/banner.webp" alt="校园草坪上，小猫坐在装满闲置好物的纸箱里" />
          <div class="banner-copy">
            <h1>让闲置继续发光<br />让校园更美好</h1>
            <svg class="banner-wave" viewBox="0 0 200 12" aria-hidden="true">
              <path d="M3 8 C 38 2, 76 12, 116 6 S 168 4, 197 7" fill="none" stroke="#74c063" stroke-width="5" stroke-linecap="round" />
            </svg>
            <p>二手不只是交易 · 更是一种绿色生活方式</p>
            <button type="button" class="banner-cta" @click="scrollToListings">
              逛逛闲置 <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
        </section>

        <!-- 分类卡片行：全部分类 + 热门分类 -->
        <div class="cat-row">
          <section class="panel cat-all" aria-label="全部分类">
            <header class="box-head">
              <div class="box-head-text">
                <h2>全部分类</h2>
                <p>精选校园常用闲置分类</p>
              </div>
              <button type="button" class="link-more" @click="viewAll">
                查看全部 <el-icon><ArrowRight /></el-icon>
              </button>
            </header>
            <div class="cat-grid">
              <button
                v-for="c in categories"
                :key="c.id"
                type="button"
                class="cat-item"
                :class="{ active: filters.categoryId === c.id }"
                @click="pickCategory(c.id)"
              >
                <span class="cat-ico" :class="'tone-' + visualOf(c).tone">
                  <img :src="visualOf(c).icon" alt="" />
                </span>
                <span class="cat-name">{{ c.name }}</span>
              </button>
            </div>
          </section>

          <section class="panel cat-hot" aria-label="热门分类">
            <header class="box-head">
              <div class="box-head-text">
                <h2>热门分类</h2>
                <p>按在售数量推荐</p>
              </div>
            </header>
            <div class="hot-grid">
              <button
                v-for="c in hotCategories"
                :key="c.id"
                type="button"
                class="hot-item"
                :class="{ active: filters.categoryId === c.id }"
                @click="pickCategory(c.id)"
              >
                <span class="hot-ico" :class="'tone-' + visualOf(c).tone">
                  <img :src="visualOf(c).icon" alt="" />
                </span>
                <span class="hot-text">
                  <b>{{ c.name }}</b>
                  <small>{{ c.onSale }} 件闲置</small>
                </span>
              </button>
            </div>
          </section>
        </div>

        <!-- 商品列表面板 -->
        <section id="listings" class="panel list-panel">
          <div class="list-head">
            <div class="tabs" role="tablist" aria-label="商品排序与筛选">
              <button
                v-for="tab in TABS"
                :key="tab.key"
                type="button"
                role="tab"
                class="tab"
                :class="{ active: activeTab === tab.status }"
                :aria-selected="activeTab === tab.status"
                @click="pickTab(tab)"
              >
                {{ tab.label }}
              </button>
            </div>
            <div class="list-tools">
              <el-select
                v-model="filters.status"
                placeholder="全部状态"
                clearable
                class="status-select"
                aria-label="按状态筛选"
                @change="page = 1; fetchProducts()"
              >
                <el-option v-for="s in STATUS_OPTIONS" :key="s" :label="s" :value="s" />
              </el-select>
              <el-button :icon="Refresh" circle title="重置筛选" aria-label="重置筛选" @click="resetFilters" />
            </div>
          </div>

          <!-- 筛选条件回显 -->
          <div v-if="hasFilter" class="filter-bar">
            <span class="filter-count">共 {{ total }} 件</span>
            <span v-if="filters.keyword.trim()" class="filter-chip">
              搜索「{{ filters.keyword.trim() }}」
              <button type="button" aria-label="清除关键词" @click="clearKeyword">×</button>
            </span>
            <span v-if="currentCategory" class="filter-chip">
              分类：{{ currentCategory.name }}
              <button type="button" aria-label="清除分类" @click="clearCategory">×</button>
            </span>
            <span v-if="filters.status" class="filter-chip">
              状态：{{ filters.status }}
              <button type="button" aria-label="清除状态" @click="clearStatus">×</button>
            </span>
            <button type="button" class="clear-all" @click="resetFilters">清空筛选</button>
          </div>

          <!-- 错误态 -->
          <div v-if="loadError" class="error-state">
            <div class="error-art"><el-icon :size="30"><WarningFilled /></el-icon></div>
            <p class="error-title">商品列表加载失败</p>
            <p class="muted">{{ loadError }}</p>
            <el-button type="primary" :icon="Refresh" @click="fetchProducts">重新加载</el-button>
          </div>

          <!-- 列表区 -->
          <template v-else>
            <!-- 骨架屏 -->
            <div v-if="loading" class="card-grid" aria-busy="true">
              <div v-for="n in 8" :key="n" class="sk-card">
                <div class="sk-cover"></div>
                <div class="sk-body">
                  <div class="sk-line w-90"></div>
                  <div class="sk-line w-55"></div>
                  <div class="sk-line w-75"></div>
                </div>
              </div>
            </div>

            <!-- 空态 -->
            <div v-else-if="!rows.length" class="empty-state">
              <div class="empty-art"><img src="/icons/icon-lamp.png" alt="" /></div>
              <h3>没找到符合条件的宝贝</h3>
              <p class="muted">换个关键词或筛选条件试试，说不定下一件就是你的心头好。</p>
              <el-button type="primary" @click="resetFilters">清空筛选，看看全部</el-button>
            </div>

            <!-- 商品卡片网格 -->
            <template v-else>
              <div class="card-grid">
                <article
                  v-for="row in rows"
                  :key="row.id"
                  class="p-card"
                  :class="{ 'is-done': row.status === '已售出' || row.status === '已下架' }"
                  tabindex="0"
                  @click="showDetail(row)"
                  @keyup.enter="showDetail(row)"
                >
                  <div class="p-cover" :class="coverOf(row) ? '' : 'tone-' + visualOf(row).tone">
                    <img v-if="coverOf(row)" class="p-photo" :src="coverOf(row)" :alt="row.title" />
                    <img v-else class="p-fallback" :src="visualOf(row).icon" alt="" />
                    <span v-if="row.status !== '在售'" class="status-pill" :class="'st-' + statusClass(row.status)">
                      <i></i>{{ row.status }}
                    </span>
                    <span class="cond-pill">{{ row.conditionLabel }}</span>
                    <div v-if="isOwner(row)" class="p-owner" @click.stop>
                      <button type="button" class="owner-btn" title="编辑商品" aria-label="编辑商品" @click="openEdit(row)">
                        <el-icon><EditPen /></el-icon>
                      </button>
                      <button type="button" class="owner-btn danger" title="删除商品" aria-label="删除商品" @click="handleDelete(row)">
                        <el-icon><Delete /></el-icon>
                      </button>
                    </div>
                  </div>
                  <div class="p-body">
                    <h3 class="p-title" :title="row.title">{{ row.title }}</h3>
                    <div class="p-price"><small>¥</small>{{ Number(row.price).toFixed(2) }}</div>
                    <div class="p-meta">
                      <span class="p-seller">
                        <span class="p-avatar">{{ initialOf(row.sellerNickname) }}</span>
                        <span class="p-seller-name">{{ row.sellerNickname || '匿名同学' }}</span>
                      </span>
                      <span class="p-time"><el-icon><Clock /></el-icon>{{ shortTime(row.createdAt) }}</span>
                    </div>
                  </div>
                </article>
              </div>

              <!-- 分页 -->
              <div class="pager">
                <el-pagination
                  v-model:current-page="page"
                  v-model:page-size="pageSize"
                  :total="total"
                  :page-sizes="[12, 24, 36]"
                  layout="total, sizes, prev, pager, next, jumper"
                  background
                  @size-change="handleSizeChange"
                  @current-change="fetchProducts"
                />
              </div>
            </template>
          </template>
        </section>
      </div>

      <!-- ==================== 右列：侧栏 ==================== -->
      <aside class="col-side">
        <!-- 个人卡片 -->
        <section class="panel side-user">
          <div class="su-top">
            <span class="su-avatar">{{ isLoggedIn ? initialOf(currentUser?.nickname || currentUser?.username) : '同' }}</span>
            <div class="su-hi">
              <h3>{{ isLoggedIn ? `Hi，${currentUser?.nickname || currentUser?.username}` : 'Hi，同学' }}</h3>
              <p>{{ isLoggedIn ? '在这里，发现更多生活的可能！' : '登录后即可发布闲置、下单和查看订单' }}</p>
            </div>
          </div>
          <button v-if="isLoggedIn" type="button" class="su-publish" @click="openCreate">
            <el-icon><Plus /></el-icon>发布闲置
          </button>
          <router-link v-else :to="loginLink" class="su-publish">
            <el-icon><Plus /></el-icon>登录 / 注册
          </router-link>
          <div class="su-links">
            <router-link to="/my-products" class="su-link">
              <span class="su-link-ic l1"><el-icon><Goods /></el-icon></span>
              <span>我的发布</span>
            </router-link>
            <router-link to="/my-orders" class="su-link">
              <span class="su-link-ic l2"><el-icon><List /></el-icon></span>
              <span>我的订单</span>
            </router-link>
            <button type="button" class="su-link" @click="scrollToListings">
              <span class="su-link-ic l3"><el-icon><Shop /></el-icon></span>
              <span>闲置市场</span>
            </button>
          </div>
        </section>

        <!-- 毕业季推广卡 -->
        <button type="button" class="promo" @click="openCreate">
          <img class="promo-bg" src="/images/promo-grad.webp" alt="" />
          <span class="promo-copy">
            <strong>毕业季<br />让好物继续前行</strong>
            <small>带不走的，遇见下一位主人</small>
            <span class="promo-btn">发布毕业闲置 <el-icon><ArrowRight /></el-icon></span>
          </span>
        </button>

        <!-- 交易小贴士 -->
        <section class="panel side-tips">
          <h3 class="tips-title">
            <span class="tips-sun"><el-icon><Sunny /></el-icon></span>交易小贴士
          </h3>
          <ol class="tips-list">
            <li>
              <i>1</i>
              <div><b>线下交易更安全</b><p>建议在校内公共场所当面交易</p></div>
            </li>
            <li>
              <i>2</i>
              <div><b>仔细核对物品信息</b><p>查看成色、功能，避免纠纷</p></div>
            </li>
            <li>
              <i>3</i>
              <div><b>保护个人信息</b><p>不随意透露手机号、宿舍号等敏感信息</p></div>
            </li>
            <li>
              <i>4</i>
              <div><b>遇到问题及时反馈</b><p>共同维护友好的校园交易环境</p></div>
            </li>
          </ol>
        </section>

        <!-- 环保小横幅 -->
        <section class="eco">
          <img class="eco-bg" src="/images/eco.webp" alt="" />
          <div class="eco-copy">
            <strong>小小闲置<br />也能让地球更绿色</strong>
            <small>每一次转手，都是给地球减负</small>
          </div>
        </section>
      </aside>
    </div>

    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" width="min(640px, 94vw)" append-to-body>
      <template #header>
        <div class="dialog-head">
          <span class="dialog-title">商品详情</span>
          <span v-if="detail" class="dialog-no">NO.{{ String(detail.id).padStart(3, '0') }}</span>
        </div>
      </template>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-top">
            <div class="detail-cover" :class="detailCover ? '' : 'tone-' + visualOf(detail).tone">
              <img v-if="detailCover" class="detail-photo" :src="detailCover" :alt="detail.title" />
              <img v-else class="detail-icon" :src="visualOf(detail).icon" alt="" />
              <span v-if="detail.status !== '在售'" class="status-pill" :class="'st-' + statusClass(detail.status)">
                <i></i>{{ detail.status }}
              </span>
              <span class="cond-pill">{{ detail.conditionLabel }}</span>
            </div>
            <div class="detail-info">
              <h3 class="detail-title">{{ detail.title }}</h3>
              <div class="detail-price"><small>¥</small>{{ Number(detail.price).toFixed(2) }}</div>
              <div class="detail-seller">
                <span class="p-avatar">{{ initialOf(detail.sellerNickname) }}</span>
                <span class="detail-seller-name">{{ detail.sellerNickname || '匿名同学' }}</span>
                <span class="verify"><el-icon><CircleCheckFilled /></el-icon>学生认证</span>
              </div>
              <div class="detail-tags">
                <span class="detail-cat">{{ detail.categoryName || '未分类' }}</span>
                <span class="detail-note">校园内当面交易更安心</span>
              </div>
            </div>
          </div>
          <dl class="detail-facts">
            <div><dt>成色</dt><dd>{{ detail.conditionLabel }}</dd></div>
            <div><dt>分类</dt><dd>{{ detail.categoryName || '未分类' }}</dd></div>
            <div><dt>发布时间</dt><dd>{{ formatTime(detail.createdAt) }}</dd></div>
            <div><dt>更新时间</dt><dd>{{ formatTime(detail.updatedAt) }}</dd></div>
          </dl>
          <div class="detail-desc-box">
            <h4>商品描述</h4>
            <!-- 用文本插值而不是 v-html：描述/标题都可能来自用户输入或 AI 生成，v-html 会引入 XSS；换行用 CSS pre-wrap 保留 -->
            <p class="detail-desc">{{ detail.description || '卖家没有填写描述' }}</p>
          </div>
          <el-alert
            v-if="detailDisabledReason"
            class="detail-hint"
            type="info"
            :closable="false"
            show-icon
            :title="detailDisabledReason"
          />
        </template>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <template v-if="detail">
          <el-button
            v-if="detailIsOwner && detail.status === '在售'"
            type="warning"
            plain
            @click="handleOffShelf(detail)"
          >下架商品</el-button>
          <el-button v-if="detailIsOwner" type="primary" plain :icon="EditPen" @click="editFromDetail">编辑商品</el-button>
          <el-button v-if="detailCanOrder" type="primary" :icon="ShoppingCart" @click="handleOrder">立即下单</el-button>
          <el-button v-else-if="!isLoggedIn" type="primary" @click="goLogin">登录后下单</el-button>
        </template>
      </template>
    </el-dialog>

    <!-- 发布 / 编辑弹窗 -->
    <ProductFormDialog v-model="formVisible" :product="editing" @saved="handleSaved" />
  </div>
</template>

<style scoped>
/* ================= 整体两栏布局 ================= */
.home-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 292px;
  gap: 18px;
  align-items: start;
}

.col-main,
.col-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

/* ================= 横幅 ================= */
.banner {
  position: relative;
  height: 300px;
  border-radius: 22px;
  overflow: hidden;
  background: #d9f0e3;
  box-shadow: 0 10px 26px rgba(58, 96, 70, 0.1);
}

.banner-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 66% 72%;
  user-select: none;
  pointer-events: none;
}

.banner-copy {
  position: absolute;
  left: 38px;
  top: 50%;
  transform: translateY(-50%);
  z-index: 1;
  max-width: 56%;
}

.banner-copy h1 {
  margin: 0;
  font-size: 34px;
  font-weight: 800;
  line-height: 1.32;
  letter-spacing: 1px;
  color: #223d2b;
  text-shadow: 0 1px 0 rgba(255, 255, 255, 0.55);
}

.banner-wave {
  display: block;
  width: 190px;
  height: 12px;
  margin: 4px 0 8px 2px;
}

.banner-copy p {
  margin: 0 0 16px;
  font-size: 14px;
  font-weight: 600;
  color: #46604f;
  letter-spacing: 0.3px;
}

.banner-cta {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 38px;
  padding: 0 18px;
  border: none;
  border-radius: var(--r-pill);
  background: rgba(255, 255, 255, 0.9);
  color: var(--mint-deep);
  font-family: inherit;
  font-size: 13.5px;
  font-weight: 800;
  cursor: pointer;
  box-shadow: 0 6px 16px rgba(40, 80, 52, 0.14);
  transition: transform 0.15s ease, box-shadow 0.15s ease, background-color 0.15s ease;
}

.banner-cta:hover {
  background: #fff;
  transform: translateY(-1px);
  box-shadow: 0 8px 20px rgba(40, 80, 52, 0.2);
}

/* ================= 分类卡片行 ================= */
.cat-row {
  display: grid;
  grid-template-columns: 1.45fr 1fr;
  gap: 16px;
  align-items: stretch;
}

.cat-all,
.cat-hot {
  padding: 18px 20px 18px;
  border-radius: 18px;
}

.box-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}

.box-head h2 {
  margin: 0 0 3px;
  font-size: 17px;
  font-weight: 800;
  color: var(--ink);
  letter-spacing: 0.3px;
}

.box-head p {
  margin: 0;
  font-size: 12px;
  color: var(--muted);
}

.link-more {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  flex-shrink: 0;
  padding: 4px 2px;
  border: none;
  background: transparent;
  color: var(--muted);
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  transition: color 0.15s ease;
}

.link-more:hover {
  color: var(--mint-deep);
}

.link-more .el-icon {
  font-size: 12px;
}

/* 全部分类：5 个图标格 */
.cat-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 8px;
}

.cat-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 8px 2px 6px;
  border: 1.5px solid transparent;
  border-radius: 14px;
  background: transparent;
  font-family: inherit;
  cursor: pointer;
  transition: background-color 0.15s ease, border-color 0.15s ease, transform 0.15s ease;
}

.cat-item:hover {
  background: var(--mint-softer);
  transform: translateY(-2px);
}

.cat-item.active {
  background: var(--mint-softer);
  border-color: var(--mint);
}

.cat-ico {
  width: 58px;
  height: 58px;
  border-radius: 17px;
  display: grid;
  place-items: center;
  box-shadow: inset 0 -3px 0 rgba(30, 70, 40, 0.05);
}

.cat-ico img {
  width: 46px;
  height: 46px;
  object-fit: contain;
  mix-blend-mode: multiply;
  pointer-events: none;
}

.cat-name {
  font-size: 13px;
  font-weight: 700;
  color: #40564a;
  white-space: nowrap;
}

.cat-item.active .cat-name {
  color: var(--mint-deep);
  font-weight: 800;
}

/* 热门分类：2×2 小列表 */
.hot-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.hot-item {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
  padding: 8px 8px;
  border: 1.5px solid transparent;
  border-radius: 13px;
  background: #f7faf5;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.15s ease, background-color 0.15s ease, transform 0.15s ease;
}

.hot-item:hover {
  background: var(--mint-softer);
  border-color: #cde8d2;
  transform: translateY(-1px);
}

.hot-item.active {
  border-color: var(--mint);
  background: var(--mint-softer);
}

.hot-ico {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  border-radius: 12px;
  display: grid;
  place-items: center;
}

.hot-ico img {
  width: 32px;
  height: 32px;
  object-fit: contain;
  mix-blend-mode: multiply;
  pointer-events: none;
}

.hot-text {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.hot-text b {
  font-size: 13px;
  font-weight: 700;
  color: var(--ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hot-text small {
  font-size: 11.5px;
  color: var(--muted);
  white-space: nowrap;
}

/* ================= 商品列表面板 ================= */
.list-panel {
  padding: 16px 16px 14px;
  border-radius: 18px;
  scroll-margin-top: 84px;
}

.list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  padding: 0 4px 10px;
  border-bottom: 1px solid #eef4ec;
}

.tabs {
  display: flex;
  align-items: center;
  gap: 22px;
}

.tab {
  position: relative;
  padding: 6px 2px 10px;
  border: none;
  background: transparent;
  font-family: inherit;
  font-size: 15.5px;
  font-weight: 600;
  color: #7b8f82;
  cursor: pointer;
  transition: color 0.15s ease;
}

.tab:hover {
  color: var(--mint-deep);
}

.tab.active {
  color: var(--ink);
  font-weight: 800;
}

/* 选中页签下方的绿色短横线 */
.tab.active::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: -11px;
  height: 3px;
  border-radius: 3px;
  background: var(--mint);
}

.list-tools {
  display: flex;
  align-items: center;
  gap: 8px;
}

.status-select {
  width: 116px;
}

.status-select :deep(.el-select__wrapper) {
  border-radius: 10px;
  min-height: 32px;
  font-size: 13px;
}

.filter-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 12px 4px 2px;
  font-size: 12.5px;
}

.filter-count {
  color: var(--muted);
  font-weight: 600;
}

.filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 6px 3px 11px;
  border-radius: var(--r-pill);
  background: var(--mint-soft);
  color: var(--mint-deep);
  font-size: 12px;
  font-weight: 600;
}

.filter-chip button {
  border: none;
  background: transparent;
  color: inherit;
  font-size: 15px;
  line-height: 1;
  padding: 0 3px;
  cursor: pointer;
}

.clear-all {
  border: none;
  background: transparent;
  color: var(--muted);
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  text-decoration: underline;
  text-underline-offset: 3px;
}

.clear-all:hover {
  color: var(--mint-deep);
}

/* ---------- 错误 / 空态 ---------- */
.error-state,
.empty-state {
  padding: 46px 20px 48px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 8px;
}

.error-art {
  width: 72px;
  height: 72px;
  border-radius: 24px;
  background: var(--coral-soft);
  color: var(--coral);
  display: grid;
  place-items: center;
}

.error-title {
  margin: 6px 0 0;
  font-size: 17px;
  font-weight: 800;
  color: var(--ink);
}

.error-state .muted,
.empty-state .muted {
  margin: 0 0 10px;
  max-width: 360px;
  line-height: 1.7;
}

.empty-art {
  width: 118px;
  height: 118px;
  border-radius: 50%;
  background: linear-gradient(150deg, #fff8e0, #ffe6a0);
  display: grid;
  place-items: center;
  margin-bottom: 4px;
  box-shadow: inset 0 -4px 0 rgba(30, 70, 40, 0.05);
}

.empty-art img {
  width: 84px;
  height: 84px;
  object-fit: contain;
  mix-blend-mode: multiply;
}

.empty-state h3 {
  margin: 4px 0 0;
  font-size: 18px;
  font-weight: 800;
  color: var(--ink);
}

/* ---------- 卡片网格 ---------- */
.card-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(186px, 1fr));
  gap: 14px;
  padding: 14px 2px 4px;
}

.p-card {
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid #edf3ea;
  border-radius: 14px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, border-color 0.2s ease;
  outline: none;
}

.p-card:hover,
.p-card:focus-visible {
  transform: translateY(-3px);
  border-color: #d6e9d8;
  box-shadow: 0 12px 26px rgba(48, 88, 58, 0.12);
}

.p-card.is-done .p-photo {
  filter: grayscale(0.55);
  opacity: 0.85;
}

.p-cover {
  position: relative;
  aspect-ratio: 1 / 1;
  display: grid;
  place-items: center;
  overflow: hidden;
  background: #f1f6ef;
}

.p-photo {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.3s ease;
  pointer-events: none;
}

.p-card:hover .p-photo {
  transform: scale(1.045);
}

.p-fallback {
  width: 46%;
  height: 46%;
  object-fit: contain;
  mix-blend-mode: multiply;
  pointer-events: none;
}

/* 成色胶囊（压在封面右下角） */
.cond-pill {
  position: absolute;
  right: 8px;
  bottom: 8px;
  z-index: 2;
  padding: 3px 9px;
  border-radius: var(--r-pill);
  background: rgba(255, 255, 255, 0.92);
  color: #3d7a52;
  font-size: 11px;
  font-weight: 700;
  line-height: 1.3;
  white-space: nowrap;
  box-shadow: 0 2px 6px rgba(30, 60, 40, 0.08);
}

/* 状态胶囊（非在售商品，压在封面左上角） */
.status-pill {
  position: absolute;
  left: 8px;
  top: 8px;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 9px 4px 7px;
  border-radius: var(--r-pill);
  background: rgba(255, 255, 255, 0.94);
  font-size: 11px;
  font-weight: 800;
  line-height: 1.25;
  white-space: nowrap;
  box-shadow: 0 2px 8px rgba(30, 60, 40, 0.1);
}

.status-pill i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.st-onsale { color: #2f8f4e; }
.st-locked { color: #b07800; }
.st-sold   { color: #7d8c82; }
.st-off    { color: #d95c48; }

/* 卖家自己的商品：封面右上角两个圆形操作按钮 */
.p-owner {
  position: absolute;
  right: 8px;
  top: 8px;
  z-index: 3;
  display: flex;
  gap: 5px;
}

.owner-btn {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.94);
  color: #4a6254;
  font-size: 13px;
  display: grid;
  place-items: center;
  cursor: pointer;
  box-shadow: 0 2px 8px rgba(30, 60, 40, 0.14);
  transition: background-color 0.15s ease, color 0.15s ease;
}

.owner-btn:hover {
  background: var(--mint);
  color: #fff;
}

.owner-btn.danger:hover {
  background: var(--coral);
  color: #fff;
}

.p-body {
  display: flex;
  flex-direction: column;
  flex: 1;
  padding: 10px 12px 12px;
}

.p-title {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  min-height: 39px;
}

.p-price {
  margin-top: 6px;
  color: var(--price);
  font-size: 19px;
  font-weight: 800;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.2px;
}

.p-price small {
  margin-right: 1px;
  font-size: 12.5px;
  font-weight: 800;
}

.is-done .p-price {
  color: #9aa89f;
}

.p-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  margin-top: 9px;
  min-width: 0;
}

.p-seller {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  min-width: 0;
}

.p-avatar {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  border-radius: 50%;
  background: var(--mint-soft);
  color: var(--mint-deep);
  font-size: 10px;
  font-weight: 800;
  display: grid;
  place-items: center;
}

.p-seller-name {
  min-width: 0;
  font-size: 12px;
  font-weight: 600;
  color: #6e8377;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.p-time {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  flex-shrink: 0;
  font-size: 11px;
  color: #9fb0a4;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}

.p-time .el-icon {
  font-size: 11px;
}

/* ---------- 骨架屏 ---------- */
.sk-card {
  border-radius: 14px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #edf3ea;
}

.sk-cover {
  aspect-ratio: 1 / 1;
  background: #eaf3e8;
  animation: cm-pulse 1.3s ease-in-out infinite;
}

.sk-body {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.sk-line {
  height: 11px;
  border-radius: 999px;
  background: #eef5ec;
  animation: cm-pulse 1.3s ease-in-out infinite;
}

.sk-line.w-55 { width: 55%; }
.sk-line.w-75 { width: 75%; }
.sk-line.w-90 { width: 90%; }

@keyframes cm-pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}

/* ---------- 分页 ---------- */
.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 4px 2px;
  overflow-x: auto;
}

/* ================= 侧栏：个人卡片 ================= */
.side-user {
  padding: 18px 16px 14px;
  border-radius: 18px;
}

.su-top {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 14px;
}

.su-avatar {
  flex-shrink: 0;
  width: 44px;
  height: 44px;
  border-radius: 50%;
  background: linear-gradient(140deg, #d9f0df 0%, #b9e2c4 100%);
  color: var(--mint-deep);
  display: grid;
  place-items: center;
  font-size: 17px;
  font-weight: 800;
  border: 2px solid #fff;
  box-shadow: 0 0 0 1px var(--line);
}

.su-hi {
  min-width: 0;
}

.su-hi h3 {
  margin: 0 0 4px;
  font-size: 16px;
  font-weight: 800;
  color: var(--ink);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.su-hi p {
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  color: var(--muted);
}

.su-publish {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 12px;
  background: linear-gradient(135deg, #58b673 0%, #3f9d5c 100%);
  color: #fff;
  font-family: inherit;
  font-size: 14.5px;
  font-weight: 700;
  letter-spacing: 0.5px;
  cursor: pointer;
  box-shadow: 0 8px 18px rgba(63, 157, 92, 0.28);
  transition: transform 0.15s ease, box-shadow 0.15s ease, filter 0.15s ease;
}

.su-publish:hover {
  transform: translateY(-1px);
  filter: brightness(1.04);
  box-shadow: 0 10px 22px rgba(63, 157, 92, 0.34);
}

.su-links {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid #f0f5ee;
}

.su-link {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 6px 2px;
  border: none;
  border-radius: 12px;
  background: transparent;
  color: #5d7365;
  font-family: inherit;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.su-link:hover {
  background: var(--mint-softer);
  color: var(--mint-deep);
}

.su-link-ic {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-size: 17px;
}

.su-link-ic.l1 { background: #fff3da; color: #d99418; }
.su-link-ic.l2 { background: #e8f5e9; color: #3f9d5c; }
.su-link-ic.l3 { background: #eaf2ff; color: #4a86d8; }

/* ================= 侧栏：毕业季推广 ================= */
.promo {
  position: relative;
  display: block;
  width: 100%;
  height: 172px;
  padding: 0;
  border: none;
  border-radius: 18px;
  overflow: hidden;
  background: #eaf4dc;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(58, 96, 70, 0.1);
}

.promo-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 72% 50%;
  transition: transform 0.35s ease;
  pointer-events: none;
}

.promo:hover .promo-bg {
  transform: scale(1.04);
}

.promo-copy {
  position: absolute;
  left: 16px;
  top: 50%;
  transform: translateY(-50%);
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  max-width: 62%;
  pointer-events: none;
}

.promo-copy strong {
  font-size: 17px;
  font-weight: 800;
  line-height: 1.35;
  color: #24402d;
  letter-spacing: 0.5px;
}

.promo-copy small {
  margin-top: 5px;
  font-size: 10.5px;
  line-height: 1.5;
  color: #5d7563;
}

.promo-btn {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-top: 9px;
  padding: 5px 11px;
  border-radius: var(--r-pill);
  background: var(--mint);
  color: #fff;
  font-size: 11.5px;
  font-weight: 700;
  box-shadow: 0 4px 10px rgba(63, 157, 92, 0.3);
}

.promo-btn .el-icon {
  font-size: 11px;
}

/* ================= 侧栏：交易小贴士 ================= */
.side-tips {
  padding: 16px 16px 14px;
  border-radius: 18px;
}

.tips-title {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 0 12px;
  font-size: 15.5px;
  font-weight: 800;
  color: var(--ink);
}

.tips-sun {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #fff3d4;
  color: #e0a121;
  font-size: 14px;
}

.tips-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.tips-list li {
  display: flex;
  align-items: flex-start;
  gap: 9px;
}

.tips-list i {
  flex-shrink: 0;
  width: 20px;
  height: 20px;
  margin-top: 1px;
  border-radius: 50%;
  background: var(--mint-soft);
  color: var(--mint-deep);
  font-style: normal;
  font-size: 11px;
  font-weight: 800;
  display: grid;
  place-items: center;
}

.tips-list b {
  display: block;
  font-size: 13px;
  font-weight: 700;
  color: #33493b;
  line-height: 1.4;
}

.tips-list p {
  margin: 2px 0 0;
  font-size: 11.5px;
  line-height: 1.5;
  color: var(--muted);
}

/* ================= 侧栏：环保横幅 ================= */
.eco {
  position: relative;
  height: 126px;
  border-radius: 18px;
  overflow: hidden;
  background: #e8f4e4;
  box-shadow: 0 8px 20px rgba(58, 96, 70, 0.08);
}

.eco-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 78% 50%;
  pointer-events: none;
}

.eco-copy {
  position: absolute;
  left: 16px;
  top: 50%;
  transform: translateY(-50%);
  z-index: 1;
  max-width: 62%;
}

.eco-copy strong {
  display: block;
  font-size: 15.5px;
  font-weight: 800;
  line-height: 1.4;
  color: #23412c;
  letter-spacing: 0.4px;
}

.eco-copy small {
  display: block;
  margin-top: 5px;
  font-size: 10.5px;
  line-height: 1.5;
  color: #5f7765;
}

/* ================= 详情弹窗 ================= */
.dialog-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.dialog-title {
  font-size: 18px;
  font-weight: 800;
  color: var(--ink);
}

.dialog-no {
  padding: 2px 10px;
  border-radius: var(--r-pill);
  background: #f2f8f0;
  color: var(--muted);
  font-size: 11.5px;
  font-weight: 700;
  letter-spacing: 0.6px;
}

.detail-body {
  min-height: 140px;
}

.detail-top {
  display: grid;
  grid-template-columns: 218px minmax(0, 1fr);
  gap: 16px;
  margin-bottom: 14px;
}

.detail-cover {
  position: relative;
  aspect-ratio: 1 / 1;
  border-radius: 16px;
  overflow: hidden;
  display: grid;
  place-items: center;
  background: #f1f6ef;
}

.detail-photo {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.detail-icon {
  width: 130px;
  height: 130px;
  object-fit: contain;
  mix-blend-mode: multiply;
}

.detail-cover .cond-pill {
  right: 10px;
  bottom: 10px;
}

.detail-info {
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-width: 0;
}

.detail-title {
  margin: 0;
  font-size: 19px;
  font-weight: 800;
  line-height: 1.4;
  color: var(--ink);
}

.detail-price {
  margin: 8px 0 12px;
  color: var(--price);
  font-size: 27px;
  font-weight: 800;
  line-height: 1.15;
  font-variant-numeric: tabular-nums;
}

.detail-price small {
  margin-right: 2px;
  font-size: 16px;
}

.detail-seller {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
  margin-bottom: 10px;
  font-size: 13px;
}

.detail-seller .p-avatar {
  width: 26px;
  height: 26px;
  font-size: 12px;
}

.detail-seller-name {
  font-weight: 700;
  color: #3f5c4c;
}

.verify {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  padding: 2px 8px 2px 5px;
  border-radius: var(--r-pill);
  background: var(--mint-soft);
  color: var(--mint-deep);
  font-size: 11px;
  font-weight: 700;
  white-space: nowrap;
}

.verify .el-icon {
  font-size: 12px;
}

.detail-tags {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.detail-cat {
  padding: 3px 11px;
  border-radius: var(--r-pill);
  background: #f2f8f0;
  color: #5a7565;
  font-size: 12px;
  font-weight: 700;
}

.detail-note {
  font-size: 11.5px;
  color: var(--muted);
}

.detail-facts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin: 0 0 14px;
}

.detail-facts > div {
  padding: 10px 14px;
  border-radius: 13px;
  background: #f5faf3;
}

.detail-facts dt {
  margin-bottom: 3px;
  font-size: 11.5px;
  font-weight: 600;
  color: var(--muted);
}

.detail-facts dd {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-desc-box {
  padding: 13px 15px;
  border-radius: 14px;
  background: #f8fbf6;
}

.detail-desc-box h4 {
  margin: 0 0 6px;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 0.5px;
  color: var(--mint-deep);
}

.detail-desc {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 1.8;
  font-size: 14px;
  color: var(--text);
}

.detail-hint {
  margin-top: 14px;
}

/* ================= 响应式 ================= */
@media (max-width: 1120px) {
  .home-grid {
    grid-template-columns: minmax(0, 1fr) 272px;
    gap: 16px;
  }

  .banner-copy h1 {
    font-size: 30px;
  }

  .card-grid {
    grid-template-columns: repeat(auto-fill, minmax(172px, 1fr));
    gap: 12px;
  }

  /* 窄侧栏时：热门分类图标缩小，4 个字分类名不被截断 */
  .hot-item {
    padding: 7px 6px;
    gap: 7px;
  }

  .hot-ico {
    width: 34px;
    height: 34px;
    border-radius: 10px;
  }

  .hot-ico img {
    width: 27px;
    height: 27px;
  }

  .hot-text b {
    font-size: 12.5px;
  }

  .hot-text small {
    font-size: 11px;
  }

  .promo-copy {
    left: 14px;
    max-width: 56%;
  }

  .promo-copy strong {
    font-size: 15.5px;
  }

  .promo-copy small {
    font-size: 10px;
  }
}

/* 竖屏平板 / 手机：单列，侧栏卡片按顺序穿插进主栏 */
@media (max-width: 980px) {
  .home-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
  }

  .col-main,
  .col-side {
    display: contents;
  }

  .banner { order: 1; }
  .side-user { order: 2; }
  .cat-row { order: 3; }
  .list-panel { order: 4; }
  .promo { order: 5; }
  .side-tips { order: 6; }
  .eco { order: 7; }

  /* 侧栏卡片在单列里直接铺满；毕业季卡做成横条但别太高 */
  .promo {
    height: 176px;
  }
}

@media (max-width: 720px) {
  .banner {
    height: 236px;
  }

  .banner-copy {
    left: 20px;
    top: 46%;
    max-width: 58%;
  }

  .banner-copy h1 {
    font-size: 24px;
  }

  .banner-wave {
    width: 140px;
    height: 9px;
    margin: 2px 0 12px 1px;
  }

  /* 手机上插画里的猫猫占右边，副标题会压到脸，只留主标题 + 按钮 */
  .banner-copy p {
    display: none;
  }

  .banner-cta {
    height: 34px;
    padding: 0 14px;
    font-size: 12.5px;
  }

  .cat-row {
    grid-template-columns: 1fr;
    gap: 12px;
  }

  .cat-all,
  .cat-hot {
    padding: 14px 14px 14px;
  }

  .cat-grid {
    gap: 4px;
  }

  .cat-ico {
    width: 50px;
    height: 50px;
    border-radius: 15px;
  }

  .cat-ico img {
    width: 40px;
    height: 40px;
  }

  .cat-name {
    font-size: 12px;
  }

  .list-panel {
    padding: 14px 10px 12px;
  }

  .list-head {
    gap: 8px;
  }

  .tabs {
    gap: 16px;
  }

  .tab {
    font-size: 14.5px;
  }

  /* 手机端：页签一行、状态下拉 + 重置按钮占满下一行 */
  .list-tools {
    width: 100%;
  }

  .status-select {
    flex: 1;
    width: auto;
  }

  .card-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
    padding: 12px 0 2px;
  }

  .p-body {
    padding: 9px 10px 10px;
  }

  .p-title {
    font-size: 13px;
    min-height: 36px;
  }

  .p-price {
    font-size: 17px;
  }

  .p-time .el-icon {
    display: none;
  }

  .p-time {
    font-size: 10.5px;
  }

  .p-seller .p-avatar {
    display: none;
  }

  .pager {
    justify-content: center;
    padding-top: 12px;
  }

  /* 手机端分页：只留总数 + 上下页 + 页码，避免横向溢出 */
  .pager :deep(.el-pagination__sizes),
  .pager :deep(.el-pagination__jump) {
    display: none;
  }

  .pager :deep(.el-pagination) {
    flex-wrap: wrap;
    justify-content: center;
    row-gap: 8px;
  }

  .detail-top {
    grid-template-columns: 1fr;
    gap: 12px;
  }

  .detail-cover {
    aspect-ratio: 16 / 10;
    max-height: 210px;
  }

  .detail-facts {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 420px) {
  .banner {
    height: 200px;
  }

  .banner-copy h1 {
    font-size: 21px;
  }
}
</style>
