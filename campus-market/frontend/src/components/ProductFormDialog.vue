<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { MagicStick, Check, CircleCheck } from '@element-plus/icons-vue'
import { createProduct, updateProduct, listCategories } from '../api/product'
import { publishAssist } from '../api/ai'

/**
 * 商品发布 / 编辑弹窗（View 组件，被 ProductList 与 MyProductsView 复用）。
 *
 * 人工确认流程（AI 发布助手）：
 *   填基础信息 → 点「AI 生成描述」→ 后端返回建议（可能标 degraded 降级）
 *   → 在预览区编辑 → 点「确认采用」把建议写进表单 description
 *   → 用户再点「保存商品」才真正调用 POST/PUT /api/products。
 * AI 接口本身不写库；不点“确认采用”/“保存商品”，数据库不会有任何变化。
 */
const props = defineProps({
  modelValue: { type: Boolean, default: false },
  product: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue', 'saved'])

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})
const isEdit = computed(() => !!(props.product && props.product.id))

const formRef = ref()
const submitting = ref(false)
const categories = ref([])
const CONDITIONS = ['全新', '九成新', '八成新', '七成新', '六成新']

const form = reactive({
  title: '',
  categoryId: null,
  price: null,
  conditionLabel: '九成新',
  description: ''
})

function validatePrice(rule, value, callback) {
  if (value === null || value === undefined || value === '') {
    callback(new Error('请输入售价'))
  } else if (typeof value !== 'number' || Number.isNaN(value) || value <= 0) {
    callback(new Error('售价必须大于 0'))
  } else if (value > 99999999.99) {
    callback(new Error('售价不能超过 99999999.99 元'))
  } else if (!/^\d+(\.\d{1,2})?$/.test(String(value))) {
    callback(new Error('售价最多两位小数'))
  } else {
    callback()
  }
}

const rules = {
  title: [
    { required: true, message: '请输入商品名称', trigger: 'blur' },
    { min: 2, max: 100, message: '商品名称长度需为 2-100 个字符', trigger: 'blur' }
  ],
  categoryId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
  price: [{ validator: validatePrice, trigger: 'change' }],
  conditionLabel: [{ required: true, message: '请选择成色', trigger: 'change' }],
  description: [{ max: 500, message: '描述不能超过 500 个字符', trigger: 'blur' }]
}

// ---------------- AI 发布助手状态 ----------------
const REASON_TEXT = {
  AI_TIMEOUT: '模型响应超时',
  AI_DISABLED: '未配置 AI 密钥或服务未启用',
  AI_QUOTA: 'AI 服务额度不足',
  AI_INVALID_RESPONSE: '模型返回内容不符合约定格式',
  AI_ERROR: '模型调用失败'
}
const aiKeywords = ref('')
const aiLoading = ref(false)
const aiResult = ref(null)
const aiDraft = reactive({ description: '', tags: [] })
const aiTagInput = ref('')
const aiAdopted = ref(false)

const aiReasonText = computed(() => {
  const reason = aiResult.value?.reason
  return REASON_TEXT[reason] || reason || '未知原因'
})

function resetAi() {
  aiKeywords.value = ''
  aiLoading.value = false
  aiResult.value = null
  aiDraft.description = ''
  aiDraft.tags = []
  aiTagInput.value = ''
  aiAdopted.value = false
}

async function loadCategories() {
  if (categories.value.length) return
  try {
    categories.value = await listCategories()
  } catch (err) {
    ElMessage.error(err.message || '分类加载失败')
  }
}

// 弹窗打开时：加载分类、回填或清空表单、重置 AI 区域
watch(
  () => props.modelValue,
  (open) => {
    if (!open) return
    resetAi()
    loadCategories()
    if (isEdit.value) {
      Object.assign(form, {
        title: props.product.title || '',
        categoryId: props.product.categoryId ?? null,
        price: props.product.price != null ? Number(props.product.price) : null,
        conditionLabel: props.product.conditionLabel || '九成新',
        description: props.product.description || ''
      })
    } else {
      Object.assign(form, { title: '', categoryId: null, price: null, conditionLabel: '九成新', description: '' })
    }
    nextTick(() => formRef.value?.clearValidate())
  }
)

function normalizeTags(raw) {
  if (!Array.isArray(raw)) return []
  const seen = new Set()
  const out = []
  for (const item of raw) {
    const tag = String(item ?? '').trim()
    if (!tag || tag.length > 20 || seen.has(tag)) continue
    seen.add(tag)
    out.push(tag)
    if (out.length >= 5) break
  }
  return out
}

