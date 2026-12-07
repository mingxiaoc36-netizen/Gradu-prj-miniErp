<template>
  <div class="ai-extract">
    <button type="button" class="ai-extract__toggle" @click="expanded = !expanded">
      <el-icon class="ai-extract__icon"><MagicStick /></el-icon>
      <span>AI 智能识别</span>
      <span class="ai-extract__hint">粘贴一段文字，自动填入上方字段</span>
      <el-icon class="ai-extract__arrow" :class="{ 'is-open': expanded }"><ArrowDown /></el-icon>
    </button>

    <div v-show="expanded" class="ai-extract__body">
      <el-input
        v-model="text"
        type="textarea"
        :rows="4"
        resize="none"
        maxlength="2000"
        show-word-limit
        placeholder="把报价单、聊天记录或名片上的信息整段粘贴到这里，例如：供应商编码 SUP004，名称……"
      />

      <div class="ai-extract__foot">
        <el-button v-if="sampleText" link type="primary" :disabled="loading" @click="useSample">
          填入示例
        </el-button>
        <span class="ai-extract__note">只填入空白字段，请核对后保存</span>
        <el-button type="primary" plain :loading="loading" @click="handleExtract">识别并填入</el-button>
      </div>

      <ul v-if="warnings.length" class="ai-extract__warnings">
        <li v-for="warning in warnings" :key="warning">{{ warning }}</li>
      </ul>
    </div>
  </div>
</template>

<script setup lang="ts">
/*
 * AI 智能识别面板：嵌入新增弹窗底部，把一段自由文本交给后端抽取成表单字段。
 *
 * 设计约束（与后端 AiExtractService 对齐）：
 * ① 只负责"识别 + 上抛字段"，不直接改表单，也不保存——回填与保存仍由页面控制；
 * ② 失败不阻断手工录入，错误由统一请求拦截器提示；
 * ③ 后端返回的 warnings（未识别到必填项、分类未匹配等）展示在面板内，提醒用户核对。
 */
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { extractAiFields } from '@/api'

const props = defineProps<{
  entityType: 'SUPPLIER' | 'CUSTOMER' | 'PRODUCT'
  sampleText?: string
}>()

const emit = defineEmits<{ (e: 'fill', fields: Record<string, any>): void }>()

const expanded = ref(false)
const text = ref('')
const loading = ref(false)
const warnings = ref<string[]>([])

/** 填入示例文本，方便演示与答辩 */
function useSample() {
  if (props.sampleText) {
    text.value = props.sampleText
  }
}

/** 调用后端识别接口；成功后把字段交给父组件合并 */
async function handleExtract() {
  const content = text.value.trim()
  if (!content) {
    ElMessage.warning('请先粘贴要识别的文本')
    return
  }
  loading.value = true
  warnings.value = []
  try {
    const res = await extractAiFields({ entityType: props.entityType, text: content })
    const fields = res.data?.fields || {}
    warnings.value = res.data?.warnings || []
    const count = Object.keys(fields).length
    if (count === 0) {
      ElMessage.warning('没有识别出可用字段，请检查文本内容')
      return
    }
    emit('fill', fields)
    ElMessage.success(`已识别 ${count} 个字段，请核对后保存`)
  } catch (e) {
    // 错误提示由请求拦截器统一处理，这里保持面板可继续操作
  } finally {
    loading.value = false
  }
}

/** 弹窗重新打开时清空上次的输入与提示 */
function reset() {
  text.value = ''
  warnings.value = []
  loading.value = false
}

defineExpose({ reset })
</script>

<style scoped>
.ai-extract {
  margin-top: 4px;
  overflow: hidden;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}

.ai-extract__toggle {
  display: flex;
  gap: 8px;
  align-items: center;
  width: 100%;
  padding: 10px 12px;
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-strong);
  cursor: pointer;
  background: transparent;
  border: none;
}

.ai-extract__toggle:hover {
  background: var(--interactive-hover);
}

.ai-extract__icon {
  font-size: 15px;
  color: var(--primary);
}

.ai-extract__hint {
  overflow: hidden;
  font-size: 12px;
  font-weight: 400;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ai-extract__arrow {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-disabled);
  transition: transform 0.15s;
}

.ai-extract__arrow.is-open {
  transform: rotate(180deg);
}

.ai-extract__body {
  padding: 0 12px 12px;
}

.ai-extract__foot {
  display: flex;
  gap: 12px;
  align-items: center;
  margin-top: 10px;
}

.ai-extract__foot > .el-button {
  margin-left: 0;
}

.ai-extract__foot > .el-button:last-child {
  margin-left: auto;
}

.ai-extract__note {
  font-size: 12px;
  color: var(--text-secondary);
}

.ai-extract__warnings {
  padding-left: 18px;
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--warning-strong);
}

.ai-extract__warnings li + li {
  margin-top: 2px;
}
</style>
