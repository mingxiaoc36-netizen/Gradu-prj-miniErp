<template>
  <div class="ai-page">
    <!-- 页头：单行标题 + 口径 chip，不再用卡片包裹，避免与面包屑重复 -->
    <header class="ai-head">
      <span class="head-badge">
        <el-icon><MagicStick /></el-icon>
      </span>
      <div class="head-main">
        <h2>AI 助手</h2>
        <p>自然语言问库存、销量、风险与补货</p>
      </div>
      <div class="head-actions">
        <span v-if="asOf" class="meta-chip">
          <el-icon><Clock /></el-icon>{{ asOfText }}
        </span>
        <span v-if="ruleVersion" class="meta-chip">
          <el-icon><Tickets /></el-icon>规则 {{ ruleVersion }}
        </span>
        <el-button v-if="canViewAudit" class="new-chat" size="small" @click="openAudit">
          <el-icon><Document /></el-icon>调用日志
        </el-button>
        <el-button v-if="messages.length || loading" class="new-chat" size="small" :disabled="loading" @click="resetChat">
          <el-icon><Plus /></el-icon>新建对话
        </el-button>
      </div>
    </header>

    <!-- 对话主体 -->
    <section class="ai-body">
      <div ref="chatBox" class="chat" :class="{ 'chat-blank': !messages.length && !loading }">
        <!-- 空状态：四个场景入口，替代原来的一排胶囊 -->
        <div v-if="!messages.length && !loading" class="blank">
          <span class="blank-badge">
            <el-icon><MagicStick /></el-icon>
          </span>
          <h3>今天想了解仓库的哪一面？</h3>
          <p class="blank-sub">一句话提问，答案只引用系统实时数据，并标注数据时点与规则版本</p>
          <div class="scene-grid">
            <button v-for="s in scenes" :key="s.title" type="button" class="scene-card" @click="ask(s.q)">
              <span class="scene-icon">
                <el-icon><component :is="s.icon" /></el-icon>
              </span>
              <span class="scene-text">
                <b>{{ s.title }}</b>
                <em>{{ s.q }}</em>
              </span>
              <el-icon class="scene-arrow"><ArrowRight /></el-icon>
            </button>
          </div>
        </div>

        <div v-else class="chat-inner">
          <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
            <!-- 用户：右对齐浅色气泡 -->
            <div v-if="m.role === 'user'" class="user-bubble">{{ m.content }}</div>

            <!-- 助手：不套气泡，直接排文字，结构卡片自带边界 -->
            <div v-else class="answer">
              <div class="answer-head">
                <span class="bot-avatar">
                  <el-icon><MagicStick /></el-icon>
                </span>
                <b>AI 助手</b>
                <span class="answer-time">{{ m.time }}</span>
              </div>

              <!-- 取数过程：放在回答之前，可展开看工具明细 -->
              <div v-if="m.toolCalls && m.toolCalls.length" class="trace">
                <button type="button" class="trace-bar" @click="toggleTrace(m)">
                  <el-icon class="trace-ok"><CircleCheckFilled /></el-icon>
                  <span>已调用 {{ m.toolCalls.length }} 个只读数据源{{ totalSeconds(m) ? ' · ' + totalSeconds(m) : '' }}</span>
                  <span class="trace-toggle">
                    {{ m.traceOpen ? '收起' : '展开' }}
                    <el-icon><ArrowUp v-if="m.traceOpen" /><ArrowDown v-else /></el-icon>
                  </span>
                </button>
                <div v-if="m.traceOpen" class="trace-body">
                  <div v-for="(t, j) in m.toolCalls" :key="j" class="trace-row">
                    <div class="trace-line">
                      <span class="trace-name">{{ toolLabel(t.toolName) }}</span>
                      <span class="trace-status" :class="t.status">{{ statusLabel(t.status) }}</span>
                      <span class="trace-dur">{{ t.durationMs }} ms</span>
                    </div>
                    <div v-if="t.argumentsSummary" class="trace-detail">入参 {{ t.argumentsSummary }}</div>
                    <div v-if="t.resultSummary" class="trace-detail">结果 {{ t.resultSummary }}</div>
                  </div>
                </div>
              </div>

              <div class="answer-text md" v-html="renderMd(m.content)"></div>

              <!-- 采购建议：结构化表格卡，行内直接填单 -->
              <div v-if="m.suggestions && m.suggestions.length" class="sug-card">
                <div class="sug-head">
                  <b>采购建议 · {{ m.suggestions.length }} 项</b>
                  <span class="sug-rule">{{ m.ruleVersion ? '规则 ' + m.ruleVersion : '需人工确认' }}</span>
                  <span class="sug-hint">数量由库存与销量规则测算</span>
                </div>
                <div v-for="(s, k) in m.suggestions" :key="k" class="sug-row">
                  <span class="sug-name">{{ s.productName }}</span>
                  <span class="sug-qty">
                    <em>{{ s.quantity }} {{ s.unit }}</em>
                    <i>→</i>
                    <b>{{ hasQty(s) ? s.suggestionQuantity : 0 }} {{ s.unit }}</b>
                  </span>
                  <span class="sug-tag" :class="s.urgency">{{ urgencyLabel(s.urgency) }}</span>
                  <el-button
                    v-if="canFill(s)"
                    class="sug-act"
                    link
                    type="primary"
                    size="small"
                    @click="fillPurchase(s)"
                  >
                    填单
                  </el-button>
                  <span v-else class="sug-act sug-act-none">无需补</span>
                </div>
              </div>

              <div class="answer-foot">
                <button type="button" class="ghost-act" @click="copyAnswer(m.content)">
                  <el-icon><DocumentCopy /></el-icon>复制
                </button>
                <button type="button" class="ghost-act" @click="regenerate(i)">
                  <el-icon><Refresh /></el-icon>重新生成
                </button>
                <span class="answer-meta">数据时点 {{ m.asOf || '—' }} · 只读</span>
              </div>
            </div>
          </div>

          <div v-if="loading" class="msg assistant">
            <div class="answer">
              <div class="answer-head">
                <span class="bot-avatar">
                  <el-icon><MagicStick /></el-icon>
                </span>
                <b>AI 助手</b>
              </div>
              <div class="typing"><i /><i /><i /><span>正在取数分析</span></div>
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区：悬浮对话卡，聚焦时蓝色描边 + 光晕 -->
      <div class="composer">
        <div class="composer-inner" :class="{ 'is-focus': focused }">
          <el-input
            v-model="input"
            type="textarea"
            :autosize="{ minRows: 1, maxRows: 5 }"
            resize="none"
            placeholder="描述你想了解的问题，例如：华东仓哪些商品下周可能缺货？"
            @keydown.enter.exact.prevent="send"
            @focus="focused = true"
            @blur="focused = false"
          />
          <div class="composer-foot">
            <span class="ro-chip">
              <el-icon><Lock /></el-icon>只读
            </span>
            <span class="enter-hint">Enter 发送 · Shift+Enter 换行</span>
            <button
              type="button"
              class="send-btn"
              :class="{ ready: input.trim() && !loading }"
              :disabled="!input.trim() || loading"
              @click="send"
            >
              <el-icon v-if="!loading"><Top /></el-icon>
              <i v-else class="spin" />
            </button>
          </div>
        </div>
        <p class="composer-tip">AI 生成内容可能存在偏差，关键数字请以系统数据为准</p>
      </div>
    </section>

    <!-- 调用日志：审计 ai_operation_log，供答辩演示"后端拒绝及审计记录" -->
    <el-drawer
      v-model="auditVisible"
      title="AI 工具调用日志"
      size="780px"
      @open="loadAudit"
    >
      <div class="audit-filters">
        <el-select
          v-model="auditQuery.toolName"
          placeholder="全部工具"
          clearable
          size="small"
          class="audit-select"
          @change="resetAndLoadAudit"
        >
          <el-option v-for="(label, key) in TOOL_LABELS" :key="key" :label="label" :value="key" />
        </el-select>
        <el-select
          v-model="auditQuery.executionStatus"
          placeholder="全部状态"
          clearable
          size="small"
          class="audit-select"
          @change="resetAndLoadAudit"
        >
          <el-option v-for="(label, key) in STATUS_LABELS" :key="key" :label="label" :value="key" />
        </el-select>
        <el-button size="small" :loading="auditLoading" @click="loadAudit">
          <el-icon><Refresh /></el-icon>刷新
        </el-button>
        <span class="audit-hint">每次模型工具调用一行，可追溯操作人、数据时点与规则版本</span>
      </div>
      <el-table v-loading="auditLoading" :data="auditRows" size="small" class="audit-table">
        <el-table-column label="时间" width="145">
          <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作人" width="100">
          <template #default="{ row }">
            {{ row.realName || row.username || (row.userId ? '#' + row.userId : '系统') }}
          </template>
        </el-table-column>
        <el-table-column label="工具" width="110">
          <template #default="{ row }">{{ toolLabel(row.toolName) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <span class="trace-status" :class="row.executionStatus">{{ statusLabel(row.executionStatus) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="80">
          <template #default="{ row }">{{ row.durationMs != null ? row.durationMs + ' ms' : '—' }}</template>
        </el-table-column>
        <el-table-column label="数据时点" width="145">
          <template #default="{ row }">{{ formatTime(row.dataAsOf) }}</template>
        </el-table-column>
        <el-table-column label="错误码" min-width="100">
          <template #default="{ row }">{{ row.errorCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="" width="60">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="showAuditDetail(row)">详情</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="audit-empty">暂无调用记录，先在左侧向 AI 助手提问即可生成</span>
        </template>
      </el-table>
      <div class="audit-foot">
        <el-pagination
          v-model:current-page="auditQuery.pageNum"
          v-model:page-size="auditQuery.pageSize"
          :total="auditTotal"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          small
          @current-change="loadAudit"
          @size-change="resetAndLoadAudit"
        />
      </div>
    </el-drawer>

    <!-- 单条审计详情：完整请求/结果摘要，演示时可选一条展开说明 -->
    <el-dialog v-model="auditDetailVisible" title="调用详情" width="640px">
      <el-descriptions v-if="auditDetail" :column="2" border size="small">
        <el-descriptions-item label="请求 ID" :span="2">{{ auditDetail.requestId }}</el-descriptions-item>
        <el-descriptions-item label="工具调用 ID" :span="2">{{ auditDetail.toolCallId }}</el-descriptions-item>
        <el-descriptions-item label="操作人">
          {{ auditDetail.realName || auditDetail.username || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="模型">{{ auditDetail.modelName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="Prompt 版本">{{ auditDetail.promptVersion || '—' }}</el-descriptions-item>
        <el-descriptions-item label="规则版本">{{ auditDetail.ruleVersion || '—' }}</el-descriptions-item>
        <el-descriptions-item label="数据时点">{{ formatTime(auditDetail.dataAsOf) }}</el-descriptions-item>
        <el-descriptions-item label="耗时">
          {{ auditDetail.durationMs != null ? auditDetail.durationMs + ' ms' : '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="执行状态">{{ statusLabel(auditDetail.executionStatus) }}</el-descriptions-item>
        <el-descriptions-item label="错误码">{{ auditDetail.errorCode || '—' }}</el-descriptions-item>
        <el-descriptions-item label="请求参数摘要" :span="2">
          <div class="audit-pre">{{ auditDetail.requestParamsSummary || '—' }}</div>
        </el-descriptions-item>
        <el-descriptions-item label="结果摘要" :span="2">
          <div class="audit-pre">{{ auditDetail.responseSummary || '—' }}</div>
        </el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/**
 * AI 助手对话页（阶段五）。
 * 只读对话：模型在服务端受控调用只读工具取数，前端展示回答、取数过程与采购建议卡片，
 * "填单"跳转普通采购页、由用户自行保存确认，AI 不直接写任何业务数据。
 */
import { computed, nextTick, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { marked } from 'marked'
import { getAiOperationLogs, sendAiChat } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

/** 仅持有 ai:audit 的管理员可查看调用日志（后端同样以该权限码兜底） */
const canViewAudit = computed(() => userStore.hasPermission('ai:audit'))
const input = ref('')
const loading = ref(false)
const focused = ref(false)
const messages = ref<any[]>([])
const asOf = ref('')
const ruleVersion = ref('')
const chatBox = ref<HTMLElement>()

/** 空状态四个场景入口：标题 + 可直接发送的示例问句 */
const scenes = [
  { title: '库存健康诊断', q: '哪些商品存在缺货风险？', icon: 'Warning' },
  { title: '销售排行', q: '本月销量前十是哪些？', icon: 'TrendCharts' },
  { title: '滞销预警', q: '有哪些商品滞销？', icon: 'Clock' },
  { title: '智能补货建议', q: '帮我看看该补什么货？', icon: 'ShoppingCart' },
]

const TOOL_LABELS: Record<string, string> = {
  queryInventory: '查询库存',
  querySalesStatistics: '销售统计',
  querySlowMovingProducts: '滞销查询',
  analyzeInventoryRisk: '风险诊断',
  generatePurchaseSuggestion: '采购建议',
  extract_supplier: '识别供应商',
  extract_customer: '识别客户',
  extract_product: '识别商品',
}

const STATUS_LABELS: Record<string, string> = {
  SUCCESS: '成功',
  PERMISSION_DENIED: '无权限',
  PARAM_ERROR: '参数有误',
  ERROR: '出错',
  TIMEOUT: '超时',
}

const URGENCY_LABELS: Record<string, string> = {
  URGENT: '紧急补货',
  NORMAL: '建议补货',
  CHASE: '需催交',
  NONE: '无需动作',
}

/** 口径时间只保留「月-日 时:分」，年份对仓内查询没有信息量 */
const asOfText = computed(() => (asOf.value ? asOf.value.replace('T', ' ').slice(5, 16) : '—'))

function toolLabel(name: string) {
  return TOOL_LABELS[name] || name
}
function statusLabel(status: string) {
  return STATUS_LABELS[status] || status
}
function urgencyLabel(urgency: string) {
  return URGENCY_LABELS[urgency] || urgency
}
function hasQty(s: any) {
  return s.suggestionQuantity !== null && s.suggestionQuantity !== undefined
}
/** 建议量为 0 表示库存充足，不提供填单入口 */
function canFill(s: any) {
  return hasQty(s) && Number(s.suggestionQuantity) > 0
}
/** 工具耗时合计，用于「已调用 N 个数据源 · 420ms」摘要；无耗时不展示 */
function totalSeconds(m: any) {
  const ms = (m.toolCalls || []).reduce((sum: number, t: any) => sum + (t.durationMs || 0), 0)
  if (!ms) return ''
  return ms < 1000 ? `${ms}ms` : `${(ms / 1000).toFixed(1)}s`
}
function toggleTrace(m: any) {
  m.traceOpen = !m.traceOpen
}

// ---------------- 调用日志（审计） ----------------
const auditVisible = ref(false)
const auditLoading = ref(false)
const auditRows = ref<any[]>([])
const auditTotal = ref(0)
const auditQuery = reactive({
  pageNum: 1,
  pageSize: 10,
  toolName: '',
  executionStatus: '',
})
const auditDetail = ref<any>(null)
const auditDetailVisible = ref(false)

function openAudit() {
  auditVisible.value = true
}

function resetAndLoadAudit() {
  auditQuery.pageNum = 1
  loadAudit()
}

async function loadAudit() {
  auditLoading.value = true
  try {
    const res = await getAiOperationLogs({
      pageNum: auditQuery.pageNum,
      pageSize: auditQuery.pageSize,
      toolName: auditQuery.toolName || undefined,
      executionStatus: auditQuery.executionStatus || undefined,
    })
    auditRows.value = res.data.records || []
    auditTotal.value = res.data.total || 0
  } finally {
    auditLoading.value = false
  }
}

function showAuditDetail(row: any) {
  auditDetail.value = row
  auditDetailVisible.value = true
}

/** 审计时间统一「月-日 时:分:秒」，年份与后端数据时点无关紧要 */
function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(5, 19) : '—'
}

/**
 * 模型回答是 Markdown（含标题、加粗、表格），直接文本输出会露出 # 和 |---|，
 * 这里渲染成 HTML 并去掉脚本标签，保持与系统一致的表格与标题样式。
 */
function renderMd(text: string) {
  const html = marked.parse(text || '', { gfm: true, breaks: true }) as string
  return html.replace(/<script[\s\S]*?<\/script>/gi, '').replace(/\son\w+="[^"]*"/gi, '')
}

async function ask(question: string) {
  input.value = question
  await send()
}

/** 清空当前会话，口径信息一并复位 */
function resetChat() {
  messages.value = []
  asOf.value = ''
  ruleVersion.value = ''
  input.value = ''
}

async function send() {
  const text = input.value.trim()
  if (!text || loading.value) return
  input.value = ''

  // 历史只带当前页面内最近 6 条问答，不含工具痕迹，避免把大段 JSON 反复回传
  const history = messages.value.slice(-6).map((m) => ({ role: m.role, content: m.content }))
  messages.value.push({ role: 'user', content: text })
  loading.value = true
  scrollToBottom()

  try {
    const res = await sendAiChat({ message: text, history })
    const body = res.data
    const toolCalls = body.toolCalls || []
    messages.value.push({
      role: 'assistant',
      content: body.answer,
      toolCalls,
      traceOpen: false,
      suggestions: collectSuggestions(toolCalls),
      time: new Date().toTimeString().slice(0, 5),
      asOf: body.asOf ? body.asOf.replace('T', ' ').slice(5, 16) : '',
      ruleVersion: body.ruleVersion || '',
    })
    asOf.value = body.asOf || ''
    ruleVersion.value = body.ruleVersion || ''
  } catch {
    // 错误提示已由 request 拦截器统一弹出，这里只留一条占位回答，便于重发
    messages.value.push({ role: 'assistant', content: '请求失败，请稍后重试。', time: new Date().toTimeString().slice(0, 5) })
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

/** 重新生成：丢掉该轮问答后重发同一句提问 */
function regenerate(index: number) {
  if (loading.value) return
  const prevUser = [...messages.value.slice(0, index)].reverse().find((m) => m.role === 'user')
  if (!prevUser) return
  messages.value = messages.value.slice(0, index - 1)
  ask(prevUser.content)
}

async function copyAnswer(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制回答')
  } catch {
    ElMessage.warning('当前浏览器不支持自动复制，请手动选择文本')
  }
}

/** 从工具痕迹中收集采购建议的结构化数据，供渲染填单卡片 */
function collectSuggestions(toolCalls: any[]) {
  const list: any[] = []
  for (const t of toolCalls) {
    if (t.toolName === 'generatePurchaseSuggestion' && Array.isArray(t.data)) {
      list.push(...t.data)
    }
  }
  return list
}

/** 把建议带入采购草稿：只传商品与建议量，供应商与到货日期由用户填写 */
function fillPurchase(s: any) {
  router.push({
    path: '/purchase',
    query: {
      from: 'ai',
      productId: String(s.productId),
      quantity: String(s.suggestionQuantity),
    },
  })
  ElMessage.success('已带入采购单，请补充供应商与预计到货日期后保存草稿')
}

async function scrollToBottom() {
  await nextTick()
  if (chatBox.value) {
    chatBox.value.scrollTop = chatBox.value.scrollHeight
  }
}
</script>

<style scoped>
/* ---------------- 页面骨架 ---------------- */
.ai-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 14px 18px 16px;
  background: var(--surface-page);
}
.ai-page button {
  font-family: inherit;
}

/* ---------------- 页头（单行，无卡片） ---------------- */
.ai-head {
  display: flex;
  flex-shrink: 0;
  gap: 10px;
  align-items: center;
  padding: 0 2px 12px;
}
.head-badge {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  font-size: 17px;
  color: var(--primary);
  background: var(--primary-soft);
  border: 1px solid var(--primary-soft-border);
  border-radius: 9px;
}
.head-main {
  min-width: 0;
}
.head-main h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  line-height: 1.25;
  color: var(--text-strong);
}
.head-main p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-secondary);
}
.head-actions {
  display: flex;
  gap: 6px;
  align-items: center;
  margin-left: auto;
}
.meta-chip {
  display: inline-flex;
  gap: 4px;
  align-items: center;
  height: 26px;
  padding: 0 9px;
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
}
.meta-chip .el-icon {
  font-size: 12px;
  color: var(--text-disabled);
}
.new-chat.el-button {
  height: 26px;
  padding: 0 10px;
  font-size: 12px;
  color: var(--primary);
  background: var(--primary-soft);
  border-color: var(--primary-soft-border);
}
.new-chat.el-button.is-disabled,
.new-chat.el-button.is-disabled:hover {
  color: var(--text-disabled);
  background: var(--surface-subtle);
  border-color: var(--border-subtle);
}

/* ---------------- 对话主体 ---------------- */
.ai-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 10px;
}
.chat {
  flex: 1;
  min-height: 0;
  padding: 16px 20px;
  overflow-y: auto;
  scrollbar-width: thin;
}
.chat-blank {
  display: flex;
  align-items: center;
  justify-content: center;
}
.chat-inner {
  max-width: 780px;
  margin: 0 auto;
}

/* ---------------- 空状态 ---------------- */
.blank {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  max-width: 620px;
  padding: 8px 0;
  text-align: center;
}
.blank-badge {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  font-size: 22px;
  color: var(--primary);
  background: var(--primary-soft);
  border: 1px solid var(--primary-soft-border);
  border-radius: 12px;
}
.blank h3 {
  margin: 12px 0 0;
  font-size: 18px;
  font-weight: 600;
  color: var(--text-strong);
}
.blank-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--text-secondary);
}
.scene-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  width: 100%;
  margin-top: 20px;
}
.scene-card {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 12px 14px;
  text-align: left;
  cursor: pointer;
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 10px;
  transition: border-color 0.15s, background-color 0.15s;
}
.scene-card:hover {
  background: var(--interactive-hover);
  border-color: var(--primary-soft-border);
}
.scene-icon {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  font-size: 15px;
  color: var(--primary);
  background: var(--primary-soft);
  border-radius: 8px;
}
.scene-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.scene-text b {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-strong);
}
.scene-text em {
  margin-top: 2px;
  overflow: hidden;
  font-size: 12px;
  font-style: normal;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}
