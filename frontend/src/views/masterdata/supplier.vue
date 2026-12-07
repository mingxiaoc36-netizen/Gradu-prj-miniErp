<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">供应商管理</div>
        <div class="page-subtitle">维护采购业务的供应商资料</div>
      </div>
      <el-button type="primary" @click="openAdd">新增供应商</el-button>
    </div>

    <div class="card-panel">
      <div class="search-bar">
        <div class="filter-item">
          <label>供应商</label>
          <el-input v-model="query.keyword" placeholder="编码 / 名称 / 联系人" clearable @keyup.enter="loadData" />
        </div>
        <div class="filter-actions">
          <el-button type="primary" @click="loadData">
            <el-icon><Search /></el-icon>
            <span>查询</span>
          </el-button>
          <el-button @click="query.keyword = ''; query.pageNum = 1; loadData()">
            <el-icon><RefreshLeft /></el-icon>
            <span>重置</span>
          </el-button>
        </div>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="supplierCode" label="编码" width="120" />
        <el-table-column prop="supplierName" label="供应商名称" min-width="200" />
        <el-table-column prop="contactName" label="联系人" width="100" />
        <el-table-column prop="phone" label="电话" width="140" />
        <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">停用</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next" @current-change="loadData" />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑供应商' : '新增供应商'" width="480px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="供应商编码" required>
          <el-input v-model="form.supplierCode" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="供应商名称" required>
          <el-input v-model="form.supplierName" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="form.contactName" />
        </el-form-item>
        <el-form-item label="电话">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="form.address" />
        </el-form-item>
      </el-form>

      <!-- AI 智能识别：只在新增加载，编辑已有档案时不出现，避免误覆盖 -->
      <AiExtractPanel
        v-if="!form.id"
        ref="aiPanelRef"
        entity-type="SUPPLIER"
        :sample-text="AI_SAMPLE_TEXT"
        @fill="applyAiFields"
      />

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/*
 * 供应商管理页：维护采购业务的供应商档案（编码、名称、联系人、电话、地址）。
 * 供应商在采购单中被引用；"停用"是逻辑删除（改 status），用于停止新增采购但保留历史单据。
 * 页面为标准 CRUD：加载分页列表 → 新增/编辑弹窗保存 → 停用，无复杂状态流转。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getSupplierPage, addSupplier, updateSupplier, deleteSupplier } from '@/api'
import AiExtractPanel from '@/components/AiExtractPanel.vue'
import { applyExtractedFields } from '@/utils/aiFill'

/** AI 智能识别的演示文本，方便答辩时现场展示 */
const AI_SAMPLE_TEXT =
  '供应商编码：SUP004，供应商名称：苏州精工电子科技有限公司，联系人：王海，' +
  '联系电话：0512-66889900，地址：江苏省苏州市工业园区星湖街 328 号'

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)

// ===== 弹窗状态 =====
const dialogVisible = ref(false)
const form = reactive<any>({})
const aiPanelRef = ref()

// ===== 查询条件 =====
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '' })

/** 加载供应商分页列表（条件来自 query） */
async function loadData() {
  loading.value = true
  try {
    const res = await getSupplierPage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

/** 打开新增弹窗：重置表单，status 默认启用 */
function openAdd() {
  aiPanelRef.value?.reset()
  Object.assign(form, { id: null, supplierCode: '', supplierName: '', contactName: '', phone: '', address: '', status: 1 })
  dialogVisible.value = true
}

/** AI 识别结果回填：只填空白字段，不覆盖用户已填内容 */
function applyAiFields(fields: Record<string, any>) {
  applyExtractedFields(form, fields)
}
/** 打开编辑弹窗：拷贝行数据到 form，保留 id 走更新分支 */
function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

/** 提交保存：必填校验后按 form.id 决定新增或更新，成功后关闭弹窗并刷新列表 */
async function handleSave() {
  if (!form.supplierCode || !form.supplierName) {
    ElMessage.warning('请填写编码和名称')
    return
  }
  try {
    if (form.id) await updateSupplier(form)
    else await addSupplier(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

/** 停用供应商（逻辑删除，改 status=0）：二次确认后提交，历史采购单仍保留 */
async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定停用供应商「${row.supplierName}」吗？`, '提示', { type: 'warning' })
  try {
    await deleteSupplier(row.id)
    ElMessage.success('已停用')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>
