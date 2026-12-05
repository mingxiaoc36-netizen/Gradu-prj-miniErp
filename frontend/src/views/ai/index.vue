<template>
  <div class="ai-page">
    <div class="page-header">
      <div>
        <h2>AI 助手</h2>
        <p class="page-sub">
          自然语言查询库存、销量与风险，生成采购建议；所有数字均来自系统真实数据
        </p>
      </div>
      <div class="header-actions">
        <span class="model-tag">模型 deepseek-chat</span>
      </div>
    </div>

    <!-- 口径条：数据时点与规则版本，体现可追溯 -->
    <div class="meta-bar">
      <span class="meta-item">
        <b>数据时点</b>{{ asOf ? asOf.replace('T', ' ').slice(0, 19) : '—' }}
      </span>
      <span class="meta-item"><b>规则版本</b>{{ ruleVersion || '—' }}</span>
      <span class="meta-hint">AI 只读查询，不会自动下单或改库存；建议需经采购流程人工确认</span>
    </div>

    <!-- 聊天区 -->
    <div ref="chatBox" class="chat-box">
      <div v-if="!messages.length" class="chat-empty">
        <p class="empty-title">有什么可以帮你的？</p>
        <p class="empty-sub">试着问我：</p>
        <div class="quick-list">
          <button v-for="q in quickQuestions" :key="q" class="quick-btn" @click="ask(q)">{{ q }}</button>
        </div>
      </div>

      <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
        <div class="bubble">
          <div class="msg-content">{{ m.content }}</div>

          <!-- 工具调用痕迹（可折叠） -->
          <el-collapse v-if="m.toolCalls && m.toolCalls.length" class="tool-traces">
            <el-collapse-item :title="'工具调用 · ' + m.toolCalls.length + ' 次'">
              <div v-for="(t, j) in m.toolCalls" :key="j" class="trace-item">
                <div class="trace-head">
                  <span class="trace-name">{{ toolLabel(t.toolName) }}</span>
                  <span class="trace-status" :class="t.status">{{ statusLabel(t.status) }}</span>
                  <span class="trace-dur">{{ t.durationMs }} ms</span>
                </div>
                <div v-if="t.argumentsSummary" class="trace-line">入参：{{ t.argumentsSummary }}</div>
                <div v-if="t.resultSummary" class="trace-line">结果：{{ t.resultSummary }}</div>
              </div>
            </el-collapse-item>
          </el-collapse>

          <!-- 采购建议卡片（可一键填单） -->
          <div v-if="m.suggestions && m.suggestions.length" class="suggestion-list">
            <div v-for="(s, k) in m.suggestions" :key="k" class="suggestion-card">
              <div class="sug-main">
                <div class="sug-name">{{ s.productName }}</div>
                <div class="sug-meta">
                  当前 {{ s.quantity }} {{ s.unit }} · 建议补
                  {{ s.suggestionQuantity === null || s.suggestionQuantity === undefined ? '—' : s.suggestionQuantity }}
                  {{ s.unit }}
                </div>
                <span class="sug-urgency" :class="s.urgency">{{ urgencyLabel(s.urgency) }}</span>
              </div>
              <el-button
                v-if="s.suggestionQuantity !== null && s.suggestionQuantity !== undefined"
                size="small"
                type="primary"
                @click="fillPurchase(s)"
              >
                填采购单
              </el-button>
            </div>
          </div>
        </div>
      </div>

      <div v-if="loading" class="msg assistant">
        <div class="bubble typing"><span>正在分析</span><i>.</i><i>.</i><i>.</i></div>
      </div>
    </div>

    <!-- 输入区 -->
    <div class="input-bar">
      <el-input
        v-model="input"
        type="textarea"
        :rows="2"
        placeholder="例如：哪些商品存在缺货风险？（Enter 发送，Shift+Enter 换行）"
        resize="none"
        @keydown.enter.exact.prevent="send"
      />
      <div class="input-actions">
        <button v-for="q in quickQuestions" :key="q" class="mini-quick" @click="ask(q)">{{ q }}</button>
        <el-button type="primary" :loading="loading" :disabled="!input.trim()" @click="send">发送</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
