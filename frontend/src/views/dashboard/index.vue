<template>
  <div class="page-container dashboard">
    <!-- 欢迎横幅 -->
    <section class="welcome-banner">
      <div class="welcome-orbit orbit-a" aria-hidden="true" />
      <div class="welcome-orbit orbit-b" aria-hidden="true" />
      <div class="welcome-main">
        <p class="welcome-eyebrow">{{ todayText }}</p>
        <h1>{{ greeting }}，{{ userStore.realName || userStore.username || '管理员' }}</h1>
        <p class="welcome-sub">
          统计区间 {{ period.start || '—' }} 至 {{ period.end || '—' }}（不含），
          数据时点 {{ asOf ? asOf.replace('T', ' ').slice(0, 19) : '—' }}
        </p>
      </div>
      <div class="welcome-side">
        <div class="welcome-kpi">
          <span>销售金额（区间内）</span>
          <b>{{ money(sales.amount) }}</b>
          <em>{{ momText(sales) }}</em>
        </div>
        <el-button class="welcome-btn" @click="router.push('/analytics/risk')">查看库存风险</el-button>
      </div>
    </section>

    <!-- 四色统计卡：全部来自统计服务，按 COMPLETED 与 completed_at 归集 -->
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

    <el-alert
      v-for="(w, i) in warnings"
      :key="i"
      :title="w"
      type="info"
      :closable="false"
      show-icon
      class="dash-alert"
    />

    <section class="dash-grid">
      <div class="dash-main">
        <!-- 日销售趋势：纯 CSS 柱状，不引入图表库 -->
        <div class="card-panel">
          <div class="panel-header">
            <div>
              <h3>销售金额趋势</h3>
              <p>按完成时间归入自然日，无单据的日期补 0</p>
            </div>
            <span class="unit-hint">单位：元</span>
          </div>
          <div class="trend-chart" v-loading="loading">
            <div v-for="p in daily" :key="p.date" class="trend-col" :title="`${p.date}　${money(p.salesAmount)} 元`">
              <div class="trend-bar" :style="{ height: barHeight(p.salesAmount) }" />
            </div>
          </div>
          <div class="trend-axis">
            <span>{{ daily[0]?.date }}</span>
            <span>{{ daily[daily.length - 1]?.date }}</span>
          </div>
        </div>

        <!-- 低库存与风险清单 -->
        <div class="card-panel">
          <div class="panel-header">
            <div>
              <h3>低库存与风险</h3>
              <p>库存不高于安全线（Q ≤ S）的商品，按风险等级排序</p>
            </div>
            <el-button link type="primary" @click="router.push('/analytics/risk')">查看全部</el-button>
          </div>
          <el-table :data="lowStockList" v-loading="loading" empty-text="暂无低库存商品" max-height="320">
            <el-table-column prop="productCode" label="商品编码" width="100" />
            <el-table-column prop="productName" label="商品名称" min-width="180" show-overflow-tooltip />
            <el-table-column prop="quantity" label="当前库存" width="90" align="right">
              <template #default="{ row }">
                <span class="danger-text tabular-nums">{{ row.quantity }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="minimumQuantity" label="安全库存" width="90" align="right" />
            <el-table-column label="30 天销量" width="95" align="right">
              <template #default="{ row }">{{ row.unitSales }}</template>
            </el-table-column>
            <el-table-column label="风险等级" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="levelOf(row.riskLevel).type" size="small">{{ levelOf(row.riskLevel).text }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </div>

      <div class="dash-side">
        <!-- 销量排行 -->
        <div class="card-panel">
          <div class="panel-header">
            <div>
              <h3>商品销量排行</h3>
              <p>按区间销量，数量按商品各自单位展示</p>
            </div>
          </div>
          <div v-if="!topProducts.length" class="empty-line">区间内暂无销售</div>
          <ol v-else class="rank-list">
            <li v-for="(item, index) in topProducts" :key="item.id">
              <span class="rank-no" :class="{ top: index < 3 }">{{ index + 1 }}</span>
              <span class="rank-name">{{ item.name }}</span>
              <span class="rank-num">{{ item.quantity }}<small>{{ item.unitName }}</small></span>
            </li>
          </ol>
        </div>

        <!-- 分类占比 -->
        <div class="card-panel">
          <div class="panel-header">
            <div>
              <h3>分类销售占比</h3>
              <p>按一级分类销售额计算</p>
            </div>
          </div>
          <div v-if="!categoryShare.length" class="empty-line">区间内暂无销售</div>
          <div v-for="c in categoryShare" :key="c.name" class="share-row">
            <div class="share-head">
              <span>{{ c.name }}</span>
              <b>{{ c.share }}%</b>
            </div>
            <div class="share-track">
              <div class="share-fill" :style="{ width: Math.min(Number(c.share), 100) + '%' }" />
            </div>
          </div>
        </div>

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
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
/*
 * 统计看板（方案 S2 + S3 的展示层）。
 * 数据全部来自统计服务，不再用分页接口拼总数：
 *   /analytics/overview        金额、单量、日序列、排行、分类占比
 *   /analytics/inventory-risk  低库存清单与风险等级
 * 页面上必须展示统计区间与数据时点，否则无法判断数字对应哪段时间。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getAnalyticsOverview, getInventoryRisk } from '@/api'
import { useUserStore } from '@/store/user'
import { formatMoney } from '@/utils/money'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const asOf = ref('')
const period = ref<{ start?: string; end?: string }>({})
const ruleVersion = ref('')
const warnings = ref<string[]>([])

const sales = ref<any>({ amount: 0, orderCount: 0, avgOrderAmount: null, momRate: null, hasBaseline: false })
const purchase = ref<any>({ amount: 0, orderCount: 0, avgOrderAmount: null, momRate: null, hasBaseline: false })
const daily = ref<any[]>([])
const topProducts = ref<any[]>([])
const categoryShare = ref<any[]>([])
const lowStockList = ref<any[]>([])

const canViewDashboard = computed(() => userStore.permissions.includes('dashboard'))

const LEVELS: Record<string, { text: string; type: any }> = {
  HIGH: { text: '高风险', type: 'danger' },
  MEDIUM: { text: '中风险', type: 'warning' },
  LOW: { text: '低风险', type: 'success' },
  DATA_INSUFFICIENT: { text: '数据不足', type: 'info' },
}

function levelOf(level: string) {
  return LEVELS[level] || { text: level || '—', type: 'info' }
}

function money(v: any) {
  return formatMoney(Number(v || 0))
}

function momText(party: any) {
  if (!party.hasBaseline || party.momRate === null || party.momRate === undefined) {
    return '无对比基准'
  }
  const rate = Number(party.momRate)
  return `环比 ${rate > 0 ? '+' : ''}${rate.toFixed(2)}%`
}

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

const cards = computed(() => [
  {
    label: '销售金额',
    value: money(sales.value.amount),
    foot: momText(sales.value),
    icon: 'Money',
    tone: 'tone-blue',
  },
  {
    label: '销售单量',
    value: String(sales.value.orderCount ?? 0),
    foot: sales.value.avgOrderAmount === null ? '区间内无已完成单据' : `单均 ${money(sales.value.avgOrderAmount)}`,
    icon: 'Sell',
    tone: 'tone-green',
  },
  {
    label: '采购金额',
    value: money(purchase.value.amount),
    foot: momText(purchase.value),
    icon: 'ShoppingCart',
    tone: 'tone-violet',
  },
  {
    label: '采购单量',
    value: String(purchase.value.orderCount ?? 0),
    foot: purchase.value.avgOrderAmount === null ? '区间内无已完成单据' : `单均 ${money(purchase.value.avgOrderAmount)}`,
    icon: 'Tickets',
    tone: 'tone-amber',
  },
])

const quickActions = computed(() =>
  [
    { path: '/purchase', title: '采购管理', desc: '新建采购单与整单入库', icon: 'ShoppingCart', tone: 'tone-blue', perm: 'purchase' },
    { path: '/sales', title: '销售管理', desc: '销售开单与整单出库', icon: 'Sell', tone: 'tone-green', perm: 'sales' },
    { path: '/inventory', title: '库存管理', desc: '实时库存与流水追溯', icon: 'Box', tone: 'tone-amber', perm: 'inventory' },
    { path: '/analytics/risk', title: '风险分析', desc: '缺货预测与采购建议', icon: 'TrendCharts', tone: 'tone-violet', perm: 'dashboard' },
  ].filter((item) => userStore.permissions.includes(item.perm)),
)

/** 柱高按区间最大值归一，最低留 2% 以便零值也能看见基线 */
const maxDaily = computed(() =>
  Math.max(...daily.value.map((p) => Number(p.salesAmount) || 0), 1),
)

function barHeight(amount: any) {
  const ratio = (Number(amount) || 0) / maxDaily.value
  return `${Math.max(ratio * 100, 2)}%`
}

async function loadStats() {
  loading.value = true
  try {
    const [overview, risk] = await Promise.allSettled([
      getAnalyticsOverview({ limit: 5 }),
      getInventoryRisk({ onlyLowStock: true, slowMovingDays: 60 }),
    ])
    if (overview.status === 'fulfilled') {
      const body = overview.value.data
      sales.value = body.data.sales
      purchase.value = body.data.purchase
      daily.value = body.data.daily || []
      topProducts.value = body.data.topProductsByQuantity || []
      categoryShare.value = body.data.categoryShare || []
      asOf.value = body.asOf
      period.value = body.period || {}
      ruleVersion.value = body.ruleVersion
      warnings.value = body.warnings || []
    }
    if (risk.status === 'fulfilled') {
      lowStockList.value = risk.value.data.data.lowStock || []
    }
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  // 直接刷新页面时权限由主布局异步拉取，先等权限就绪再取数，
  // 否则会把「权限还没加载」误判成「无权限」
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
  padding: 26px 30px;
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
  font-size: 24px;
  font-weight: 600;
  line-height: 34px;
}

.welcome-sub {
  margin: 0;
  font-size: 12.5px;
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
  min-width: 150px;
  padding: 12px 16px;
  background: rgba(255, 255, 255, 0.12);
  border: 1px solid rgba(255, 255, 255, 0.16);
  border-radius: 8px;
}

.welcome-kpi span {
  font-size: 11px;
  color: rgba(255, 255, 255, 0.7);
}

.welcome-kpi b {
  font-size: 22px;
  font-weight: 600;
  line-height: 30px;
  font-variant-numeric: tabular-nums;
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
  font-size: 24px;
  font-weight: 600;
  line-height: 30px;
  color: var(--text-strong);
  font-variant-numeric: tabular-nums;
}

.stat-foot {
  font-size: 11px;
  color: var(--text-disabled);
}

.dash-alert {
  margin: 0;
}

/* ==================== 主体两栏 ==================== */
.dash-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr);
  gap: 8px;
}

.dash-main,
.dash-side {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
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

.unit-hint {
  font-size: 11px;
  color: var(--text-disabled);
}

/* ==================== 趋势柱状 ==================== */
.trend-chart {
  display: flex;
  gap: 3px;
  align-items: flex-end;
  height: 150px;
  padding: 8px 4px 0;
  border-bottom: 1px solid var(--border-subtle);
}

.trend-col {
  display: flex;
  flex: 1;
  align-items: flex-end;
  height: 100%;
  min-width: 0;
}

.trend-bar {
  width: 100%;
  background: linear-gradient(180deg, #4a7bff, #1552ff);
  border-radius: 2px 2px 0 0;
  transition: opacity 0.15s;
}

.trend-col:hover .trend-bar {
  opacity: 0.72;
}

.trend-axis {
  display: flex;
  justify-content: space-between;
  padding-top: 6px;
  font-size: 11px;
  color: var(--text-disabled);
}

/* ==================== 排行与占比 ==================== */
.rank-list {
  padding: 0;
  margin: 0;
  list-style: none;
}

.rank-list li {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 7px 0;
  border-bottom: 1px dashed var(--border-subtle);
}

.rank-list li:last-child {
  border-bottom: none;
}

.rank-no {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  font-size: 11px;
  color: var(--text-secondary);
  background: var(--surface-soft);
  border-radius: 4px;
}

.rank-no.top {
  color: #fff;
  background: #1552ff;
}

.rank-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 12.5px;
  color: var(--text-strong);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rank-num {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-strong);
  font-variant-numeric: tabular-nums;
}

.rank-num small {
  margin-left: 2px;
  font-size: 11px;
  font-weight: 400;
  color: var(--text-secondary);
}

.share-row {
  margin-bottom: 10px;
}

.share-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
  font-size: 12px;
  color: var(--text-secondary);
}

.share-head b {
  font-weight: 600;
  color: var(--text-strong);
}

.share-track {
  height: 6px;
  overflow: hidden;
  background: var(--surface-soft);
  border-radius: 999px;
}

.share-fill {
  height: 100%;
  background: linear-gradient(90deg, #4a7bff, #1552ff);
  border-radius: 999px;
}

.empty-line {
  padding: 12px 0;
  font-size: 12px;
  color: var(--text-disabled);
  text-align: center;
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
