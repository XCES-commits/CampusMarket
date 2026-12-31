<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, WarningFilled } from '@element-plus/icons-vue'
import { listMyOrders, cancelOrder, rejectOrder, confirmOrder, completeOrder } from '../api/order'
import { currentUser } from '../api/session'
import { formatTime } from '../utils/format'

/**
 * 我的订单（需要登录）：
 *   - 两个视角：我买到的（buyer）/ 我卖出的（seller）
 *   - 按状态显示可执行的操作（冻结契约第四节）：
 *       买家：待确认 → 取消订单；已确认 → 确认完成
 *       卖家：待确认 → 确认订单 / 拒绝订单
 *   - 按钮只是交互提示，真正的权限与状态校验全在后端（改 URL 直接调也绕不过去）
 *
 * 与 C 后端的对接口径：
 *   GET /api/orders/mine 的订单可能同时包含我买到的和我卖出的（契约只约定 status 参数）。
 *   因此前端用订单的 buyerId / sellerId 与当前登录用户 id 比对来判断视角（roleOf）；
 *   若返回的 VO 没带这两个 id，则退回用当前页签 role 判断，保证不因字段裁剪而白屏。
 */
const route = useRoute()
const router = useRouter()

const STATUS_OPTIONS = ['待确认', '已确认', '已完成', '已取消', '已拒绝']
const statusTagType = (status) => ({
  待确认: 'warning',
  已确认: 'primary',
  已完成: 'success',
  已取消: 'info',
  已拒绝: 'danger'
}[status] || 'info')

const role = ref(route.query.role === 'seller' ? 'seller' : 'buyer')
const statusFilter = ref('')
const orders = ref([])
const loading = ref(false)
const loadError = ref('')
const actingKey = ref('')

const ACTION_CONFIRM = {
  cancel: ['取消订单', '取消后商品会恢复在售，确定取消这笔订单吗？', 'warning'],
  reject: ['拒绝订单', '拒绝后商品会恢复在售，确定拒绝这笔订单吗？', 'warning'],
  confirm: ['确认订单', '确认后等待买家确认完成；确认之后买家不能再取消。确定确认吗？', 'info'],
  complete: ['确认完成', '确认已完成线下交易？订单将变为已完成、商品标记为已售出，不可撤销。', 'info']
}

const myId = computed(() => currentUser.value?.id ?? null)

// 我的订单列表：兼容后端返回数组或 PageResult（{ records: [...] }）两种形态
function normalizeList(raw) {
  if (Array.isArray(raw)) return raw
  if (raw && Array.isArray(raw.records)) return raw.records
  return []
}

// 这笔订单在我当前视角下是「买到的」还是「卖出的」
function roleOf(order) {
  const uid = myId.value
  if (uid != null && order) {
    const isBuyer = order.buyerId != null && Number(order.buyerId) === Number(uid)
    const isSeller = order.sellerId != null && Number(order.sellerId) === Number(uid)
    if (isBuyer && !isSeller) return 'buyer'
    if (isSeller && !isBuyer) return 'seller'
  }
  return role.value
}

// 展示字段兜底：不同 VO 可能叫 productTitle/title、priceSnapshot/price，取到哪个用哪个
function orderTitle(row) {
  return row.productTitle || row.title || (row.product && row.product.title) || `商品 #${row.productId ?? '?'}`
}

function orderProductStatus(row) {
  return row.productStatus || (row.product && row.product.status) || ''
}

function orderPrice(row) {
  const v = row.priceSnapshot ?? row.price ?? (row.product && row.product.price)
  return v == null || Number.isNaN(Number(v)) ? null : Number(v)
}

function orderBuyer(row) {
  return row.buyerNickname || row.buyerName || (row.buyerId != null ? `用户 #${row.buyerId}` : '—')
}

function orderSeller(row) {
  return row.sellerNickname || row.sellerName || (row.sellerId != null ? `用户 #${row.sellerId}` : '—')
}

async function fetchOrders() {
  loading.value = true
  loadError.value = ''
  try {
    const raw = await listMyOrders({ status: statusFilter.value || undefined, role: role.value })
    orders.value = normalizeList(raw).filter((o) => roleOf(o) === role.value)
  } catch (err) {
    loadError.value = err.message || '加载失败'
    orders.value = []
  } finally {
    loading.value = false
  }
}

function switchRole(next) {
  if (role.value === next) return
  role.value = next
  statusFilter.value = ''
  router.replace({ path: '/my-orders', query: { role: next } })
  fetchOrders()
}

function handleStatusChange() {
  fetchOrders()
}

function actionsOf(order) {
  const list = []
  const r = roleOf(order)
  if (r === 'buyer') {
    if (order.status === '待确认') list.push({ key: 'cancel', label: '取消订单', type: 'danger', plain: true })
    if (order.status === '已确认') list.push({ key: 'complete', label: '确认完成', type: 'primary' })
  } else if (order.status === '待确认') {
    list.push({ key: 'confirm', label: '确认订单', type: 'primary' })
    list.push({ key: 'reject', label: '拒绝订单', type: 'danger', plain: true })
  }
  return list
}