async function generateAi() {
  if (aiLoading.value) return
  // 先校验 AI 需要的基础字段，避免把明显不合法的输入发给后端
  try {
    await formRef.value.validateField(['title', 'categoryId', 'price', 'conditionLabel'])
  } catch {
    return
  }
  aiLoading.value = true
  aiAdopted.value = false
  try {
    const data = await publishAssist({
      title: form.title.trim(),
      categoryId: form.categoryId,
      price: form.price,
      conditionLabel: form.conditionLabel,
      keywords: aiKeywords.value.trim() || undefined
    })
    aiResult.value = data
    // 不直接信任响应：description 截到 500；tags 去空白/去重/单个≤20 字/最多 5 个，
    // 保证模板里 v-for 的 :key="tag" 不会重复（重复 key 会让删除标签时删错项）
    aiDraft.description = String(data.description || '').slice(0, 500)
    aiDraft.tags = normalizeTags(data.tags)
  } catch (err) {
    aiResult.value = null
    ElMessage.error(err.message || 'AI 生成失败，请稍后重试')
  } finally {
    aiLoading.value = false
  }
}

function removeTag(index) {
  aiDraft.tags.splice(index, 1)
}

function addTag() {
  const tag = aiTagInput.value.trim()
  if (!tag) return
  if (tag.length > 20) {
    ElMessage.warning('单个标签不能超过 20 个字符')
    return
  }
  if (aiDraft.tags.length >= 5) {
    ElMessage.warning('标签最多 5 个')
    return
  }
  if (aiDraft.tags.includes(tag)) {
    ElMessage.warning('标签不能重复')
    return
  }
  aiDraft.tags.push(tag)
  aiTagInput.value = ''
}

function adoptAi() {
  const desc = aiDraft.description.trim()
  if (!desc) {
    ElMessage.warning('建议描述为空，请先编辑或重新生成')
    return
  }
  if (desc.length > 500) {
    ElMessage.warning('描述不能超过 500 个字符')
    return
  }
  form.description = desc
  aiAdopted.value = true
  ElMessage.success('已填入商品描述，可继续修改后再保存')
  formRef.value?.clearValidate('description')
}

