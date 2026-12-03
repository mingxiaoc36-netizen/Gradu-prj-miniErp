<template>
  <div class="page-container dashboard">
    <!-- 欢迎横幅 -->
    <section class="welcome-banner">
      <div class="welcome-orbit orbit-a" aria-hidden="true" />
      <div class="welcome-orbit orbit-b" aria-hidden="true" />
      <div class="welcome-main">
        <p class="welcome-eyebrow">{{ todayText }}</p>
        <h1>{{ greeting }}，{{ userStore.realName || userStore.username || '管理员' }}</h1>
        <p class="welcome-sub">欢迎使用仓库管理系统，祝今天工作顺利。</p>
      </div>
      <div v-if="canViewInventory" class="welcome-side">
        <div class="welcome-kpi">
          <span>库存健康度</span>
          <b>{{ healthRate }}<small>%</small></b>
          <em>{{ lowStockList.length }} 个商品待补货</em>
        </div>
        <el-button class="welcome-btn" @click="router.push('/inventory')">查看实时库存</el-button>
      </div>
    </section>

    <!-- 四色统计卡 -->
    <section class="stat-grid">
      <div v-for="card in cards" :key="card.label" class="stat-card" :class="card.tone">
        <div class="stat-icon">
          <el-icon><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-body">
          <span class="stat-label">{{ card.label }}</span>
          <strong class="stat-value">{{ card.value }}</strong>
          <span class="stat-foot">{{ card.foot }}</span>
        </div>
      </div>
    </section>

    <section class="dash-grid" :class="{ single: !canViewInventory }">
      <!-- 低库存预警 -->
      <div v-if="canViewInventory" class="card-panel">
        <div class="panel-header">
          <div>
            <h3>低库存预警</h3>
            <p>当前库存低于最低库存阈值的电子商品</p>
          </div>
          <el-button link type="primary" @click="router.push('/inventory')">查看全部</el-button>
        </div>

        <el-table :data="lowStockList" v-loading="lowLoading" empty-text="暂无低库存商品">
          <el-table-column prop="productCode" label="商品编码" width="110" />
          <el-table-column prop="productName" label="商品名称" min-width="200" show-overflow-tooltip />
          <el-table-column prop="unitName" label="单位" width="70" align="center" />
          <el-table-column prop="quantity" label="当前库存" width="100" align="right">
            <template #default="{ row }">
              <span class="danger-text tabular-nums">{{ row.quantity }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="minimumQuantity" label="最低库存" width="100" align="right" />
          <el-table-column label="状态" width="90" align="center">
            <template #default>
              <el-tag type="danger" size="small">需补货</el-tag>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div class="dash-side">
        <!-- 快捷入口 -->
        <div class="card-panel">
          <div class="panel-header">
            <div>
              <h3>快捷入口</h3>
              <p>常用业务一键直达</p>
            </div>
          </div>
          <div class="quick-list">
            <button
              v-for="action in quickActions"
              :key="action.path"
              type="button"
              class="quick-item"
              @click="router.push(action.path)"
            >
              <span class="quick-icon" :class="action.tone">
                <el-icon><component :is="action.icon" /></el-icon>
              </span>
              <span class="quick-text">
                <b>{{ action.title }}</b>
                <small>{{ action.desc }}</small>
              </span>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </button>
          </div>
        </div>

        <!-- 系统说明 -->
        <div class="card-panel">
          <div class="panel-header">
            <div>
              <h3>系统说明</h3>
              <p>仓库管理系统</p>
            </div>
          </div>
          <p class="about-text">
            系统面向电子产品的仓储经营场景，覆盖采购、销售、库存和盘点全流程。
            默认采用单仓库、整单一次入出库；盘点期间整仓冻结，差异自动过账，保证库存数据可追溯。
          </p>
          <div class="about-tags">
            <span>采购入库</span>
            <span>销售出库</span>
            <span>库存预警</span>
            <span>盘点过账</span>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
/*
 * 统计看板：帝杰安智慧工厂欢迎页风格。
 * 数据逻辑保持不变：并行读取库存商品数、低库存列表、采购单总数、销售单总数；
 * 展示层改为欢迎横幅 + 四色统计卡 + 低库存预警 + 快捷入口。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getInventoryPage, getLowStock, getPurchasePage, getSalesPage } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const inventoryTotal = ref(0)
const lowStockList = ref<any[]>([])
const lowLoading = ref(false)
const purchaseTotal = ref(0)
const salesTotal = ref(0)

const canViewInventory = computed(() => userStore.permissions.includes('inventory'))

// ===== 欢迎语与日期 =====
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const todayText = computed(() => {
  const now = new Date()
  const week = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六'][now.getDay()]
  return `${now.getFullYear()} 年 ${now.getMonth() + 1} 月 ${now.getDate()} 日 · ${week}`
})

// 库存健康度：非低库存商品占比
const healthRate = computed(() => {
  if (!inventoryTotal.value) return 100
  const healthy = Math.max(inventoryTotal.value - lowStockList.value.length, 0)
  return Math.round((healthy / inventoryTotal.value) * 100)
})

// ===== 统计卡片（按权限展示） =====
const cards = computed(() =>
  [
    { label: '库存商品数', value: inventoryTotal.value, foot: '实时在库品类', icon: 'Box', tone: 'tone-blue', perm: 'inventory' },
    { label: '低库存商品', value: lowStockList.value.length, foot: '建议尽快补货', icon: 'Warning', tone: 'tone-amber', perm: 'inventory' },
    { label: '采购单总数', value: purchaseTotal.value, foot: '含草稿与在途', icon: 'ShoppingCart', tone: 'tone-green', perm: 'purchase' },
    { label: '销售单总数', value: salesTotal.value, foot: '含草稿与待出库', icon: 'Sell', tone: 'tone-violet', perm: 'sales' },
  ].filter((card) => userStore.permissions.includes(card.perm)),
)

// ===== 快捷入口（按权限过滤） =====
const quickActions = computed(() =>
  [
    { path: '/purchase', title: '采购管理', desc: '新建采购单与整单入库', icon: 'ShoppingCart', tone: 'tone-blue', perm: 'purchase' },
    { path: '/sales', title: '销售管理', desc: '销售开单与整单出库', icon: 'Sell', tone: 'tone-green', perm: 'sales' },
    { path: '/inventory', title: '库存管理', desc: '实时库存与流水追溯', icon: 'Box', tone: 'tone-amber', perm: 'inventory' },
    { path: '/stocktake', title: '盘点管理', desc: '整仓冻结盘点与过账', icon: 'List', tone: 'tone-violet', perm: 'stocktake' },
  ].filter((item) => userStore.permissions.includes(item.perm)),
)

// 加载看板统计：按当前用户权限决定请求哪些接口
async function loadStats() {
  lowLoading.value = true
  try {
    // 不同角色权限不同：无权限的统计接口直接跳过，避免 403 提示干扰看板
    const canInventory = userStore.permissions.includes('inventory')
    const canPurchase = userStore.permissions.includes('purchase')
    const canSales = userStore.permissions.includes('sales')
    const [inv, low, po, so] = await Promise.allSettled([
      canInventory ? getInventoryPage({ pageNum: 1, pageSize: 1 }) : Promise.resolve(null),
      canInventory ? getLowStock() : Promise.resolve(null),
      canPurchase ? getPurchasePage({ pageNum: 1, pageSize: 1 }) : Promise.resolve(null),
      canSales ? getSalesPage({ pageNum: 1, pageSize: 1 }) : Promise.resolve(null),
    ])
    if (inv.status === 'fulfilled' && inv.value) inventoryTotal.value = inv.value.data.total
    if (low.status === 'fulfilled' && low.value) lowStockList.value = low.value.data
    if (po.status === 'fulfilled' && po.value) purchaseTotal.value = po.value.data.total
    if (so.status === 'fulfilled' && so.value) salesTotal.value = so.value.data.total
  } finally {
    lowLoading.value = false
  }
}

onMounted(async () => {
  // 直接刷新页面时，权限是由主布局异步拉取的，这里先等权限就绪再取数，
  // 否则会把「权限还没加载」误判成「无权限」，导致看板统计全是 0
  if (!userStore.permissions.length && userStore.token) {
    await userStore.fetchInfo().catch(() => {})
  }
  await loadStats()
})
</script>

<style scoped>
.dashboard {
  padding: 8px;
}

/* ==================== 欢迎横幅 ==================== */
.welcome-banner {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  align-items: center;
  justify-content: space-between;
  padding: 28px 32px;
  overflow: hidden;
  color: #fff;
  background: linear-gradient(120deg, #0b2fbd 0%, #1552ff 52%, #4a7bff 100%);
  border-radius: 8px;
}

.welcome-orbit {
  position: absolute;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 50%;
  pointer-events: none;
}

.orbit-a {
  top: -160px;
  right: -80px;
  width: 360px;
  height: 360px;
}

.orbit-b {
  right: 120px;
  bottom: -180px;
  width: 300px;
  height: 300px;
  background: radial-gradient(circle at 30% 30%, rgba(255, 255, 255, 0.14), transparent 62%);
}

.welcome-main {
  position: relative;
  min-width: 0;
}

.welcome-eyebrow {
  margin: 0 0 8px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.68);
  letter-spacing: 0.06em;
}

.welcome-main h1 {
  margin: 0 0 8px;
  font-size: 26px;
  font-weight: 600;
  line-height: 36px;
  letter-spacing: 0.01em;
}

.welcome-sub {
  margin: 0;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.74);
}

