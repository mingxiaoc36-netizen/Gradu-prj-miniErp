<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <h2>库存风险分析</h2>
        <p class="page-sub">
          按提前期与在途到货逐日推演预计库存，判断哪些商品会在补货到货前断货
        </p>
      </div>
      <div class="header-actions">
        <el-input
          v-model="keyword"
          placeholder="搜索商品编码或名称"
          clearable
          style="width: 220px"
          @keyup.enter="load"
          @clear="load"
        />
        <el-checkbox v-model="onlyLowStock" @change="load">只看低库存</el-checkbox>
        <el-input-number
          v-model="slowMovingDays"
          :min="1"
          :max="180"
          :step="10"
          controls-position="right"
          style="width: 120px"
          @change="load"
        />
        <span class="slow-label">滞销天数</span>
        <el-button type="primary" :loading="loading" @click="load">刷新</el-button>
      </div>
    </div>

    <!-- 口径说明条：统计窗口、快照时点、规则版本，缺一不可 -->
    <div class="meta-bar">
      <span class="meta-item">
        <b>分析时点</b>{{ asOf ? asOf.replace('T', ' ').slice(0, 19) : '—' }}
      </span>
      <span class="meta-item">
        <b>销量窗口</b>{{ period.start || '—' }} 至 {{ period.end || '—' }}（不含）
      </span>
      <span class="meta-item">
        <b>可靠数据起点</b>{{ reliableStart || '—' }}
      </span>
      <span class="meta-item"><b>规则版本</b>{{ ruleVersion || '—' }}</span>
      <el-tooltip placement="bottom">
        <template #content>
          日均销量 = 30 天出库量 ÷ 30（含零销量日）；<br />
          提前期取自近 90 天同商品采购单的确认到入库耗时均值；<br />
          补货周期固定 7 天，覆盖期 = 提前期 + 7。
        </template>
        <span class="meta-help">口径说明</span>
      </el-tooltip>
    </div>

    <el-alert
      v-for="(w, i) in warnings"
      :key="i"
      :title="w"
      type="warning"
      :closable="false"
      show-icon
      class="warn-alert"
    />

    <!-- 汇总卡 -->
    <section class="risk-summary">
      <div v-for="card in summaryCards" :key="card.label" class="risk-card" :class="card.tone">
        <span class="risk-label">{{ card.label }}</span>
        <b class="risk-value">{{ card.value }}</b>
        <span class="risk-desc">{{ card.desc }}</span>
      </div>
    </section>

    <div class="card-panel">
      <el-table
        :data="items"
        v-loading="loading"
        row-key="productId"
        empty-text="暂无库存记录"
        class="risk-table"
      >
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="expand-box">
              <div class="expand-head">
                <span>
                  覆盖期 <b>{{ row.horizon }}</b> 个 24 小时（提前期 {{ row.leadTime }} 天 +
                  补货周期 7 天），预计首次缺货：第
                  <b>{{ row.firstNegativeBucket || '—' }}</b> 个 24 小时
                </span>
                <el-tag v-if="!row.observable" type="info" size="small">观测不足，投影仅供参考</el-tag>
              </div>
              <el-table :data="row.buckets" size="small" border max-height="260">
                <el-table-column prop="index" label="第几桶" width="80" align="center" />
                <el-table-column prop="beforeArrival" label="到货前预计库存" min-width="130" align="right">
                  <template #default="scope">
                    <span :class="{ 'danger-text': Number(scope.row.beforeArrival) < 0 }">
                      {{ scope.row.beforeArrival }}
                    </span>
                  </template>
                </el-table-column>
                <el-table-column prop="arrivals" label="桶末到货" min-width="100" align="right" />
                <el-table-column prop="afterArrival" label="到货后预计库存" min-width="130" align="right" />
                <el-table-column prop="shortage" label="累计缺口" min-width="100" align="right">
                  <template #default="scope">
                    <span v-if="Number(scope.row.shortage) > 0" class="danger-text">
                      {{ scope.row.shortage }}
                    </span>
                    <span v-else>—</span>
                  </template>
                </el-table-column>
              </el-table>
              <div class="expand-reasons">
                <p v-for="(r, i) in row.riskReasons" :key="'r' + i">· {{ r }}</p>
                <p v-for="(w, i) in row.warnings" :key="'w' + i" class="warn-text">! {{ w }}</p>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="商品" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div class="product-cell">
              <span class="product-code">{{ row.productCode }}</span>
              <span class="product-name">{{ row.productName }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="unitName" label="单位" width="70" align="center" />
        <el-table-column label="当前库存" width="100" align="right">
          <template #default="{ row }">
            <span :class="{ 'danger-text': row.lowStock }">{{ row.quantity }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="minimumQuantity" label="安全库存" width="100" align="right" />
        <el-table-column prop="unitSales" label="30 天销量" width="100" align="right" />
        <el-table-column label="可售天数" width="100" align="right">
          <template #default="{ row }">{{ row.coverDays === null ? '—' : row.coverDays }}</template>
        </el-table-column>
        <el-table-column label="提前期" width="110" align="center">
          <template #default="{ row }">
            <span>{{ row.leadTime }} 天</span>
            <el-tooltip v-if="row.leadTimeSource === 'DEFAULT'" content="无采购样本，按默认 5 天计算">
              <el-tag type="info" size="small" class="ml4">默认</el-tag>
            </el-tooltip>
            <el-tooltip v-else :content="`由 ${row.leadTimeSamples} 张已完成采购单实测得出`">
              <el-tag type="success" size="small" class="ml4">实测</el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="有效在途" width="100" align="right">
          <template #default="{ row }">
            <span>{{ row.inTransit }}</span>
            <el-tooltip
              v-if="row.overdueInTransit.length"
              :content="`${row.overdueInTransit.length} 张在途已逾期，不抵扣建议量`"
            >
              <el-tag type="danger" size="small" class="ml4">逾期 {{ row.overdueInTransit.length }}</el-tag>
            </el-tooltip>
          </template>
        </el-table-column>
        <el-table-column label="风险等级" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="levelOf(row.riskLevel).type" size="small" effect="dark">
              {{ levelOf(row.riskLevel).text }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openSuggestion(row)">采购建议</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 采购建议弹窗：展示计算依据，用户自行决定是否填入草稿 -->
    <el-dialog v-model="suggestionVisible" title="采购建议" width="680px">
      <div v-if="suggestion" class="suggest-box">
        <div class="suggest-head">
          <div>
            <h4>{{ suggestion.productName }}</h4>
            <p>{{ suggestion.productCode }} · {{ suggestion.unitName }}</p>
          </div>
          <el-tag :type="urgencyOf(suggestion.urgency).type" effect="dark">
            {{ urgencyOf(suggestion.urgency).text }}
          </el-tag>
        </div>

        <div class="suggest-grid">
          <div><span>当前库存 Q</span><b>{{ suggestion.quantity }}</b></div>
          <div><span>安全库存 S</span><b>{{ suggestion.minimumQuantity }}</b></div>
          <div><span>有效在途 I</span><b>{{ suggestion.inTransit }}</b></div>
          <div><span>提前期 L</span><b>{{ suggestion.leadTime }} 天</b></div>
          <div><span>覆盖期 H</span><b>{{ suggestion.horizon }} 天</b></div>
          <div><span>目标库存</span><b>{{ suggestion.targetStock ?? '—' }}</b></div>
        </div>

        <div class="suggest-result">
          <span>建议采购量 R</span>
          <b>{{ suggestion.suggestionQuantity === null ? '—' : suggestion.suggestionQuantity }}</b>
          <em>{{ suggestion.unitName }}</em>
        </div>

        <div class="suggest-reasons">
          <p v-for="(r, i) in suggestion.reasons" :key="i">· {{ r }}</p>
          <p v-for="(w, i) in suggestion.warnings" :key="'w' + i" class="warn-text">! {{ w }}</p>
        </div>

        <el-alert
          v-if="suggestion.suggestionQuantity !== null"
          type="info"
          :closable="false"
          show-icon
          title="建议量用于补足覆盖期总量，不代表能解决眼前缺货；请核对供应商与到货日期后保存草稿。"
        />
      </div>
      <template #footer>
        <el-button @click="suggestionVisible = false">关闭</el-button>
        <el-button
          type="primary"
          :disabled="!suggestion || suggestion.suggestionQuantity === null"
          @click="fillPurchaseDraft"
        >
          填入采购草稿
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/*
 * 库存风险分析页（方案 S3 + S4）。
 * 数据来源：/analytics/inventory-risk（逐品诊断与逐日投影）
 *          /analytics/purchase-suggestion（目标库存与建议量，只读）
 * 页面职责只有三件：把口径亮出来、把风险排出来、把建议讲清楚。
 * 不在这里做任何数值计算，所有数字都由后端给出，避免前后端口径分叉。
 */
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getInventoryRisk, getPurchaseSuggestion } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const items = ref<any[]>([])
const summary = ref<any>({ high: 0, medium: 0, low: 0, insufficient: 0, slowMoving: 0 })
const asOf = ref('')
const period = ref<{ start?: string; end?: string }>({})
const ruleVersion = ref('')
const reliableStart = ref('')
const warnings = ref<string[]>([])

const keyword = ref('')
const onlyLowStock = ref(false)
const slowMovingDays = ref(60)

const suggestionVisible = ref(false)
const suggestion = ref<any>(null)

const LEVELS: Record<string, { text: string; type: any }> = {
  HIGH: { text: '高风险', type: 'danger' },
  MEDIUM: { text: '中风险', type: 'warning' },
  LOW: { text: '低风险', type: 'success' },
  DATA_INSUFFICIENT: { text: '数据不足', type: 'info' },
}

const URGENCY: Record<string, { text: string; type: any }> = {
  URGENT: { text: '已缺货，需立即补货', type: 'danger' },
  NORMAL: { text: '需要补货', type: 'warning' },
  CHASE: { text: '只需催交', type: 'warning' },
  NONE: { text: '暂无需动作', type: 'success' },
}

function levelOf(level: string) {
  return LEVELS[level] || { text: level || '—', type: 'info' }
}

function urgencyOf(v: string) {
  return URGENCY[v] || { text: v || '—', type: 'info' }
}

const summaryCards = computed(() => [
  { label: '高风险', value: summary.value.high, desc: '补货到货前会断货', tone: 'tone-danger' },
  { label: '中风险', value: summary.value.medium, desc: '提前期内跌破安全线', tone: 'tone-warn' },
  { label: '低风险', value: summary.value.low, desc: '覆盖期内库存充足', tone: 'tone-ok' },
  { label: '数据不足', value: summary.value.insufficient, desc: '观测不足 30 天', tone: 'tone-muted' },
  { label: '滞销商品', value: summary.value.slowMoving, desc: `超过 ${slowMovingDays.value} 天未出库`, tone: 'tone-warn' },
])

async function load() {
  loading.value = true
  try {
    const res = await getInventoryRisk({
      keyword: keyword.value || undefined,
      onlyLowStock: onlyLowStock.value || undefined,
      slowMovingDays: slowMovingDays.value,
    })
    const body = res.data
    items.value = body.data.items || []
    summary.value = body.data.summary || summary.value
    asOf.value = body.asOf
    period.value = body.period || {}
    ruleVersion.value = body.ruleVersion
    reliableStart.value = body.data.reliableDataStart
    warnings.value = body.warnings || []
  } finally {
    loading.value = false
  }
}

async function openSuggestion(row: any) {
  const res = await getPurchaseSuggestion({ productId: row.productId })
  const list = res.data.data.items || []
  if (!list.length) {
    ElMessage.warning('没有获取到该商品的建议')
    return
  }
  suggestion.value = list[0]
  suggestionVisible.value = true
}

/**
 * 把建议带入采购草稿。只传商品与数量，供应商与到货日期由用户自行填写，
 * 因为这两项涉及商务判断，不能由统计结果代替。
 */
function fillPurchaseDraft() {
  if (!suggestion.value) return
  suggestionVisible.value = false
  router.push({
    path: '/purchase',
    query: {
      productId: String(suggestion.value.productId),
      quantity: String(suggestion.value.suggestionQuantity),
      from: 'analytics',
    },
  })
  ElMessage.success('已带入采购单，请补充供应商与预计到货日期后保存草稿')
}

onMounted(async () => {
  if (!userStore.permissions.length && userStore.token) {
    await userStore.fetchInfo().catch(() => {})
  }
  await load()
})
</script>

<style scoped>
.page-sub {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.header-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.slow-label {
  font-size: 12px;
  color: var(--text-secondary);
}

.meta-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  align-items: center;
  padding: 10px 14px;
  margin-bottom: 8px;
  font-size: 12px;
  color: var(--text-secondary);
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
}

.meta-item b {
  margin-right: 6px;
  font-weight: 500;
  color: var(--text-strong);
}

.meta-help {
  margin-left: auto;
  color: var(--primary);
  cursor: help;
}

.warn-alert {
  margin-bottom: 8px;
}

.risk-summary {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 8px;
  margin-bottom: 8px;
}

.risk-card {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 14px 16px;
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
}

.risk-label {
  font-size: 12px;
  color: var(--text-secondary);
}

.risk-value {
  font-size: 24px;
  font-weight: 600;
  line-height: 30px;
  color: var(--text-strong);
  font-variant-numeric: tabular-nums;
}

.risk-desc {
  font-size: 11px;
  color: var(--text-disabled);
}

.tone-danger {
  border-left: 3px solid var(--danger);
}

.tone-warn {
  border-left: 3px solid #d97706;
}

.tone-ok {
  border-left: 3px solid #067647;
}

.tone-muted {
  border-left: 3px solid var(--border-strong);
}

.product-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.product-code {
  font-size: 11px;
  color: var(--text-disabled);
}

.product-name {
  font-size: 13px;
  color: var(--text-strong);
}

.ml4 {
  margin-left: 4px;
}

.danger-text {
  font-weight: 600;
  color: var(--danger);
}

.expand-box {
  padding: 12px 16px;
  background: var(--surface-subtle);
}

.expand-head {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 12px;
  color: var(--text-secondary);
}

.expand-head b {
  color: var(--text-strong);
}

.expand-reasons {
  margin-top: 10px;
  font-size: 12px;
  line-height: 1.9;
  color: var(--text-secondary);
}

.expand-reasons p {
  margin: 0;
}

.warn-text {
  color: #b54708;
}

.suggest-box {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.suggest-head {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  justify-content: space-between;
}

.suggest-head h4 {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-strong);
}

.suggest-head p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.suggest-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.suggest-grid div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 10px 12px;
  background: var(--surface-subtle);
  border-radius: 6px;
}

.suggest-grid span {
  font-size: 11px;
  color: var(--text-secondary);
}

.suggest-grid b {
  font-size: 16px;
  font-weight: 600;
  color: var(--text-strong);
  font-variant-numeric: tabular-nums;
}

.suggest-result {
  display: flex;
  gap: 8px;
  align-items: baseline;
  padding: 14px 16px;
  background: #eef4ff;
  border-radius: 6px;
}

.suggest-result span {
  font-size: 12px;
  color: var(--text-secondary);
}

.suggest-result b {
  font-size: 26px;
  font-weight: 600;
  color: #1552ff;
  font-variant-numeric: tabular-nums;
}

.suggest-result em {
  font-size: 12px;
  font-style: normal;
  color: var(--text-secondary);
}

.suggest-reasons {
  font-size: 12px;
  line-height: 1.9;
  color: var(--text-secondary);
}

.suggest-reasons p {
  margin: 0;
}
</style>