.scene-arrow {
  flex: none;
  margin-left: auto;
  font-size: 13px;
  color: var(--text-disabled);
}
.scene-card:hover .scene-arrow {
  color: var(--primary);
}

/* ---------------- 消息 ---------------- */
.msg {
  margin-bottom: 16px;
}
.msg.user {
  display: flex;
  justify-content: flex-end;
}
.user-bubble {
  max-width: 74%;
  padding: 9px 13px;
  font-size: 13px;
  line-height: 1.65;
  color: var(--text-strong);
  word-break: break-word;
  background: var(--surface-soft);
  border-radius: 12px 12px 4px 12px;
}
.answer {
  min-width: 0;
}
.answer-head {
  display: flex;
  gap: 6px;
  align-items: center;
}
.bot-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  font-size: 12px;
  color: var(--primary);
  background: var(--primary-soft);
  border-radius: 6px;
}
.answer-head b {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-strong);
}
.answer-time {
  font-size: 12px;
  color: var(--text-disabled);
}
.answer-text {
  margin-top: 8px;
  font-size: 14px;
  line-height: 1.75;
  color: var(--text-regular);
  word-break: break-word;
}

/* ---------------- 回答内的 Markdown（v-html 内容需深度选择器） ---------------- */
.answer-text :deep(h1),
.answer-text :deep(h2),
.answer-text :deep(h3),
.answer-text :deep(h4) {
  margin: 14px 0 6px;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.5;
  color: var(--text-strong);
}
.answer-text :deep(h1) {
  font-size: 15px;
}
.answer-text :deep(h1:first-child),
.answer-text :deep(p:first-child) {
  margin-top: 0;
}
.answer-text :deep(p) {
  margin: 6px 0;
}
.answer-text :deep(ul),
.answer-text :deep(ol) {
  padding-left: 20px;
  margin: 6px 0;
}
.answer-text :deep(li) {
  margin: 3px 0;
}
.answer-text :deep(strong) {
  font-weight: 600;
  color: var(--text-strong);
}
.answer-text :deep(code) {
  padding: 1px 5px;
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 12px;
  color: var(--violet-strong);
  background: var(--violet-soft);
  border-radius: 4px;
}
.answer-text :deep(pre) {
  padding: 10px 12px;
  margin: 8px 0;
  overflow-x: auto;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}