async function runAction(order, key) {
  const [title, message, type] = ACTION_CONFIRM[key]
  try {
    await ElMessageBox.confirm(message, title, {
      type,
      confirmButtonText: title,
      cancelButtonText: '再想想'
    })
  } catch {
    return
  }
  actingKey.value = `${order.id}:${key}`
  try {
    if (key === 'cancel') await cancelOrder(order.id)
    else if (key === 'reject') await rejectOrder(order.id)
    else if (key === 'confirm') await confirmOrder(order.id)
    else if (key === 'complete') await completeOrder(order.id)
    ElMessage.success(`${title}成功`)
  } catch (err) {
    ElMessage.error(err.message || '操作失败')
  } finally {
    actingKey.value = ''
    await fetchOrders()
  }
}

onMounted(fetchOrders)
</script>

<template>
  <div class="page">
    <section class="page-head">
      <div>
        <div class="page-eyebrow">MY ORDERS · 交易记录</div>
        <h1>我的订单</h1>
        <p class="muted">下单后商品会被锁定；卖家确认后由买家确认完成。每一步都只能由对应的人操作。</p>
      </div>
      <el-radio-group class="role-switch" :model-value="role" size="large" @change="switchRole">
        <el-radio-button value="buyer">我买到的</el-radio-button>
        <el-radio-button value="seller">我卖出的</el-radio-button>
      </el-radio-group>
    </section>

    <section class="panel toolbar">
      <div class="toolbar-left">
        <span class="muted">状态筛选</span>
        <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 140px" @change="handleStatusChange">
          <el-option v-for="s in STATUS_OPTIONS" :key="s" :label="s" :value="s" />
        </el-select>
        <el-button :icon="Refresh" @click="fetchOrders">刷新</el-button>
      </div>
      <span class="muted">共 {{ orders.length }} 笔订单</span>
    </section>

    <section v-if="loadError" class="panel error-state">
      <div class="error-art"><el-icon :size="30" color="#ef6a52"><WarningFilled /></el-icon></div>
      <p class="error-title">订单加载失败</p>
      <p class="muted">{{ loadError }}</p>
      <el-button type="primary" :icon="Refresh" @click="fetchOrders">重新加载</el-button>
    </section>

    <section v-else class="panel table-panel">
      <el-table
        :key="role"
        v-loading="loading"
        :data="orders"
        row-key="id"
      >
        <el-table-column prop="id" label="订单号" width="64" />
        <el-table-column label="商品" min-width="160">
          <template #default="{ row }">
            <div class="cell-title">{{ orderTitle(row) }}</div>
            <div class="goods-status">
              <el-tag size="small" effect="plain" :type="orderProductStatus(row) === '已售出' ? 'info' : (orderProductStatus(row) === '已锁定' ? 'warning' : 'success')">
                商品当前：{{ orderProductStatus(row) || '—' }}
              </el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="成交价" width="92" align="right">
          <template #default="{ row }">
            <span class="price">¥{{ orderPrice(row) == null ? '—' : orderPrice(row).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <!-- 只显示“交易对方”：我买到的看卖家，我卖出的看买家，省一列更清爽 -->
        <el-table-column v-if="role === 'buyer'" label="卖家" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ orderSeller(row) }}</template>
        </el-table-column>
        <el-table-column v-else label="买家" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ orderBuyer(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="96" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="light" round>{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="留言" min-width="88" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.remark">{{ row.remark }}</span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="172">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="176">
          <template #default="{ row }">
            <template v-if="actionsOf(row).length">
              <el-button
                v-for="act in actionsOf(row)"
                :key="act.key"
                :type="act.type"
                :plain="act.plain"
                size="small"
                :loading="actingKey === `${row.id}:${act.key}`"
                :disabled="!!actingKey && actingKey !== `${row.id}:${act.key}`"
                @click="runAction(row, act.key)"
              >{{ act.label }}</el-button>
            </template>
            <span v-else class="muted">无需操作</span>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty
            :description="role === 'buyer' ? '你还没有买过东西，去商品市场逛逛吧' : '你卖出的订单会出现在这里'"
            :image-size="100"
          >
            <router-link to="/products">
              <el-button type="primary">去商品市场逛逛</el-button>
            </router-link>
          </el-empty>
        </template>
      </el-table>
    </section>
  </div>
</template>

<style scoped>
/* 角色切换：薄荷绿胶囊分段按钮 */
.role-switch {
  position: relative;
  z-index: 1;
  display: inline-flex;
  gap: 8px;
}

.role-switch :deep(.el-radio-button__inner) {
  border: 1px solid var(--line-strong) !important;
  border-radius: var(--r-pill) !important;
  padding: 10px 22px;
  background: #fff;
  color: #5c756c;
  font-weight: 700;
  box-shadow: none !important;
}

.role-switch :deep(.el-radio-button__inner:hover) {
  color: var(--mint-deep);
}

.role-switch :deep(.el-radio-button.is-active .el-radio-button__inner) {
  background: linear-gradient(135deg, #58b673 0%, #3f9d5c 100%);
  border-color: transparent !important;
  color: #fff;
  box-shadow: 0 8px 18px rgba(23, 184, 132, 0.3) !important;
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.goods-status {
  margin-top: 4px;
}

.error-state {
  padding: 36px 20px;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.error-art {
  width: 68px;
  height: 68px;
  border-radius: 22px;
  background: var(--coral-soft);
  display: grid;
  place-items: center;
}

.error-title {
  margin: 4px 0 0;
  font-weight: 800;
  color: var(--ink);
}
</style>
