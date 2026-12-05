<template>
  <div class="page-container ai-config">
    <div class="page-header">
      <div>
        <div class="page-title">大模型配置</div>
        <div class="page-subtitle">配置 AI 助手所使用的大模型连接与参数，保存后即时生效</div>
      </div>
      <div class="header-actions">
        <el-button :loading="testing" @click="handleTest">测试连接</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
      </div>
    </div>

    <!-- 当前状态横幅 -->
    <el-alert
      class="status-banner"
      :type="statusType"
      :closable="false"
      show-icon
    >
      <template #title>
        <span>{{ statusText }}</span>
        <el-tag v-if="configured" size="small" class="status-tag">数据库配置</el-tag>
        <el-tag v-else size="small" type="info" class="status-tag">默认 / 环境变量</el-tag>
      </template>
    </el-alert>

    <div class="card-panel">
      <el-form :model="form" label-width="150px" class="config-form">
        <el-form-item label="启用 AI 助手">
          <el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" />
          <div class="field-hint">停用后 AI 助手入口仍可见，但对话会提示"未启用"</div>
        </el-form-item>

        <el-form-item label="接口地址">
          <el-input v-model="form.baseUrl" placeholder="https://api.deepseek.com" />
          <div class="field-hint">OpenAI 兼容接口根地址，更换服务商时修改此值</div>
        </el-form-item>

        <el-form-item label="模型名称">
          <el-input v-model="form.model" placeholder="deepseek-chat" />
          <div class="field-hint">服务商提供的模型标识，例如 deepseek-chat / gpt-4o-mini</div>
        </el-form-item>

        <el-form-item label="API 密钥">
          <el-input v-model="form.apiKey" type="password" show-password placeholder="留空则不修改密钥" />
          <div class="field-hint" v-if="hasKey">
            已配置密钥 <code>{{ apiKeyMasked }}</code>，留空保存不会覆盖现有密钥
            <el-button link type="danger" class="clear-key-btn" :loading="clearing" @click="handleClearKey">清除密钥</el-button>
          </div>
          <div class="field-hint" v-else>尚未配置密钥，AI 助手将处于"未启用"状态</div>
        </el-form-item>

        <el-form-item label="单次调用超时">
          <el-input-number v-model="form.timeout" :min="1000" :max="120000" :step="5000" />
          <span class="unit">毫秒</span>
          <div class="field-hint">单次模型请求的超时上限，网络慢时可适当调大</div>
        </el-form-item>

        <el-form-item label="工具调用轮数">
          <el-input-number v-model="form.maxRounds" :min="1" :max="20" />
          <div class="field-hint">单轮对话允许模型最多连续调用工具的次数，防止陷入循环</div>
        </el-form-item>
      </el-form>
    </div>

    <!-- 连接测试结果 -->
    <el-alert
      v-if="testResult"
      class="test-result"
      :type="testResult.ok ? 'success' : 'error'"
      :closable="false"
      show-icon
      :title="testResult.ok ? `连接成功（耗时 ${testResult.latencyMs} ms）` : testResult.message"
    >
      <template v-if="testResult.ok && testResult.sampleReply">
        <div class="test-reply-label">模型样例回复：</div>
        <div class="test-reply">{{ testResult.sampleReply }}</div>
      </template>
    </el-alert>

    <!-- 说明 -->
    <div class="card-panel note-panel">
      <div class="note-title">说明</div>
      <ul class="note-list">
        <li>配置保存到数据库 <code>sys_config</code> 表，保存后下一次对话立即生效，无需重启服务。</li>
        <li>未保存时使用 <code>application.yml</code> 默认值与环境变量 <code>DEEPSEEK_API_KEY</code> 提供的密钥。</li>
        <li>密钥仅以脱敏尾号展示，不会明文回显；更换模型前可先点「测试连接」验证地址与密钥。</li>
      </ul>
    </div>
  </div>
</template>

<script setup lang="ts">
/*
 * 大模型配置页：维护 AI 助手使用的模型连接参数（开关、地址、模型、密钥、超时、轮数）。
 * 约定：密钥不回传明文，读取时只显示脱敏尾号；密钥输入框留空保存 = 不修改现有密钥。
 * 「测试连接」用当前表单（未保存）的值 + 已保存/默认值合并后发最小补全，先验证再保存。
 */
