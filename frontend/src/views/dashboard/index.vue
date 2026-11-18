<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">统计看板</div>
        <div class="page-subtitle">仓库运营概况一览</div>
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="6" v-for="card in cards" :key="card.label">
        <div class="stat-card">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value">{{ card.value }}</div>
        </div>
      </el-col>
    </el-row>

    <div class="card-panel" style="margin-top: 16px">
      <div class="panel-header">
        <span class="panel-title">低库存预警</span>
        <el-button text type="primary" @click="router.push('/inventory')">查看全部库存</el-button>
      </div>
      <el-table :data="lowStockList" v-loading="lowLoading" empty-text="暂无低库存商品">
        <el-table-column prop="productCode" label="商品编码" width="120" />
        <el-table-column prop="productName" label="商品名称" min-width="180" />
        <el-table-column prop="unitName" label="单位" width="80" />
        <el-table-column prop="quantity" label="当前库存" width="110" align="right" />
        <el-table-column prop="minimumQuantity" label="最低库存" width="110" align="right" />
      </el-table>
    </div>

    <div class="card-panel" style="margin-top: 16px">
      <div class="panel-header">
        <span class="panel-title">系统说明</span>
      </div>
      <p class="desc">
        本系统面向小型仓库，实现采购、销售、库存和盘点的一体化管理。默认使用单仓库、整单一次入出库；
        盘点采用整仓冻结方式，保证库存数据安全可追溯。
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
/*
 * 统计看板页：仓库运营数据的只读概览，不产生任何业务单据。
 * 页面挂载时并行拉取 4 类统计数据：库存商品数、低库存预警列表、采购单总数、销售单总数；
 * 其中分页接口仅取 1 条记录，目的只是读取 total 总数，避免传输无关数据。
 * 低库存列表来自后端按"当前库存 < 最低库存"规则筛选的结果，用于提醒及时补货。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getInventoryPage, getLowStock, getPurchasePage, getSalesPage } from '@/api'

// ===== 路由 =====
const router = useRouter()

// ===== 统计数据 =====
const inventoryTotal = ref(0) // 库存商品总数（库存台账记录数）
const lowStockList = ref<any[]>([]) // 低于最低库存的商品列表
const lowLoading = ref(false) // 低库存表格的加载态
const purchaseTotal = ref(0) // 采购单总数
const salesTotal = ref(0) // 销售单总数

// ===== 统计卡片 =====
// 将各统计值组装成卡片配置，供模板 v-for 渲染
const cards = computed(() => [
  { label: '库存商品数', value: inventoryTotal.value },
  { label: '低库存商品', value: lowStockList.value.length },
  { label: '采购单总数', value: purchaseTotal.value },
  { label: '销售单总数', value: salesTotal.value },
])

/**
 * 页面挂载后并行加载所有统计数据。
 * 使用 Promise.all 发起 4 个请求，finally 中统一关闭加载态。
 */
onMounted(async () => {
  lowLoading.value = true
  try {
    const [inv, low, po, so] = await Promise.all([
      getInventoryPage({ pageNum: 1, pageSize: 1 }),
      getLowStock(),
      getPurchasePage({ pageNum: 1, pageSize: 1 }),
      getSalesPage({ pageNum: 1, pageSize: 1 }),
    ])
    inventoryTotal.value = inv.data.total
    lowStockList.value = low.data
    purchaseTotal.value = po.data.total
    salesTotal.value = so.data.total
  } finally {
    lowLoading.value = false
  }
})
</script>

<style scoped>
.stat-card {
  background: #ffffff;
  border: 1px solid var(--border);
  border-radius: 8px;
  padding: 20px;
}

.stat-label {
  font-size: 13px;
  color: var(--muted-foreground);
  margin-bottom: 8px;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  color: var(--foreground);
}

.panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel-title {
  font-size: 15px;
  font-weight: 600;
}

.desc {
  color: var(--muted-foreground);
  line-height: 1.8;
  margin: 0;
}
</style>