.welcome-side {
  position: relative;
  display: flex;
  gap: 16px;
  align-items: center;
}

.welcome-kpi {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 132px;
  padding: 12px 16px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 8px;
  backdrop-filter: blur(6px);
}

.welcome-kpi span {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.7);
}

.welcome-kpi b {
  font-size: 26px;
  font-weight: 600;
  line-height: 32px;
}

.welcome-kpi b small {
  margin-left: 1px;
  font-size: 13px;
  font-weight: 500;
}

.welcome-kpi em {
  font-size: 11px;
  font-style: normal;
  color: rgba(255, 255, 255, 0.64);
}

.welcome-btn {
  color: #1552ff;
  background: #fff;
  border-color: #fff;
}

.welcome-btn:hover,
.welcome-btn:focus {
  color: #0f46e0;
  background: #eef4ff;
  border-color: #eef4ff;
}

/* ==================== 统计卡 ==================== */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 8px;
}

.stat-card {
  display: flex;
  gap: 14px;
  align-items: center;
  padding: 18px;
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.stat-card:hover {
  border-color: var(--border-strong);
  box-shadow: 0 4px 12px -6px rgba(16, 24, 40, 0.12);
}

.stat-icon {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  font-size: 21px;
  border-radius: 10px;
}

.tone-blue .stat-icon,
.quick-icon.tone-blue {
  color: #1552ff;
  background: #eef4ff;
}

.tone-amber .stat-icon,
.quick-icon.tone-amber {
  color: #b54708;
  background: #fffaeb;
}

.tone-green .stat-icon,
.quick-icon.tone-green {
  color: #067647;
  background: #ecfdf3;
}

.tone-violet .stat-icon,
.quick-icon.tone-violet {
  color: #7c3aed;
  background: #f5f3ff;
}

.stat-body {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.stat-label {
  font-size: 12px;
  color: var(--text-secondary);
}

.stat-value {
  margin: 2px 0;
  font-size: 26px;
  font-weight: 600;
  line-height: 32px;
  color: var(--text-strong);
  font-variant-numeric: tabular-nums;
}

.stat-foot {
  font-size: 11px;
  color: var(--text-disabled);
}

/* ==================== 主体两栏 ==================== */
.dash-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) minmax(0, 1fr);
  gap: 8px;
}