.answer-text :deep(pre code) {
  padding: 0;
  color: var(--text-regular);
  background: none;
}
.answer-text :deep(table) {
  display: block;
  width: max-content;
  max-width: 100%;
  margin: 8px 0;
  overflow-x: auto;
  font-size: 12px;
  border: 1px solid var(--border-subtle);
  border-collapse: collapse;
  border-radius: 8px;
}
.answer-text :deep(th),
.answer-text :deep(td) {
  padding: 7px 10px;
  text-align: left;
  border-bottom: 1px solid var(--border-subtle);
}
.answer-text :deep(th) {
  font-weight: 600;
  color: var(--text-strong);
  white-space: nowrap;
  background: var(--surface-subtle);
}
.answer-text :deep(tbody tr:last-child td) {
  border-bottom: none;
}
.answer-text :deep(blockquote) {
  padding: 4px 12px;
  margin: 8px 0;
  color: var(--text-secondary);
  border-left: 2px solid var(--border-strong);
}
.answer-text :deep(hr) {
  margin: 14px 0;
  border: none;
  border-top: 1px solid var(--border-subtle);
}
.answer-text :deep(a) {
  color: var(--primary);
}

/* ---------------- 取数过程 ---------------- */
.trace {
  margin-top: 8px;
  overflow: hidden;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}
