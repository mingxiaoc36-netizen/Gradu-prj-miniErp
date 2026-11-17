<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">销售管理</div>
        <div class="page-subtitle">销售草稿、确认、整单出库</div>
      </div>
      <el-button type="primary" @click="openAdd">新建销售单</el-button>
    </div>

    <div class="card-panel">
      <div class="search-bar">
        <el-input v-model="query.keyword" placeholder="销售单号" clearable style="width: 200px" @keyup.enter="loadData" />
        <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="loadData">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已确认" value="CONFIRMED" />
          <el-option label="已完成" value="COMPLETED" />
          <el-option label="已取消" value="CANCELLED" />
        </el-select>
        <el-button type="primary" @click="loadData">查询</el-button>
        <el-button @click="query.keyword = ''; query.status = ''; loadData()">重置</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="orderNo" label="销售单号" min-width="180" />
        <el-table-column prop="customerName" label="客户" min-width="180" show-overflow-tooltip />
        <el-table-column prop="orderDate" label="单据日期" width="110" />
        <el-table-column prop="totalAmount" label="金额(¥)" width="110" align="right" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :class="statusClass(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="doConfirm(row)">确认</el-button>
            <el-button v-if="row.status === 'CONFIRMED'" link type="primary" @click="doComplete(row)">出库</el-button>
            <el-button v-if="['DRAFT', 'CONFIRMED'].includes(row.status)" link type="danger" @click="doCancel(row)">取消</el-button>
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑销售单' : '新建销售单'" width="860px" :close-on-click-modal="false">
      <el-form :model="form" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="客户" required>
              <el-select v-model="form.customerId" placeholder="请选择客户" style="width: 100%">
                <el-option v-for="c in customers" :key="c.id" :label="c.customerName" :value="c.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单据日期" required>
              <el-date-picker v-model="form.orderDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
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
        <el-table-column label="商品" min-width="220">
          <template #default="{ row }">
            <el-select v-model="row.productId" filterable placeholder="选择商品" style="width: 100%" @change="onProductChange(row)">
              <el-option v-for="p in products" :key="p.id" :label="`${p.productName}（${p.unitName}）`" :value="p.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="150">
          <template #default="{ row }">
            <el-input-number v-model="row.quantity" :min="0.001" :precision="3" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="单价(¥)" width="150">
          <template #default="{ row }">
            <el-input-number v-model="row.unitPrice" :min="0" :precision="2" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="金额(¥)" width="110" align="right">
          <template #default="{ row }">
            {{ lineAmount(row) }}
          </template>
        </el-table-column>
        <el-table-column label="" width="60" align="center">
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

    <el-drawer v-model="detailVisible" title="销售单详情" size="600px">
      <template v-if="detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="销售单号">{{ detail.orderNo }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :class="statusClass(detail.status)">{{ statusText(detail.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="客户">{{ detail.customerName }}</el-descriptions-item>
          <el-descriptions-item label="单据日期">{{ detail.orderDate }}</el-descriptions-item>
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
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getSalesPage, getSalesDetail, createSales, updateSales,
  confirmSales, completeSales, cancelSales,
} from '@/api'
import { getCustomerList, getProductList } from '@/api'

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '', status: '' })

const customers = ref<any[]>([])
const products = ref<any[]>([])

const dialogVisible = ref(false)
const detailVisible = ref(false)
const detail = ref<any>(null)
const form = reactive<any>({ id: null, customerId: null, orderDate: '', remark: '', items: [] })

const totalAmount = computed(() => {
  return form.items.reduce((sum: number, it: any) => {
    return sum + (Number(it.quantity) || 0) * (Number(it.unitPrice) || 0)
  }, 0).toFixed(2)
})

function lineAmount(row: any) {
  return ((Number(row.quantity) || 0) * (Number(row.unitPrice) || 0)).toFixed(2)
}

function statusText(status: string) {
  const map: Record<string, string> = { DRAFT: '草稿', CONFIRMED: '已确认', COMPLETED: '已完成', CANCELLED: '已取消' }
  return map[status] || status
}
function statusClass(status: string) {
  return 'status-' + status.toLowerCase()
}

async function loadData() {
  loading.value = true
  try {
    const res = await getSalesPage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openAdd() {
  Object.assign(form, { id: null, customerId: null, orderDate: new Date().toISOString().slice(0, 10), remark: '', items: [] })
  dialogVisible.value = true
}

async function openEdit(row: any) {
  const res = await getSalesDetail(row.id)
  const d = res.data
  Object.assign(form, {
    id: d.id, customerId: d.customerId, orderDate: d.orderDate, remark: d.remark, version: d.version,
    items: d.items.map((it: any) => ({ productId: it.productId, quantity: Number(it.quantity), unitPrice: Number(it.unitPrice) })),
  })
  dialogVisible.value = true
}

function addItem() {
  form.items.push({ productId: null, quantity: 1, unitPrice: 0 })
}

function onProductChange(row: any) {
  const p = products.value.find((x) => x.id === row.productId)
  if (p) {
    row.unitPrice = Number(p.salePrice)
  }
}

async function handleSave() {
  if (!form.customerId) return ElMessage.warning('请选择客户')
  if (!form.orderDate) return ElMessage.warning('请选择单据日期')
  if (!form.items.length) return ElMessage.warning('请添加商品明细')
  if (form.items.some((it: any) => !it.productId)) return ElMessage.warning('存在未选择商品的明细')

  const payload = {
    customerId: form.customerId,
    orderDate: form.orderDate,
    remark: form.remark,
    version: form.version,
    items: form.items,
  }
  try {
    if (form.id) await updateSales(form.id, payload)
    else await createSales(payload)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

async function doConfirm(row: any) {
  await ElMessageBox.confirm(`确认销售单「${row.orderNo}」吗？确认后明细不可修改。`, '确认', { type: 'warning' })
  try {
    await confirmSales(row.id, { version: row.version })
    ElMessage.success('已确认')
    loadData()
  } catch (e) {}
}

async function doComplete(row: any) {
  await ElMessageBox.confirm(`确认将销售单「${row.orderNo}」整单出库吗？`, '出库', { type: 'warning' })
  try {
    await completeSales(row.id, { version: row.version })
    ElMessage.success('出库成功')
    loadData()
  } catch (e) {}
}

async function doCancel(row: any) {
  const { value } = await ElMessageBox.prompt('请输入取消原因', '取消单据', { inputPlaceholder: '取消原因' })
  try {
    await cancelSales(row.id, { version: row.version, reason: value })
    ElMessage.success('已取消')
    loadData()
  } catch (e) {}
}

async function openDetail(row: any) {
  const res = await getSalesDetail(row.id)
  detail.value = res.data
  detailVisible.value = true
}

onMounted(async () => {
  loadData()
  const [c, p] = await Promise.all([getCustomerList(), getProductList()])
  customers.value = c.data
  products.value = p.data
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
</style>