.dash-side {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dash-grid.single {
  grid-template-columns: minmax(0, 1fr);
}

.panel-header {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 14px;
}

.panel-header h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  line-height: 22px;
  color: var(--text-strong);
}

.panel-header p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.danger-text {
  font-weight: 600;
  color: var(--danger);
}

/* ==================== 快捷入口 ==================== */
.quick-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.quick-item {
  display: flex;
  gap: 11px;
  align-items: center;
  width: 100%;
  padding: 10px;
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 1px solid transparent;
  border-radius: 6px;
  transition: background-color 0.15s, border-color 0.15s;
}

.quick-item:hover {
  background: var(--surface-subtle);
  border-color: var(--border-subtle);
}

.quick-icon {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-size: 17px;
  border-radius: 8px;
}

.quick-text {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.quick-text b {
  font-size: 13px;
  font-weight: 500;
  color: var(--text-strong);
}

.quick-text small {
  overflow: hidden;
  font-size: 11px;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.quick-arrow {
  flex-shrink: 0;
  font-size: 14px;
  color: var(--text-disabled);
}

.quick-item:hover .quick-arrow {
  color: var(--primary);
}

/* ==================== 系统说明 ==================== */
.about-text {
  padding: 12px;
  margin: 0;
  font-size: 12.5px;
  line-height: 1.8;
  color: var(--text-secondary);
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
}

.about-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 10px;
}

.about-tags span {
  padding: 2px 8px;
  font-size: 11px;
  color: var(--text-secondary);
  background: var(--surface-soft);
  border-radius: 999px;
}

/* ==================== 响应式 ==================== */
@media (max-width: 1280px) {
  .dash-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 720px) {
  .welcome-banner {
    padding: 22px 20px;
  }

  .welcome-main h1 {
    font-size: 21px;
    line-height: 30px;
  }

  .welcome-side {
    width: 100%;
    justify-content: space-between;
  }
}
</style>