import { onMounted, reactive, ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { getAiConfig, updateAiConfig, testAiConfig } from '@/api'

// ===== 表单数据 =====
const form = reactive<any>({
  enabled: true,
  baseUrl: '',
  model: '',
  apiKey: '',
  timeout: 30000,
  maxRounds: 3,
})

// ===== 读取态元信息 =====
const hasKey = ref(false)
const apiKeyMasked = ref('')
const usable = ref(false)
const configured = ref(false)

// ===== 交互态 =====
const saving = ref(false)
const testing = ref(false)
const clearing = ref(false)
const testResult = ref<any>(null)

// ===== 派生展示 =====
const statusType = computed(() => (usable.value ? 'success' : 'warning'))
const statusText = computed(() =>
  usable.value
    ? 'AI 助手当前可用'
    : hasKey.value
      ? 'AI 助手已停用（开关关闭）'
      : 'AI 助手未启用（尚未配置 API 密钥）',
)

/** 加载当前生效配置：表单只填可编辑字段，密钥只回显脱敏尾号 */
async function loadConfig() {
  const res = await getAiConfig()
  const d = res.data
  form.enabled = d.enabled
  form.baseUrl = d.baseUrl
  form.model = d.model
  form.timeout = d.timeout
  form.maxRounds = d.maxRounds
  form.apiKey = '' // 密钥永不清明回填，仅作为"输入新密钥"的入口
  hasKey.value = d.hasKey
  apiKeyMasked.value = d.apiKeyMasked || ''
  usable.value = d.usable
  configured.value = d.configured
}

/** 保存配置：密钥留空表示不修改 */
async function handleSave() {
  saving.value = true
  try {
    const payload = {
      enabled: form.enabled,
      baseUrl: form.baseUrl.trim(),
      model: form.model.trim(),
      apiKey: form.apiKey.trim(), // 空白 -> 后端保留原密钥
      timeout: form.timeout,
      maxRounds: form.maxRounds,
    }
    await updateAiConfig(payload)
    ElMessage.success('配置已保存')
    testResult.value = null
    await loadConfig() // 回读生效配置，刷新脱敏状态
  } catch (e) {
    /* 错误提示由请求拦截器统一处理 */
  } finally {
    saving.value = false
  }
}

/** 测试连接：用当前表单（未保存）值发最小补全，通过后再保存 */
async function handleTest() {
  testing.value = true
  testResult.value = null
  try {
    const res = await testAiConfig({
      baseUrl: form.baseUrl.trim(),
      model: form.model.trim(),
      apiKey: form.apiKey.trim(), // 空白 -> 后端回退到现有密钥
      timeout: form.timeout,
    })
    testResult.value = res.data
    if (res.data.ok) {
      ElMessage.success('连接成功')
    } else {
      ElMessage.error(res.data.message || '连接失败')
    }
  } catch (e) {
    /* 错误提示由请求拦截器统一处理 */
  } finally {
    testing.value = false
  }
}

/** 清除密钥：删除数据库中的 ai.api_key 配置行，AI 助手随即进入"未启用"状态 */
async function handleClearKey() {
  clearing.value = true
  try {
    await updateAiConfig({ clearKey: true })
    ElMessage.success('密钥已清除')
    form.apiKey = ''
    await loadConfig()
  } catch (e) {
    /* 错误提示由请求拦截器统一处理 */
  } finally {
    clearing.value = false
  }
}

onMounted(loadConfig)
</script>

<style scoped>
.header-actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

.status-banner {
  flex: 0 0 auto;
}

.status-tag {
  margin-left: 8px;
  vertical-align: middle;
}

.config-form {
  max-width: 720px;
}

.field-hint {
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  line-height: 18px;
  color: var(--text-disabled, #8a94a6);
}

.field-hint code,
.note-list code {
  padding: 1px 5px;
  font-family: var(--font-mono, 'SFMono-Regular', Consolas, monospace);
  font-size: 12px;
  color: var(--primary, #1552ff);
  background: var(--primary-soft, rgba(21, 82, 255, 0.08));
  border-radius: 4px;
}

.clear-key-btn {
  margin-left: 8px;
  font-size: 12px;
}

.unit {
  margin-left: 8px;
  font-size: 13px;
  color: var(--text-secondary, #5b6472);
}

.test-result {
  flex: 0 0 auto;
}

.test-reply-label {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-secondary, #5b6472);
}

.test-reply {
  margin-top: 2px;
  font-size: 13px;
  color: var(--text-strong, #1f2733);
}

.note-panel {
  flex: 0 0 auto;
}

.note-title {
  margin-bottom: 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-strong, #1f2733);
}

.note-list {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  line-height: 24px;
  color: var(--text-secondary, #5b6472);
}
</style>
