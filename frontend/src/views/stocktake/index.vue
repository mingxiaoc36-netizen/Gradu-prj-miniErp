<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">盘点管理</div>
        <div class="page-subtitle">整仓冻结盘点、实盘录入、差异过账</div>
      </div>
      <el-button type="primary" @click="openCreate">新建盘点单</el-button>
    </div>

    <div class="card-panel">
      <div class="search-bar">
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="loadData">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="盘点中" value="COUNTING" />
          <el-option label="已完成" value="COMPLETED" />
          <el-option label="已取消" value="CANCELLED" />
        </el-select>
        <el-button type="primary" @click="loadData">查询</el-button>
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
            <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="doStart(row)">开始盘点</el-button>
            <el-button v-if="row.status === 'COUNTING'" link type="primary" @click="openInput(row)">录入实盘</el-button>
            <el-button v-if="row.status === 'COUNTING'" link type="primary" @click="doComplete(row)">完成</el-button>
            <el-button v-if="['DRAFT', 'COUNTING'].includes(row.status)" link type="danger" @click="doCancel(row)">取消</el-button>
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
              <span v-if="row.differenceQuantity !== null" :style="{ color: Number(row.differenceQuantity) > 0 ? '#16a34a' : (Number(row.differenceQuantity) < 0 ? '#ef4444' : '#71717a') }">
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getStocktakePage, getStocktakeDetail, createStocktake,
  startStocktake, inputStocktake, completeStocktake, cancelStocktake,
} from '@/api'

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ pageNum: 1, pageSize: 10, status: '' })

const createVisible = ref(false)
const createRemark = ref('')
const inputVisible = ref(false)
const inputItems = ref<any[]>([])
const currentId = ref<number | null>(null)
const detailVisible = ref(false)
const detail = ref<any>(null)

function statusText(status: string) {
  const map: Record<string, string> = { DRAFT: '草稿', COUNTING: '盘点中', COMPLETED: '已完成', CANCELLED: '已取消' }
  return map[status] || status
}
function statusClass(status: string) {
  return 'status-' + status.toLowerCase()
}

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

function openCreate() {
  createRemark.value = ''
  createVisible.value = true
}

async function handleCreate() {
  try {
    await createStocktake({ remark: createRemark.value })
    ElMessage.success('盘点单已创建')
    createVisible.value = false
    loadData()
  } catch (e) {}
}

async function doStart(row: any) {
  await ElMessageBox.confirm('开始盘点后将冻结仓库，暂停出入库操作，确定开始吗？', '开始盘点', { type: 'warning' })
  try {
    await startStocktake(row.id, { version: row.version })
    ElMessage.success('盘点已开始，仓库已冻结')
    loadData()
  } catch (e) {}
}

async function openInput(row: any) {
  currentId.value = row.id
  const res = await getStocktakeDetail(row.id)
  inputItems.value = res.data.items.map((it: any) => ({
    ...it,
    actualQuantity: it.actualQuantity === null ? undefined : Number(it.actualQuantity),
  }))
  inputVisible.value = true
}

async function handleInput() {
  const items = inputItems.value
    .filter((it: any) => it.actualQuantity !== undefined && it.actualQuantity !== null)
    .map((it: any) => ({ itemId: it.id, actualQuantity: it.actualQuantity }))
  if (!items.length) {
    ElMessage.warning('请至少录入一条实盘数量')
    return
  }
  try {
    await inputStocktake(currentId.value!, { items })
    ElMessage.success('实盘已保存')
    inputVisible.value = false
    loadData()
  } catch (e) {}
}

async function doComplete(row: any) {
  await ElMessageBox.confirm('完成盘点将按差异调整库存并解除冻结，确定完成吗？', '完成盘点', { type: 'warning' })
  try {
    await completeStocktake(row.id, { version: row.version })
    ElMessage.success('盘点完成，差异已过账')
    loadData()
  } catch (e) {}
}

async function doCancel(row: any) {
  const { value } = await ElMessageBox.prompt('请输入取消原因', '取消盘点', { inputPlaceholder: '取消原因' })
  try {
    await cancelStocktake(row.id, { version: row.version, reason: value })
    ElMessage.success('盘点已取消，仓库已解冻')
    loadData()
  } catch (e) {}
}

async function openDetail(row: any) {
  const res = await getStocktakeDetail(row.id)
  detail.value = res.data
  detailVisible.value = true
}

onMounted(loadData)
</script>

<style scoped>
.create-tip {
  font-size: 12px;
  color: #d97706;
  background: #fffbeb;
  padding: 8px 12px;
  border-radius: 6px;
  margin-bottom: 4px;
}
</style>