.trace-bar {
  display: flex;
  gap: 6px;
  align-items: center;
  width: 100%;
  padding: 6px 10px;
  font-size: 12px;
  color: var(--text-secondary);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: none;
}
.trace-bar:hover {
  color: var(--text-strong);
}
.trace-ok {
  font-size: 12px;
  color: var(--success);
}
.trace-toggle {
  display: inline-flex;
  gap: 2px;
  align-items: center;
  margin-left: auto;
  font-size: 12px;
  color: var(--text-disabled);
}
.trace-body {
  padding: 2px 10px 8px;
  border-top: 1px solid var(--border-subtle);
}
.trace-row + .trace-row {
  margin-top: 6px;
  padding-top: 6px;
  border-top: 1px dashed var(--border-subtle);
}
.trace-line {
  display: flex;
  gap: 8px;
  align-items: center;
}
.trace-name {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-strong);
}
.trace-status {
  padding: 0 6px;
  font-size: 11px;
  line-height: 17px;
  border-radius: 4px;
}
.trace-status.SUCCESS {
  color: var(--success-strong);
  background: var(--success-soft);
}
.trace-status.PERMISSION_DENIED,
.trace-status.PARAM_ERROR {
  color: var(--warning-strong);
  background: var(--warning-soft);
}
.trace-status.ERROR {
  color: var(--danger-strong);
  background: var(--danger-soft);
}
.trace-dur {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-disabled);
}
.trace-detail {
  margin-top: 2px;
  overflow: hidden;
  font-size: 11px;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* ---------------- 采购建议 ---------------- */
.sug-card {
  margin-top: 12px;
  overflow: hidden;
  border: 1px solid var(--border-subtle);
  border-radius: 10px;
}
.sug-head {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 7px 12px;
  background: var(--surface-subtle);
  border-bottom: 1px solid var(--border-subtle);
}
.sug-head b {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-strong);
}
.sug-rule {
  font-size: 11px;
  color: var(--text-secondary);
}
.sug-hint {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-disabled);
}
.sug-row {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 8px 12px;
}
.sug-row + .sug-row {
  border-top: 1px solid var(--border-subtle);
}
.sug-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  font-size: 13px;
  color: var(--text-strong);
  text-overflow: ellipsis;
  white-space: nowrap;
}
.sug-qty {
  display: inline-flex;
  flex: none;
  gap: 6px;
  align-items: center;
  font-size: 12px;
  color: var(--text-secondary);
}
.sug-qty em {
  font-style: normal;
  color: var(--text-secondary);
}
.sug-qty i {
  font-style: normal;
  color: var(--text-disabled);
}
.sug-qty b {
  font-weight: 600;
  color: var(--text-strong);
}
.sug-tag {
  flex: none;
  padding: 0 7px;
  font-size: 11px;
  line-height: 19px;
  border-radius: 4px;
}
.sug-tag.URGENT {
  color: var(--danger-strong);
  background: var(--danger-soft);
}
.sug-tag.NORMAL {
  color: var(--warning-strong);
  background: var(--warning-soft);
}
.sug-tag.CHASE {
  color: var(--violet-strong);
  background: var(--violet-soft);
}
.sug-tag.NONE {
  color: var(--text-disabled);
  background: var(--surface-soft);
}
.sug-act {
  flex: none;
  font-size: 12px;
}
.sug-act-none {
  color: var(--text-disabled);
}

