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
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getInventoryPage, getLowStock, getPurchasePage, getSalesPage } from '@/api'

const router = useRouter()
const inventoryTotal = ref(0)
const lowStockList = ref<any[]>([])
const lowLoading = ref(false)
const purchaseTotal = ref(0)
const salesTotal = ref(0)

const cards = computed(() => [
  { label: '库存商品数', value: inventoryTotal.value },
  { label: '低库存商品', value: lowStockList.value.length },
  { label: '采购单总数', value: purchaseTotal.value },
  { label: '销售单总数', value: salesTotal.value },
])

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
