<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">采购管理</div>
        <div class="page-subtitle">采购草稿、确认、整单入库</div>
      </div>
      <el-button v-if="hasPerm('purchase')" type="primary" @click="openAdd">新建采购单</el-button>
    </div>

    <div class="card-panel">
      <div class="list-toolbar">
        <div class="status-tabs">
          <button
            v-for="tab in statusTabs"
            :key="tab.value || 'ALL'"
            type="button"
            class="status-tab"
            :class="{ 'is-active': query.status === tab.value }"
            @click="changeStatus(tab.value)"
          >
            {{ tab.label }}
          </button>
        </div>

        <div class="search-bar">
          <div class="filter-item">
            <label>采购单号</label>
            <el-input v-model="query.keyword" placeholder="请输入采购单号" clearable @keyup.enter="loadData" />
          </div>
          <div class="filter-actions">
            <el-button type="primary" @click="loadData">
              <el-icon><Search /></el-icon>
              <span>查询</span>
            </el-button>
            <el-button @click="resetQuery">
              <el-icon><RefreshLeft /></el-icon>
              <span>重置</span>
            </el-button>
          </div>
        </div>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="orderNo" label="采购单号" min-width="180" />
        <el-table-column prop="supplierName" label="供应商" min-width="180" show-overflow-tooltip />
        <el-table-column prop="orderDate" label="单据日期" width="122" />
        <el-table-column prop="totalAmount" label="金额(¥)" width="116" align="right" class-name="tabular" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :class="statusClass(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'DRAFT' && hasPerm('purchase')" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'DRAFT' && hasPerm('purchase:confirm')" link type="primary" @click="doConfirm(row)">确认</el-button>
            <el-button v-if="row.status === 'CONFIRMED' && hasPerm('purchase:complete')" link type="primary" @click="doComplete(row)">入库</el-button>
            <el-button v-if="['DRAFT', 'CONFIRMED'].includes(row.status) && hasPerm('purchase:cancel')" link type="danger" @click="doCancel(row)">取消</el-button>
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next" @current-change="loadData" />
      </div>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑采购单' : '新建采购单'" width="860px" :close-on-click-modal="false">
      <el-form :model="form" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="供应商" required>
              <el-select v-model="form.supplierId" placeholder="请选择供应商" style="width: 100%">
                <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单据日期" required>
              <el-date-picker v-model="form.orderDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计到货日期">
              <el-date-picker v-model="form.expectedArrivalDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="备注">
              <el-input v-model="form.remark" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="detail-title">
        <span>商品明细</span>
        <el-button size="small" type="primary" @click="addItem">添加明细</el-button>
      </div>
      <el-table :data="form.items" border size="small">
        <el-table-column label="商品" min-width="240">
          <template #default="{ row }">
            <el-select v-model="row.productId" filterable placeholder="选择商品" style="width: 100%" @change="onProductChange(row)">
              <el-option v-for="p in products" :key="p.id" :label="`${p.productName}（${p.unitName}）`" :value="p.id">
                <div class="product-option">
                  <span class="product-option__name">{{ p.productName }}（{{ p.unitName }}）</span>
                  <span class="product-option__meta">
                    {{ p.productCode }}<template v-if="p.specification"> · {{ p.specification }}</template>
                  </span>
                </div>
              </el-option>
            </el-select>
            <div v-if="productOf(row)" class="line-meta">
              {{ productOf(row).productCode }}<template v-if="productOf(row).specification"> · {{ productOf(row).specification }}</template>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="160">
          <template #default="{ row }">
            <el-input-number v-model="row.quantity" :min="0.001" :precision="3" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="单价(¥)" width="160">
          <template #default="{ row }">
            <el-input-number v-model="row.unitPrice" :min="0" :precision="2" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="金额(¥)" width="110" align="right">
          <template #default="{ row }">
            <span class="tabular-nums">{{ lineAmount(row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" @click="form.items.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="total-row">合计金额：<b>¥{{ totalAmount }}</b></div>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存草稿</el-button>
      </template>
    </el-dialog>

    <!-- 完成回执 -->
    <CompletionReceiptDialog v-model="receiptVisible" :receipt="receipt" />

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="采购单详情" size="600px">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="采购单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :class="statusClass(detail.status)">{{ statusText(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="供应商">{{ detail.supplierName }}</el-descriptions-item>
          <el-descriptions-item label="单据日期">{{ detail.orderDate }}</el-descriptions-item>
          <el-descriptions-item label="预计到货">{{ detail.expectedArrivalDate || '-' }}</el-descriptions-item>
          <el-descriptions-item label="金额(¥)">{{ detail.totalAmount }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.createdByName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注">{{ detail.remark || '-' }}</el-descriptions-item>
        </el-descriptions>

        <h4 style="margin: 16px 0 8px">商品明细</h4>
        <el-table :data="detail.items" border size="small">
          <el-table-column prop="productName" label="商品" min-width="160" />
          <el-table-column prop="quantity" label="数量" width="90" align="right" />
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column prop="unitPrice" label="单价(¥)" width="90" align="right" />
          <el-table-column prop="lineAmount" label="金额(¥)" width="100" align="right" />
        </el-table>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
/*
 * 采购管理页：管理采购单从创建到入库的完整生命周期。
 * 状态流转：草稿(DRAFT) → 确认(CONFIRMED) → 整单入库(COMPLETED)；
 *           草稿或已确认状态下可取消 → CANCELLED（取消须填写原因）。
 * 操作权限随状态收敛：仅草稿可编辑/确认，仅已确认可入库，草稿与已确认可取消；终态只读。
 * 每次状态变更都携带 version 做乐观锁，防止多人同时操作相互覆盖。
 * 入库动作由后端"整单一次入库"：确认后明细不可再改，入库时批量增加库存台账并生成流水。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getPurchasePage, getPurchaseDetail, createPurchase, updatePurchase,
  confirmPurchase, completePurchase, cancelPurchase,
} from '@/api'
import { getSupplierList, getProductList } from '@/api'
import { lineAmount as calcLineAmount, totalAmount as calcTotalAmount, formatMoney } from '@/utils/money'
import { usePermission } from '@/utils/permission'
import CompletionReceiptDialog from '@/components/CompletionReceiptDialog.vue'

const { hasPerm } = usePermission()

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '', status: '' })

// ===== 状态标签栏（与列表联动筛选） =====
const statusTabs = [
  { label: '全部', value: '' },
  { label: '草稿', value: 'DRAFT' },
  { label: '已确认', value: 'CONFIRMED' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' },
]

/** 切换状态标签：重置到第一页并重新查询 */
function changeStatus(status: string) {
  query.status = status
  query.pageNum = 1
  loadData()
}

/** 重置筛选条件：清空关键字与状态，回到第一页 */
function resetQuery() {
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  loadData()
}

// ===== 下拉选项数据 =====
const suppliers = ref<any[]>([]) // 供应商列表，供表单选择
const products = ref<any[]>([]) // 商品列表，供明细选择并带出采购价

// ===== 弹窗与详情状态 =====
const dialogVisible = ref(false)
const detailVisible = ref(false)
const detail = ref<any>(null) // 详情抽屉中的采购单数据
const receipt = ref<any>(null) // 完成回执
const receiptVisible = ref(false)
const form = reactive<any>({ id: null, supplierId: null, orderDate: '', expectedArrivalDate: '', remark: '', items: [] })

// ===== 金额计算 =====
// 口径与后端一致：先逐行 HALF_UP 保留两位，再加总（方案 §5.1）。
// 不能写成"先累加未舍入乘积再 toFixed"，否则合计会与明细列相加差 1 分钱。
const totalAmount = computed(() => formatMoney(calcTotalAmount(form.items)))

/** 计算单行明细金额（数量 × 单价，HALF_UP 保留两位） */
function lineAmount(row: any) {
  return formatMoney(calcLineAmount(row.quantity, row.unitPrice))
}

/**
 * 生成一次编辑会话专用的幂等号：同一会话内重复提交（网络重试、连点保存）都复用同一个值，
 * 后端据此返回原单据而不是新建；保存成功后关闭弹窗即作废。
 */
function newClientRequestId() {
  return window.crypto?.randomUUID?.() ?? `cr-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

/** 状态码 → 中文文案映射 */
function statusText(status: string) {
  const map: Record<string, string> = { DRAFT: '草稿', CONFIRMED: '已确认', COMPLETED: '已完成', CANCELLED: '已取消' }
  return map[status] || status
}
/** 状态码 → CSS 类名映射（样式按 status-draft 等命名，配合不同标签颜色） */
function statusClass(status: string) {
  return 'status-' + status.toLowerCase()
}

/** 加载采购单分页列表（条件来自 query） */
async function loadData() {
  loading.value = true
  try {
    const res = await getPurchasePage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

/** 打开新建弹窗：重置表单，单据日期默认今天，并预生成幂等号 */
function openAdd(prefill?: { productId?: number; quantity?: number }) {
  Object.assign(form, {
    id: null, supplierId: null, orderDate: new Date().toISOString().slice(0, 10),
    expectedArrivalDate: '', remark: '', items: [], clientRequestId: newClientRequestId(),
  })
  // 从风险分析页带入的商品与建议量：只预填商品和数量，
  // 供应商与到货日期属于商务判断，留给用户自己选
  if (prefill?.productId) {
    form.items.push({ productId: prefill.productId, quantity: prefill.quantity || 1, unitPrice: 0 })
    const p = products.value.find((x: any) => x.id === prefill.productId)
    if (p) {
      const row = form.items[form.items.length - 1]
      row.unitPrice = Number(p.purchasePrice ?? 0)
    }
    form.remark = '依据库存风险分析建议生成'
  }
  dialogVisible.value = true
}

/** 打开编辑弹窗（仅草稿可用）：拉详情回填表单，并带上 version 供提交时乐观锁校验 */
async function openEdit(row: any) {
  const res = await getPurchaseDetail(row.id)
  const d = res.data
  Object.assign(form, {
    id: d.id, supplierId: d.supplierId, orderDate: d.orderDate,
    expectedArrivalDate: d.expectedArrivalDate, remark: d.remark, version: d.version,
    items: d.items.map((it: any) => ({ productId: it.productId, quantity: Number(it.quantity), unitPrice: Number(it.unitPrice) })),
  })
  dialogVisible.value = true
}

/** 添加一行空白商品明细（数量默认 1，单价默认 0） */
function addItem() {
  form.items.push({ productId: null, quantity: 1, unitPrice: 0 })
}

/** 选择商品后自动带出该商品的采购价作为单价，减少手工录入 */
function onProductChange(row: any) {
  const p = products.value.find((x) => x.id === row.productId)
  if (p) {
    row.unitPrice = Number(p.purchasePrice)
  }
}

/** 明细行当前选择的商品：用于在行内展示编码与规格，避免只看到名称时选错 SKU */
function productOf(row: any) {
  return products.value.find((p: any) => p.id === row.productId)
}

/** 保存草稿：校验必填项与明细完整性，按 form.id 决定新增或更新，成功后刷新列表 */
async function handleSave() {
  if (!form.supplierId) return ElMessage.warning('请选择供应商')
  if (!form.orderDate) return ElMessage.warning('请选择单据日期')
  if (!form.items.length) return ElMessage.warning('请添加商品明细')
  if (form.items.some((it: any) => !it.productId)) return ElMessage.warning('存在未选择商品的明细')

  const payload = {
    supplierId: form.supplierId,
    orderDate: form.orderDate,
    expectedArrivalDate: form.expectedArrivalDate,
    remark: form.remark,
    version: form.version,
    // 幂等号：后端据此识别"同一次创建的重试"，避免网络重试或连点产生两张草稿
    clientRequestId: form.id ? undefined : form.clientRequestId,
    items: form.items,
  }
  try {
    if (form.id) await updatePurchase(form.id, payload)
    else await createPurchase(payload)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

/** 确认单据（DRAFT → CONFIRMED）：二次确认后提交，确认后明细不可再修改 */
async function doConfirm(row: any) {
  await ElMessageBox.confirm(`确认采购单「${row.orderNo}」吗？确认后明细不可修改。`, '确认', { type: 'warning' })
  try {
    await confirmPurchase(row.id, { version: row.version })
    ElMessage.success('已确认')
    loadData()
  } catch (e) {}
}

/** 整单入库（CONFIRMED → COMPLETED）：后端增加库存台账并生成入库流水，返回完成回执 */
async function doComplete(row: any) {
  await ElMessageBox.confirm(`确认将采购单「${row.orderNo}」整单入库吗？`, '入库', { type: 'warning' })
  try {
    const res = await completePurchase(row.id, { version: row.version })
    // 回执里逐条明细都带库存流水 ID，可直接证明"一次入库只产生一次流水"
    receipt.value = res.data
    receiptVisible.value = true
    ElMessage.success('入库成功')
    loadData()
  } catch (e) {}
}

/** 取消单据（DRAFT/CONFIRMED → CANCELLED）：必须填写取消原因，提交后不可恢复 */
async function doCancel(row: any) {
  const { value } = await ElMessageBox.prompt('请输入取消原因', '取消单据', { inputPlaceholder: '取消原因' })
  try {
    await cancelPurchase(row.id, { version: row.version, reason: value })
    ElMessage.success('已取消')
    loadData()
  } catch (e) {}
}

/** 打开详情抽屉：拉取单据详情（含明细）用于查看，不提供编辑 */
async function openDetail(row: any) {
  const res = await getPurchaseDetail(row.id)
  detail.value = res.data
  detailVisible.value = true
}

/** 页面挂载：加载列表，并并行拉取供应商与商品下拉数据 */
const route = useRoute()

onMounted(async () => {
  loadData()
  const [s, p] = await Promise.all([getSupplierList(), getProductList()])
  suppliers.value = s.data
  products.value = p.data
  // 从风险分析页或 AI 助手跳转而来：带出商品与建议量，直接打开新建弹窗
  const pid = Number(route.query.productId)
  if ((route.query.from === 'analytics' || route.query.from === 'ai') && pid) {
    openAdd({ productId: pid, quantity: Number(route.query.quantity) || undefined })
  }
})
</script>

<style scoped>
.detail-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 8px 0;
  font-weight: 600;
}
.total-row {
  text-align: right;
  margin-top: 12px;
  font-size: 14px;
}
.total-row b {
  color: var(--el-color-primary);
  font-size: 16px;
}
/* 商品下拉：名称 + 编码/规格同排展示，区分同名 SKU */
.product-option {
  display: flex;
  gap: 8px;
  align-items: center;
  min-width: 0;
}
.product-option__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.product-option__meta {
  flex-shrink: 0;
  max-width: 45%;
  overflow: hidden;
  font-size: 12px;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}
/* 明细行内补充显示商品编码与规格 */
.line-meta {
  padding-left: 2px;
  margin-top: 4px;
  overflow: hidden;
  font-size: 12px;
  line-height: 16px;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