/**
 * AI 助手对话页（阶段五）。
 * 只读对话：模型在服务端受控调用只读工具取数，前端展示回答、工具调用痕迹与采购建议卡片，
 * "填采购单"跳转普通采购页、由用户自行保存确认，AI 不直接写任何业务数据。
 */
import { nextTick, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { sendAiChat } from '@/api'

const router = useRouter()
const input = ref('')
const loading = ref(false)
const messages = ref<any[]>([])
const asOf = ref('')
const ruleVersion = ref('')
const chatBox = ref<HTMLElement>()

const quickQuestions = [
  '哪些商品存在缺货风险？',
  '本月销量前十是哪些？',
  '有哪些商品滞销？',
  '帮我看看该补什么货？',
]

const TOOL_LABELS: Record<string, string> = {
  queryInventory: '查询库存',
  querySalesStatistics: '销售统计',
  querySlowMovingProducts: '滞销查询',
  analyzeInventoryRisk: '风险诊断',
  generatePurchaseSuggestion: '采购建议',
}

const STATUS_LABELS: Record<string, string> = {
  SUCCESS: '成功',
  PERMISSION_DENIED: '无权限',
  PARAM_ERROR: '参数有误',
  ERROR: '出错',
}

const URGENCY_LABELS: Record<string, string> = {
  URGENT: '紧急补货',
  NORMAL: '建议补货',
  CHASE: '需催交',
  NONE: '无需动作',
}

function toolLabel(name: string) {
  return TOOL_LABELS[name] || name
}
function statusLabel(status: string) {
  return STATUS_LABELS[status] || status
}
function urgencyLabel(urgency: string) {
  return URGENCY_LABELS[urgency] || urgency
}

async function ask(question: string) {
  input.value = question
  await send()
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
      suggestions: collectSuggestions(toolCalls),
    })
    asOf.value = body.asOf || ''
    ruleVersion.value = body.ruleVersion || ''
  } catch {
    // 错误提示已由 request 拦截器统一弹出，这里只需把用户输入留在输入框便于重发
    messages.value.push({ role: 'assistant', content: '请求失败，请稍后重试。' })
  } finally {
    loading.value = false
    scrollToBottom()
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
.ai-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 16px 20px;
  box-sizing: border-box;
  background: var(--surface-page);
}

.page-header {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}
.page-header h2 {
  margin: 0;
  font-size: 18px;
  color: var(--text-strong);
}
.page-sub {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-secondary);
}
.model-tag {
  padding: 4px 10px;
  font-size: 12px;
  color: var(--primary);
  background: var(--primary-soft);
  border: 1px solid var(--primary-soft-border);
  border-radius: 999px;
}

.meta-bar {
  display: flex;
  flex-shrink: 0;
  gap: 16px;
  align-items: center;
  padding: 8px 12px;
  margin-bottom: 10px;
  font-size: 12px;
  color: var(--text-secondary);
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}
.meta-item b {
  margin-right: 6px;
  color: var(--text-strong);
}
.meta-hint {
  margin-left: auto;
  color: var(--text-disabled);
}

/* 聊天区 */
.chat-box {
  flex: 1;
  min-height: 0;
  padding: 12px 4px;
  overflow-y: auto;
  scrollbar-width: thin;
}
.chat-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
  color: var(--text-secondary);
}
.empty-title {
  margin: 0 0 6px;
  font-size: 16px;
  font-weight: 600;
  color: var(--text-strong);
}
.empty-sub {
  margin: 0 0 12px;
  font-size: 13px;
}
.quick-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}
.quick-btn {
  padding: 6px 14px;
  font-size: 13px;
  color: var(--primary);
  cursor: pointer;
  background: var(--surface);
  border: 1px solid var(--primary-soft-border);
  border-radius: 999px;
  transition: background-color 0.15s;
}
.quick-btn:hover {
  background: var(--primary-soft);
}

