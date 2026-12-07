<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">库存管理</div>
        <div class="page-subtitle">实时库存、低库存预警、库存流水追踪</div>
      </div>
    </div>

    <div class="card-panel">
      <!-- 工具栏：视图切换 + 筛选合并为一行 -->
      <div class="list-toolbar">
        <div class="status-tabs" role="tablist" aria-label="库存视图切换">
          <button
            type="button"
            role="tab"
            class="status-tab"
            :class="{ 'is-active': activeTab === 'stock' }"
            :aria-selected="activeTab === 'stock'"
            @click="activeTab = 'stock'"
          >
            实时库存
          </button>
          <button
            type="button"
            role="tab"
            class="status-tab"
            :class="{ 'is-active': activeTab === 'record' }"
            :aria-selected="activeTab === 'record'"
            @click="activeTab = 'record'"
          >
            库存流水
          </button>
        </div>

        <!-- 实时库存筛选 -->
        <div v-if="activeTab === 'stock'" class="search-bar">
          <div class="filter-item">
            <label>商品</label>
            <el-input v-model="stockQuery.keyword" placeholder="商品编码 / 名称" clearable @keyup.enter="loadStock" />
          </div>
          <el-checkbox v-model="stockQuery.lowStock" @change="loadStock">仅看低库存</el-checkbox>
          <div class="filter-actions">
            <el-button type="primary" @click="loadStock">
              <el-icon><Search /></el-icon>
              <span>查询</span>
            </el-button>
          </div>
        </div>

        <!-- 库存流水筛选 -->
        <div v-else class="search-bar">
          <div class="filter-item">
            <label>业务类型</label>
            <el-select v-model="recordQuery.bizType" placeholder="全部类型" clearable @change="loadRecord">
              <el-option label="采购入库" value="PURCHASE_IN" />
              <el-option label="销售出库" value="SALES_OUT" />
              <el-option label="盘点调整" value="STOCKTAKE_ADJUST" />
            </el-select>
          </div>
          <div class="filter-item">
            <label>商品</label>
            <el-select v-model="recordQuery.productId" placeholder="全部商品" clearable filterable @change="loadRecord">
              <el-option v-for="p in products" :key="p.id" :label="p.productName" :value="p.id" />
            </el-select>
          </div>
          <div class="filter-actions">
            <el-button type="primary" @click="loadRecord">
              <el-icon><Search /></el-icon>
              <span>查询</span>
            </el-button>
          </div>
        </div>
      </div>

      <!-- 实时库存 -->
      <div v-if="activeTab === 'stock'" class="inventory-pane">
        <el-table :data="stockList" v-loading="stockLoading">
          <el-table-column prop="productCode" label="编码" width="100" class-name="tabular" />
          <el-table-column prop="productName" label="商品名称" min-width="160" show-overflow-tooltip />
          <el-table-column prop="categoryName" label="分类" width="112" show-overflow-tooltip />
          <el-table-column label="当前库存" width="100" align="right" class-name="tabular">
            <template #default="{ row }">
              <span :class="{ 'stock-low': isLow(row) }">{{ row.quantity }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="minimumQuantity" label="最低库存" width="100" align="right" class-name="tabular" />
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="isLow(row) ? 'danger' : 'success'" size="small">{{ isLow(row) ? '低库存' : '正常' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button v-if="hasPerm('inventory')" link type="primary" @click="openMinimum(row)">设置最低库存</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-wrap">
          <el-pagination v-model:current-page="stockQuery.pageNum" v-model:page-size="stockQuery.pageSize" :total="stockTotal"
            layout="total, prev, pager, next" @current-change="loadStock" />
        </div>
      </div>

      <!-- 库存流水 -->
      <div v-else class="inventory-pane">
        <el-table :data="recordList" v-loading="recordLoading">
          <el-table-column prop="occurredAt" label="时间" width="180" class-name="tabular" />
          <el-table-column label="类型" width="110" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="bizTypeTag(row.bizType)">{{ bizTypeText(row.bizType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="productName" label="商品" min-width="150" show-overflow-tooltip />
          <el-table-column prop="bizOrderNo" label="来源单号" min-width="160" show-overflow-tooltip />
          <el-table-column prop="beforeQuantity" label="变动前" width="90" align="right" class-name="tabular" />
          <el-table-column label="变动量" width="90" align="right" class-name="tabular">
            <template #default="{ row }">
              <span :style="{ color: Number(row.changeQuantity) > 0 ? 'var(--success-strong)' : 'var(--danger-strong)' }">
                {{ Number(row.changeQuantity) > 0 ? '+' : '' }}{{ row.changeQuantity }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="afterQuantity" label="变动后" width="90" align="right" class-name="tabular" />
          <el-table-column prop="operatorName" label="操作人" width="110" />
        </el-table>

        <div class="pagination-wrap">
          <el-pagination v-model:current-page="recordQuery.pageNum" v-model:page-size="recordQuery.pageSize" :total="recordTotal"
            layout="total, prev, pager, next" @current-change="loadRecord" />
        </div>
      </div>
    </div>

    <!-- 设置最低库存 -->
    <el-dialog v-model="minDialog" title="设置最低库存" width="400px">
      <p style="margin-top: 0">商品：<b>{{ currentRow?.productName }}</b>（当前库存 {{ currentRow?.quantity }} {{ currentRow?.unitName }}）</p>
      <el-input-number v-model="minQuantity" :min="0" :precision="3" style="width: 100%" />
      <template #footer>
        <el-button @click="minDialog = false">取消</el-button>
        <el-button type="primary" @click="handleSetMinimum">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/*
 * 库存管理页：只读展示两个维度的数据，并提供唯一的写操作——设置最低库存预警线。
 * ① 实时库存：来自库存台账，当前库存由采购入库/销售出库/盘点差异过账共同驱动；
 *    当"当前库存 ≤ 最低库存且最低库存 > 0"时标记为低库存（isLow），提醒及时补货。
 * ② 库存流水：每次库存变动都会记一条不可修改的流水（变动前/变动量/变动后/来源单号），用于追溯。
 * 本页不直接增减库存，库存变化只由采购入库、销售出库、盘点完成三个业务动作产生。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getInventoryPage, getRecordPage, setMinimum, getProductList } from '@/api'
import { usePermission } from '@/utils/permission'

const { hasPerm } = usePermission()

// ===== 页面状态 =====
const activeTab = ref('stock') // 当前视图：stock=实时库存，record=库存流水
const products = ref<any[]>([]) // 商品列表，供流水页的商品筛选下拉使用

// ===== 实时库存列表 =====
const stockLoading = ref(false)
const stockList = ref<any[]>([])
const stockTotal = ref(0)
const stockQuery = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '', lowStock: false })

// ===== 库存流水列表 =====
const recordLoading = ref(false)
const recordList = ref<any[]>([])
const recordTotal = ref(0)
const recordQuery = reactive<any>({ pageNum: 1, pageSize: 10, bizType: '', productId: null })

// ===== 设置最低库存弹窗 =====
const minDialog = ref(false)
const currentRow = ref<any>(null) // 当前正在设置预警线的库存行
const minQuantity = ref(0)

/** 判断是否低库存：最低库存需大于 0，且当前库存已降到阈值及以下 */
function isLow(row: any) {
  return Number(row.minimumQuantity) > 0 && Number(row.quantity) <= Number(row.minimumQuantity)
}

/** 流水业务类型 → 中文文案 */
function bizTypeText(type: string) {
  const map: Record<string, string> = { PURCHASE_IN: '采购入库', SALES_OUT: '销售出库', STOCKTAKE_ADJUST: '盘点调整' }
  return map[type] || type
}
/** 流水业务类型 → 标签颜色：入库绿、出库红、盘点调整橙 */
function bizTypeTag(type: string) {
  const map: Record<string, string> = { PURCHASE_IN: 'success', SALES_OUT: 'danger', STOCKTAKE_ADJUST: 'warning' }
  return (map[type] || 'info') as any
}

/** 加载实时库存列表（条件来自 stockQuery） */
async function loadStock() {
  stockLoading.value = true
  try {
    const res = await getInventoryPage(stockQuery)
    stockList.value = res.data.records
    stockTotal.value = res.data.total
  } finally {
    stockLoading.value = false
  }
}

/** 加载库存流水列表（条件来自 recordQuery） */
async function loadRecord() {
  recordLoading.value = true
  try {
    const res = await getRecordPage(recordQuery)
    recordList.value = res.data.records
    recordTotal.value = res.data.total
  } finally {
    recordLoading.value = false
  }
}

/** 打开"设置最低库存"弹窗：记录目标行并回填当前预警线 */
function openMinimum(row: any) {
  currentRow.value = row
  minQuantity.value = Number(row.minimumQuantity)
  minDialog.value = true
}

/** 保存最低库存：提交后刷新实时库存，使低库存标记立即更新 */
async function handleSetMinimum() {
  try {
    await setMinimum(currentRow.value.id, { minimumQuantity: minQuantity.value })
    ElMessage.success('设置成功')
    minDialog.value = false
    loadStock()
  } catch (e) {}
}

/** 页面挂载：同时加载实时库存、库存流水，并拉取商品列表供筛选 */
onMounted(async () => {
  loadStock()
  loadRecord()
  const res = await getProductList()
  products.value = res.data
})
</script>

<style scoped>
/* ===== 列表区：表格撑满剩余高度，分页固定底部 ===== */
.inventory-pane {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  min-height: 0;
}

.inventory-pane > .el-table {
  flex: 1 1 auto;
  height: auto;
  min-height: 0;
}

/* class-name 落在单元格上，等宽数字继续向下继承 */
.inventory-pane :deep(.el-table__cell.tabular) {
  font-variant-numeric: tabular-nums;
}

.inventory-pane .pagination-wrap {
  margin-top: 14px;
}

/* 低库存数字用警示色强调 */
.stock-low {
  font-weight: 600;
  color: var(--danger-strong);
}
</style>
