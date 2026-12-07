<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">盘点管理</div>
        <div class="page-subtitle">整仓冻结盘点、实盘录入、差异过账</div>
      </div>
      <el-button v-if="hasPerm('stocktake')" type="primary" @click="openCreate">新建盘点单</el-button>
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
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="stocktakeNo" label="盘点单号" min-width="180" />
        <el-table-column prop="stocktakeDate" label="盘点日期" width="120" />
        <el-table-column prop="createdByName" label="创建人" width="100" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" :class="statusClass(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="230" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'DRAFT' && hasPerm('stocktake:start')" link type="primary" @click="doStart(row)">开始盘点</el-button>
            <el-button v-if="row.status === 'COUNTING' && hasPerm('stocktake')" link type="primary" @click="openInput(row)">录入实盘</el-button>
            <el-button v-if="row.status === 'COUNTING' && hasPerm('stocktake:complete')" link type="primary" @click="doComplete(row)">完成</el-button>
            <el-button v-if="['DRAFT', 'COUNTING'].includes(row.status) && hasPerm('stocktake:cancel')" link type="danger" @click="doCancel(row)">取消</el-button>
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next" @current-change="loadData" />
      </div>
    </div>

    <!-- 新建盘点单 -->
    <el-dialog v-model="createVisible" title="新建盘点单" width="480px">
      <el-form label-width="80px">
        <el-form-item label="备注">
          <el-input v-model="createRemark" type="textarea" :rows="3" placeholder="请输入盘点说明（可选）" />
        </el-form-item>
      </el-form>
      <div class="create-tip">开始盘点后将冻结仓库，暂停一切入库、出库操作，直至盘点完成或取消。</div>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" @click="handleCreate">创建</el-button>
      </template>
    </el-dialog>

    <!-- 录入实盘 -->
    <el-dialog v-model="inputVisible" title="录入实盘数量" width="700px" :close-on-click-modal="false">
      <el-table :data="inputItems" border size="small" max-height="420">
        <el-table-column prop="productName" label="商品" min-width="180" />
        <el-table-column prop="bookQuantity" label="账面数量" width="110" align="right" />
        <el-table-column label="实盘数量" width="180">
          <template #default="{ row }">
            <el-input-number v-model="row.actualQuantity" :min="0" :precision="3" :placeholder="'未录入'" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column prop="unitName" label="单位" width="70" align="center" />
      </el-table>
      <template #footer>
        <el-button @click="inputVisible = false">关闭</el-button>
        <el-button type="primary" @click="handleInput">保存实盘</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <!-- 完成回执 -->
    <CompletionReceiptDialog v-model="receiptVisible" :receipt="receipt" />

    <el-drawer v-model="detailVisible" title="盘点单详情" size="680px">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="盘点单号">{{ detail.stocktakeNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :class="statusClass(detail.status)">{{ statusText(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="盘点日期">{{ detail.stocktakeDate }}</el-descriptions-item>
          <el-descriptions-item label="创建人">{{ detail.createdByName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</el-descriptions-item>
        </el-descriptions>

        <h4 style="margin: 16px 0 8px">盘点明细</h4>
        <el-table :data="detail.items" border size="small">
          <el-table-column prop="productName" label="商品" min-width="160" />
          <el-table-column prop="bookQuantity" label="账面" width="90" align="right" />
          <el-table-column label="实盘" width="90" align="right">
            <template #default="{ row }">{{ row.actualQuantity ?? '-' }}</template>
          </el-table-column>
          <el-table-column label="差异" width="90" align="right">
            <template #default="{ row }">
              <span v-if="row.differenceQuantity !== null" :style="{ color: Number(row.differenceQuantity) > 0 ? 'var(--success-strong)' : (Number(row.differenceQuantity) < 0 ? 'var(--danger-strong)' : 'var(--text-secondary)') }">
                {{ Number(row.differenceQuantity) > 0 ? '+' : '' }}{{ row.differenceQuantity }}
              </span>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
        </el-table>
      </template>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
/*
 * 盘点管理页：采用"整仓冻结"方式盘点，保证盘点期间库存不被出入库干扰。
 * 完整状态流转：
 *   草稿(DRAFT) --开始盘点(冻结仓库)--> 盘点中(COUNTING) --录入实盘--> 完成(差异过账并解冻) --> COMPLETED
 *   草稿或盘点中 --取消(填写原因)--> CANCELLED（同时解冻仓库）
 * 关键业务说明：
 *   - 开始盘点时后端冻结仓库，暂停一切采购入库/销售出库，仅盘点流程可操作；
 *   - 录入实盘只保存"实际清点数量"，账面数量取自冻结时的库存快照；
 *   - 完成盘点时按 实盘 - 账面 的差异批量调整库存台账（差异过账），并生成盘点调整流水，最后解冻；
 *   - 状态变更均带 version 做乐观锁，避免并发覆盖。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getStocktakePage, getStocktakeDetail, createStocktake,
  startStocktake, inputStocktake, completeStocktake, cancelStocktake,
} from '@/api'
import { usePermission } from '@/utils/permission'
import CompletionReceiptDialog from '@/components/CompletionReceiptDialog.vue'

const { hasPerm } = usePermission()

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ pageNum: 1, pageSize: 10, status: '' })

// ===== 状态标签栏（与列表联动筛选） =====
const statusTabs = [
  { label: '全部', value: '' },
  { label: '草稿', value: 'DRAFT' },
  { label: '盘点中', value: 'COUNTING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' },
]

/** 切换状态标签：重置到第一页并重新查询 */
function changeStatus(status: string) {
  query.status = status
  query.pageNum = 1
  loadData()
}

// ===== 新建盘点单弹窗 =====
const createVisible = ref(false)
const createRemark = ref('')
const createClientRequestId = ref('') // 一次创建会话专用的幂等号

// ===== 录入实盘弹窗 =====
const inputVisible = ref(false)
const inputItems = ref<any[]>([]) // 实盘录入行：含账面数量与用户填写的 actualQuantity
const currentId = ref<number | null>(null) // 当前正在录入的盘点单 id
const inputVersion = ref<number | null>(null) // 盘点单当前版本，保存实盘时必须回传

// ===== 完成回执 =====
const receipt = ref<any>(null)
const receiptVisible = ref(false)

// ===== 详情抽屉 =====
const detailVisible = ref(false)
const detail = ref<any>(null)

/** 状态码 → 中文文案映射 */
function statusText(status: string) {
  const map: Record<string, string> = { DRAFT: '草稿', COUNTING: '盘点中', COMPLETED: '已完成', CANCELLED: '已取消' }
  return map[status] || status
}
/** 状态码 → CSS 类名映射（样式按 status-draft 等命名，配合不同标签颜色） */
function statusClass(status: string) {
  return 'status-' + status.toLowerCase()
}

/** 加载盘点单分页列表（条件来自 query） */
async function loadData() {
  loading.value = true
  try {
    const res = await getStocktakePage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

/** 生成一次创建会话专用的幂等号，避免连点"创建"生成多张空盘点单 */
function newClientRequestId() {
  return window.crypto?.randomUUID?.() ?? `cr-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

/** 打开新建盘点单弹窗：清空备注并预生成幂等号 */
function openCreate() {
  createRemark.value = ''
  createClientRequestId.value = newClientRequestId()
  createVisible.value = true
}

/** 创建盘点单：初始状态为草稿，此时仓库尚未冻结 */
async function handleCreate() {
  try {
    await createStocktake({ remark: createRemark.value, clientRequestId: createClientRequestId.value })
    ElMessage.success('盘点单已创建')
    createVisible.value = false
    loadData()
  } catch (e) {}
}

/** 开始盘点（DRAFT → COUNTING）：二次确认后冻结仓库，期间暂停一切出入库 */
async function doStart(row: any) {
  await ElMessageBox.confirm('开始盘点后将冻结仓库，暂停出入库操作，确定开始吗？', '开始盘点', { type: 'warning' })
  try {
    await startStocktake(row.id, { version: row.version })
    ElMessage.success('盘点已开始，仓库已冻结')
    loadData()
  } catch (e) {}
}

/**
 * 打开"录入实盘"弹窗（仅盘点中可用）：拉取明细并预填已录入的实盘数量。
 * 注意：把后端的 null 转成 undefined，是为了让"未录入"与"录入了 0"区分开，
 * 这样 el-input-number 才会显示占位提示，handleInput 也能据此过滤掉未录入的行。
 */
async function openInput(row: any) {
  currentId.value = row.id
  const res = await getStocktakeDetail(row.id)
  // 版本号必须取自最新详情：列表行上的 version 可能已被别人的录入推进过
  inputVersion.value = res.data.version
  inputItems.value = res.data.items.map((it: any) => ({
    ...it,
    actualQuantity: it.actualQuantity === null ? undefined : Number(it.actualQuantity),
  }))
  inputVisible.value = true
}

/** 保存实盘：只提交已录入的明细（过滤未录入行），可重复调用逐步补全 */
async function handleInput() {
  const items = inputItems.value
    .filter((it: any) => it.actualQuantity !== undefined && it.actualQuantity !== null)
    .map((it: any) => ({ itemId: it.id, actualQuantity: it.actualQuantity }))
  if (!items.length) {
    ElMessage.warning('请至少录入一条实盘数量')
    return
  }
  try {
    // 携带 version：两人基于同一页面录入时，后提交者会收到冲突而不是静默覆盖
    await inputStocktake(currentId.value!, { version: inputVersion.value, items })
    ElMessage.success('实盘已保存')
    // 保存成功后版本已自增，重新拉一次详情，保证紧接着点"完成"用的是最新版本
    await refreshInputVersion()
    inputVisible.value = false
    loadData()
  } catch (e) {}
}

/** 保存实盘后刷新本地版本号，供后续"完成"使用 */
async function refreshInputVersion() {
  if (!currentId.value) return
  const res = await getStocktakeDetail(currentId.value)
  inputVersion.value = res.data.version
}

/** 完成盘点（COUNTING → COMPLETED）：按 实盘-账面 差异过账调整库存、生成流水并解冻仓库，返回完成回执 */
async function doComplete(row: any) {
  await ElMessageBox.confirm('完成盘点将按差异调整库存并解除冻结，确定完成吗？', '完成盘点', { type: 'warning' })
  try {
    const res = await completeStocktake(row.id, { version: row.version })
    // 回执中无差异明细的流水 ID 为空，可据此说明"无差异不产生零流水"
    receipt.value = res.data
    receiptVisible.value = true
    ElMessage.success('盘点完成，差异已过账')
    loadData()
  } catch (e) {}
}

/** 取消盘点（DRAFT/COUNTING → CANCELLED）：须填写原因；若已冻结则同时解冻，不做差异过账 */
async function doCancel(row: any) {
  const { value } = await ElMessageBox.prompt('请输入取消原因', '取消盘点', { inputPlaceholder: '取消原因' })
  try {
    await cancelStocktake(row.id, { version: row.version, reason: value })
    ElMessage.success('盘点已取消，仓库已解冻')
    loadData()
  } catch (e) {}
}

/**
 * 打开详情抽屉：展示账面/实盘/差异。
 * 差异列颜色在模板中判断：差异 > 0 绿色（盘盈）、< 0 红色（盘亏）、= 0 或 null 灰色。
 */
async function openDetail(row: any) {
  const res = await getStocktakeDetail(row.id)
  detail.value = res.data
  detailVisible.value = true
}

/** 页面挂载：加载盘点单列表 */
onMounted(loadData)
</script>