/* ---------------- 回答底部操作 ---------------- */
.answer-foot {
  display: flex;
  gap: 14px;
  align-items: center;
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-secondary);
}
.ghost-act {
  display: inline-flex;
  gap: 3px;
  align-items: center;
  padding: 0;
  font-size: 12px;
  color: var(--text-secondary);
  cursor: pointer;
  background: transparent;
  border: none;
}
.ghost-act:hover {
  color: var(--primary);
}
.ghost-act .el-icon {
  font-size: 12px;
}
.answer-meta {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-disabled);
}

/* ---------------- 打字动画 ---------------- */
.typing {
  display: flex;
  gap: 3px;
  align-items: center;
  margin-top: 8px;
  font-size: 12px;
  color: var(--text-secondary);
}
.typing i {
  width: 4px;
  height: 4px;
  background: var(--primary);
  border-radius: 50%;
  animation: blink 1.2s infinite;
}
.typing i:nth-child(2) {
  animation-delay: 0.2s;
}
.typing i:nth-child(3) {
  animation-delay: 0.4s;
}
.typing span {
  margin-left: 4px;
}
@keyframes blink {
  0%, 100% { opacity: 0.25; }
  50% { opacity: 1; }
}

/* ---------------- 输入区 ---------------- */
.composer {
  flex-shrink: 0;
  padding: 10px 16px 12px;
  border-top: 1px solid var(--border-subtle);
}
.composer-inner {
  max-width: 780px;
  padding: 9px 12px 8px;
  margin: 0 auto;
  background: var(--surface);
  border: 1px solid var(--border-strong);
  border-radius: 12px;
  transition: border-color 0.15s, box-shadow 0.15s;
}
.composer-inner.is-focus {
  border-color: var(--primary);
  box-shadow: 0 0 0 3px var(--el-color-primary-light-9);
}
.composer-inner :deep(.el-textarea__inner) {
  min-height: 24px !important;
  padding: 2px 0;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.7;
  color: var(--text-strong);
  background: transparent;
  border: none;
  box-shadow: none;
}
.composer-inner :deep(.el-textarea__inner::placeholder) {
  color: var(--text-disabled);
}
.composer-foot {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-top: 4px;
}
.ro-chip {
  display: inline-flex;
  gap: 3px;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  font-size: 11px;
  color: var(--text-secondary);
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 5px;
}
.ro-chip .el-icon {
  font-size: 11px;
  color: var(--success);
}
.enter-hint {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-disabled);
}
.send-btn {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  font-size: 15px;
  color: var(--text-disabled);
  cursor: not-allowed;
  background: var(--surface-soft);
  border: none;
  border-radius: 50%;
  transition: background-color 0.15s, color 0.15s;
}
.send-btn.ready {
  color: var(--primary-foreground);
  cursor: pointer;
  background: var(--primary);
}
.send-btn.ready:hover {
  background: var(--primary-hover);
}
.spin {
  width: 13px;
  height: 13px;
  border: 2px solid var(--el-color-primary-light-7);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}
@keyframes spin {
  to { transform: rotate(360deg); }
}
.composer-tip {
  max-width: 780px;
  margin: 7px auto 0;
  font-size: 11px;
  color: var(--text-disabled);
  text-align: center;
}

/* ---------------- 调用日志抽屉 ---------------- */
.audit-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-bottom: 10px;
}
.audit-select {
  width: 150px;
}
.audit-hint {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-disabled);
}
.audit-table {
  width: 100%;
}
.audit-foot {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}
.audit-pre {
  max-height: 180px;
  overflow: auto;
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 12px;
  line-height: 1.55;
  color: var(--text-regular);
  white-space: pre-wrap;
  word-break: break-all;
}
.audit-empty {
  font-size: 12px;
  color: var(--text-disabled);
}

/* ---------------- 窄屏适配 ---------------- */
@media (max-width: 900px) {
  .ai-page {
    padding: 12px 12px 14px;
  }
  .head-main p {
    display: none;
  }
  .chat {
    padding: 14px 14px;
  }
  .composer {
    padding: 8px 12px 10px;
  }
}
</style>