async function handleSubmit() {
  if (submitting.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    const payload = {
      title: form.title.trim(),
      categoryId: form.categoryId,
      price: form.price,
      conditionLabel: form.conditionLabel,
      description: form.description.trim() || null
    }
    if (isEdit.value) {
      await updateProduct(props.product.id, payload)
      ElMessage.success('商品已更新')
    } else {
      await createProduct(payload)
      ElMessage.success('商品发布成功')
    }
    emit('saved')
    visible.value = false
  } catch (err) {
    ElMessage.error(err.message || '保存失败，请稍后重试')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <el-dialog
    v-model="visible"
    :title="isEdit ? `编辑商品 #${product.id}` : '发布闲置'"
    width="720px"
    top="6vh"
    :close-on-click-modal="false"
    append-to-body
    class="product-form-dialog"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="86px" status-icon>
      <el-form-item label="商品名称" prop="title">
        <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="例如：九成新蓝牙耳机" />
      </el-form-item>

      <el-row :gutter="12">
        <el-col :xs="24" :sm="12">
          <el-form-item label="分类" prop="categoryId">
            <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
              <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12">
          <el-form-item label="成色" prop="conditionLabel">
            <el-select v-model="form.conditionLabel" placeholder="请选择成色" style="width: 100%">
              <el-option v-for="c in CONDITIONS" :key="c" :label="c" :value="c" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-form-item label="售价(元)" prop="price">
        <el-input-number
          v-model="form.price"
          :min="0.01"
          :max="99999999.99"
          :precision="2"
          :step="1"
          controls-position="right"
          placeholder="0.00"
          style="width: 220px"
        />
        <span class="muted price-tip">最多两位小数，必须大于 0</span>
      </el-form-item>

      <!--
        AI 发布助手插槽：预留 <slot name="ai-assist">。
        默认内容就是内置的「生成 → 预览 → 编辑 → 确认采用 → 保存」区域；
        父组件想换成自己的 AI 面板时，只要在 <ProductFormDialog> 里写
        <template #ai-assist> ... </template> 即可整体替换。
      -->
      <slot name="ai-assist">
        <div class="ai-box">
          <div class="ai-head">
            <el-icon class="ai-icon"><MagicStick /></el-icon>
            <strong>AI 发布助手</strong>
            <el-tag v-if="aiResult" :type="aiResult.degraded ? 'warning' : 'success'" size="small" effect="plain">
              {{ aiResult.degraded ? '降级模板' : 'AI 正常' }}
            </el-tag>
            <span class="muted">生成的是描述草稿，不会自动保存商品</span>
          </div>
          <ol class="ai-steps muted">
            <li :class="{ on: !aiResult }">1 生成</li>
            <li :class="{ on: aiResult && !aiAdopted }">2 预览并编辑</li>
            <li :class="{ on: aiAdopted }">3 确认采用</li>
            <li>4 点「{{ isEdit ? '保存修改' : '保存商品' }}」才落库</li>
          </ol>
          <div class="ai-row">
            <el-input
              v-model="aiKeywords"
              maxlength="100"
              placeholder="补充卖点 / 使用情况 / 交易方式（选填，最多 100 字，请勿填写隐私）"
              :disabled="aiLoading"
              @keyup.enter="generateAi"
            />
            <el-button type="primary" plain :icon="MagicStick" :loading="aiLoading" @click="generateAi">
              {{ aiResult ? '重新生成' : 'AI 生成描述' }}
            </el-button>
          </div>

          <template v-if="aiResult">
            <el-alert
              v-if="aiResult.degraded"
              type="warning"
              :closable="false"
              show-icon
              class="ai-alert"
              :title="`已使用离线模板（原因：${aiReasonText}）`"
              description="本次没有拿到模型结果，下面是按你填写的信息用本地模板生成的草稿，请检查修改后再采用。"
            >
              <template #default>
                <div class="degrade-meta">
                  <el-tag type="warning" size="small" effect="dark">降级</el-tag>
                  <span class="code-chip">{{ aiResult.reason }}</span>
                </div>
              </template>
            </el-alert>
            <el-alert
              v-else
              type="success"
              :closable="false"
              show-icon
              class="ai-alert"
              title="模型已生成建议，请检查、修改后点击「确认采用」"
            />

            <div class="ai-preview">
              <el-input
                v-model="aiDraft.description"
                type="textarea"
                :rows="3"
                maxlength="500"
                show-word-limit
                placeholder="AI 建议描述（可编辑）"
              />
              <div class="ai-tags">
                <span class="muted">建议标签：</span>
                <el-tag
                  v-for="(tag, index) in aiDraft.tags"
                  :key="tag"
                  closable
                  type="info"
                  effect="plain"
                  @close="removeTag(index)"
                >
                  {{ tag }}
                </el-tag>
                <template v-if="aiDraft.tags.length < 5">
                  <el-input
                    v-model="aiTagInput"
                    size="small"
                    maxlength="20"
                    placeholder="加标签"
                    class="tag-input"
                    @keyup.enter="addTag"
                  />
                  <el-button size="small" @click="addTag">添加</el-button>
                </template>
                <span v-else class="muted">（最多 5 个）</span>
              </div>
              <div class="ai-actions">
                <el-button type="success" :icon="Check" @click="adoptAi">确认采用（填入下方描述）</el-button>
                <span v-if="aiAdopted" class="adopted">
                  <el-icon><CircleCheck /></el-icon> 已填入表单，仍可手动修改
                </span>
                <span class="muted ai-note">标签仅作发布辅助提示，不随商品保存</span>
              </div>
            </div>
          </template>
        </div>
      </slot>

      <el-form-item label="商品描述" prop="description">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="4"
          maxlength="500"
          show-word-limit
          placeholder="介绍一下成色细节、使用情况、交易方式等（最多 500 字）"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :disabled="submitting" @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">
        {{ isEdit ? '保存修改' : '保存商品' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.price-tip {
  margin-left: 12px;
  font-size: 12px;
}

/* AI 发布助手：薄荷绿虚线卡片 */
.ai-box {
  margin: 0 0 18px 86px;
  padding: 16px;
  border-radius: 20px;
  border: 1.5px dashed #bfe3c6;
  background: linear-gradient(180deg, #f6fcf4 0%, #eef8ed 100%);
}

.ai-head {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 10px;
  flex-wrap: wrap;
  font-size: 13px;
}

.ai-head .muted {
  font-size: 12px;
}

/* 四步流程：小胶囊 */
.ai-steps {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 8px;
  margin: 0 0 10px;
  padding: 0;
  list-style: none;
  font-size: 12px;
}

.ai-steps li {
  padding: 3px 10px;
  border-radius: var(--r-pill);
  background: #e8f5e9;
  color: #5c7665;
  font-size: 11px;
  font-weight: 600;
}

.ai-steps li.on {
  background: var(--mint);
  color: #fff;
  font-weight: 700;
}

.degrade-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
}

.code-chip {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  padding: 1px 7px;
  border-radius: var(--r-pill);
  background: rgba(23, 54, 44, 0.07);
}

.ai-icon {
  color: var(--mint-strong);
}

.ai-row {
  display: flex;
  gap: 10px;
  align-items: center;
}

.ai-row .el-input {
  flex: 1;
}

.ai-alert {
  margin-top: 10px;
}

.ai-preview {
  margin-top: 10px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.ai-tags {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  font-size: 12px;
}

.tag-input {
  width: 110px;
}

.ai-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.adopted {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--mint-deep);
  font-size: 12px;
  font-weight: 600;
}

.ai-note {
  font-size: 12px;
  margin-left: auto;
}

@media (max-width: 640px) {
  .ai-box {
    margin-left: 0;
  }

  .ai-row {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
