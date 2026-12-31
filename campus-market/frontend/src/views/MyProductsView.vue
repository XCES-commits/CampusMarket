<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, EditPen, Delete, Download, WarningFilled, Refresh } from '@element-plus/icons-vue'
import { listMyProducts, deleteProduct, offShelfProduct } from '../api/product'
import ProductFormDialog from '../components/ProductFormDialog.vue'
import { formatTime } from '../utils/format'

/**
 * 我的商品（需要登录）：
 *   - 数据来自 GET /api/products/mine：后端只按 token 里的用户 id 查询，前端传什么 sellerId 都没用
 *   - 支持按状态筛选、分页、编辑、下架（仅 在售）、删除（在售 / 已下架）
 *   - 编辑复用 ProductFormDialog（里面同样带 AI 发布助手）
 */
const STATUS_OPTIONS = ['在售', '已锁定', '已售出', '已下架']
const statusTagType = (status) => ({
  在售: 'success',
  已锁定: 'warning',
  已售出: 'info',
  已下架: 'danger'
}[status] || 'info')

const rows = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const statusFilter = ref('')
const loading = ref(false)
const loadError = ref('')

const formVisible = ref(false)
const editing = ref(null)

async function fetchMine() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await listMyProducts({
      page: page.value,
      size: pageSize.value,
      status: statusFilter.value || undefined
    })
    rows.value = data.records || []
    total.value = data.total || 0
    const maxPage = Math.max(1, data.pages || 1)
    if (page.value > maxPage) {
      page.value = maxPage
      // 必须 await，否则外层 finally 会在内层请求返回前提前关掉 loading
      return await fetchMine()
    }
  } catch (err) {
    loadError.value = err.message || '加载失败'
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleStatusChange() {
  page.value = 1
  fetchMine()
}

function handleSizeChange(size) {
  pageSize.value = size
  page.value = 1
  fetchMine()
}

function openCreate() {
  editing.value = null
  formVisible.value = true
}

function openEdit(row) {
  editing.value = { ...row }
  formVisible.value = true
}

async function handleOffShelf(row) {
  try {
    await ElMessageBox.confirm(`确定下架「${row.title}」吗？下架后买家无法下单。`, '下架确认', {
      type: 'warning',
      confirmButtonText: '确认下架',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await offShelfProduct(row.id)
    ElMessage.success('已下架')
    await fetchMine()
  } catch (err) {
    ElMessage.error(err.message || '下架失败')
  }
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.title}」吗？`, '删除确认', {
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
    await fetchMine()
  } catch (err) {
    ElMessage.error(err.message || '删除失败')
  }
}

onMounted(fetchMine)
</script>

<template>
  <div class="page">
    <section class="page-head">
      <div>
        <div class="page-eyebrow">MY LISTINGS · 我的发布</div>
        <h1>我的商品</h1>
        <p class="muted">只显示你发布的商品。有进行中订单（已锁定）或已售出的商品不能删除、下架。</p>
      </div>
      <el-button type="warning" :icon="Plus" class="publish-btn" @click="openCreate">发布闲置</el-button>
    </section>

    <section class="panel toolbar">
      <div class="toolbar-left">
        <span class="muted">状态筛选</span>
        <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 140px" @change="handleStatusChange">
          <el-option v-for="s in STATUS_OPTIONS" :key="s" :label="s" :value="s" />
        </el-select>
        <el-button :icon="Refresh" @click="fetchMine">刷新</el-button>
      </div>
      <span class="muted">共 {{ total }} 件</span>
    </section>

    <section v-if="loadError" class="panel error-state">
      <div class="error-art"><el-icon :size="30" color="#ef6a52"><WarningFilled /></el-icon></div>
      <p class="error-title">我的商品加载失败</p>
      <p class="muted">{{ loadError }}</p>
      <el-button type="primary" :icon="Refresh" @click="fetchMine">重新加载</el-button>
    </section>

    <section v-else class="panel table-panel">
      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
      >
        <el-table-column prop="id" label="ID" width="64" />
        <el-table-column label="商品名称" min-width="240">
          <template #default="{ row }">
            <div class="cell-title">{{ row.title }}</div>
            <div class="cell-sub">{{ row.description || '暂无描述' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="分类" width="100">
          <template #default="{ row }">
            <el-tag type="info" effect="plain" round>{{ row.categoryName || '—' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="售价" width="110" align="right">
          <template #default="{ row }">
            <span class="price">¥{{ Number(row.price).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="conditionLabel" label="成色" width="86" />
        <el-table-column label="状态" width="92" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" effect="light" round>{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="172">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="230">
          <template #default="{ row }">
            <template v-if="row.status === '在售' || row.status === '已下架'">
              <el-button link type="primary" :icon="EditPen" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.status === '在售'" link type="warning" :icon="Download" @click="handleOffShelf(row)">下架</el-button>
              <el-button link type="danger" :icon="Delete" @click="handleDelete(row)">删除</el-button>
            </template>
            <span v-else class="muted">{{ row.status === '已锁定' ? '订单进行中' : '已售出，仅查看' }}</span>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="你还没有发布商品，发布一件闲置试试" :image-size="100">
            <el-button type="primary" :icon="Plus" @click="openCreate">发布闲置</el-button>
          </el-empty>
        </template>
      </el-table>

      <div v-if="!loading && rows.length" class="pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="pageSize"
          :total="total"
          :page-sizes="[5, 10, 20]"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="handleSizeChange"
          @current-change="fetchMine"
        />
      </div>
    </section>

    <ProductFormDialog v-model="formVisible" :product="editing" @saved="fetchMine" />
  </div>
</template>

<style scoped>
.publish-btn {
  font-weight: 800;
  padding: 0 18px;
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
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

.pager {
  display: flex;
  justify-content: flex-end;
  padding: 14px 12px 4px;
  overflow-x: auto;
}
</style>