.msg {
  display: flex;
  margin-bottom: 12px;
}
.msg.user {
  justify-content: flex-end;
}
.msg.assistant {
  justify-content: flex-start;
}
.bubble {
  max-width: 78%;
  padding: 10px 14px;
  font-size: 14px;
  line-height: 1.6;
  border-radius: 10px;
}
.msg.user .bubble {
  color: #fff;
  background: linear-gradient(145deg, #4a7bff, #1552ff);
}
.msg.assistant .bubble {
  color: var(--text-strong);
  background: var(--surface);
  border: 1px solid var(--border-subtle);
}
.msg-content {
  white-space: pre-wrap;
  word-break: break-word;
}

/* 打字动画 */
.typing {
  color: var(--text-secondary);
}
.typing i {
  margin-left: 2px;
  font-style: normal;
  animation: blink 1.2s infinite;
}
.typing i:nth-child(3) {
  animation-delay: 0.2s;
}
.typing i:nth-child(4) {
  animation-delay: 0.4s;
}
@keyframes blink {
  0%, 100% { opacity: 0.2; }
  50% { opacity: 1; }
}

/* 工具痕迹 */
.tool-traces {
  margin-top: 8px;
  border-top: 1px dashed var(--border-subtle);
}
.tool-traces :deep(.el-collapse-item__header) {
  height: 32px;
  font-size: 12px;
  color: var(--text-secondary);
  line-height: 32px;
}
.tool-traces :deep(.el-collapse-item__content) {
  padding-bottom: 6px;
}
.trace-item {
  padding: 6px 8px;
  margin-bottom: 6px;
  background: var(--surface-subtle);
  border-radius: 6px;
}
.trace-head {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 3px;
}
.trace-name {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-strong);
}
.trace-status {
  padding: 0 6px;
  font-size: 11px;
  line-height: 18px;
  border-radius: 4px;
}
.trace-status.SUCCESS {
  color: var(--success);
  background: rgba(103, 194, 58, 0.12);
}
.trace-status.PERMISSION_DENIED,
.trace-status.PARAM_ERROR {
  color: #e6a23c;
  background: rgba(230, 162, 60, 0.12);
}
.trace-status.ERROR {
  color: #f56c6c;
  background: rgba(245, 108, 108, 0.12);
}
.trace-dur {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-disabled);
}
.trace-line {
  font-size: 11px;
  color: var(--text-secondary);
  word-break: break-all;
}

/* 采购建议卡片 */
.suggestion-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 10px;
}
.suggestion-card {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}
.sug-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-strong);
}
.sug-meta {
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-secondary);
}
.sug-urgency {
  display: inline-block;
  padding: 1px 8px;
  margin-top: 4px;
  font-size: 11px;
  line-height: 18px;
  border-radius: 4px;
}
.sug-urgency.URGENT {
  color: #f56c6c;
  background: rgba(245, 108, 108, 0.12);
}
.sug-urgency.NORMAL {
  color: #e6a23c;
  background: rgba(230, 162, 60, 0.12);
}
.sug-urgency.CHASE {
  color: #b88230;
  background: rgba(184, 130, 48, 0.12);
}
.sug-urgency.NONE {
  color: var(--text-disabled);
  background: rgba(144, 147, 153, 0.12);
}

/* 输入区 */
.input-bar {
  flex-shrink: 0;
  padding: 10px;
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}
.input-bar :deep(.el-textarea__inner) {
  box-shadow: none;
}
.input-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-top: 8px;
}
.mini-quick {
  padding: 4px 10px;
  font-size: 12px;
  color: var(--text-secondary);
  cursor: pointer;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
}
.mini-quick:hover {
  color: var(--primary);
  border-color: var(--primary-soft-border);
}
.input-actions .el-button {
  margin-left: auto;
}
</style>
