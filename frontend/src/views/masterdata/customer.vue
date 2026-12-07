<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">客户管理</div>
        <div class="page-subtitle">维护销售业务的客户资料</div>
      </div>
      <el-button type="primary" @click="openAdd">新增客户</el-button>
    </div>

    <div class="card-panel">
      <div class="search-bar">
        <div class="filter-item">
          <label>客户</label>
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
        <el-table-column prop="customerCode" label="编码" width="120" />
        <el-table-column prop="customerName" label="客户名称" min-width="200" />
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑客户' : '新增客户'" width="480px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="客户编码" required>
          <el-input v-model="form.customerCode" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="客户名称" required>
          <el-input v-model="form.customerName" />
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
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
/*
 * 客户管理页：维护销售业务的客户档案（编码、名称、联系人、电话、地址）。
 * 客户在销售单中被引用；"停用"是逻辑删除（改 status），用于停止新增销售但保留历史单据。
 * 页面为标准 CRUD：加载分页列表 → 新增/编辑弹窗保存 → 停用，无复杂状态流转。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCustomerPage, addCustomer, updateCustomer, deleteCustomer } from '@/api'

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)

// ===== 弹窗状态 =====
const dialogVisible = ref(false)
const form = reactive<any>({})

// ===== 查询条件 =====
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '' })

/** 加载客户分页列表（条件来自 query） */
async function loadData() {
  loading.value = true
  try {
    const res = await getCustomerPage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

/** 打开新增弹窗：重置表单，status 默认启用 */
function openAdd() {
  Object.assign(form, { id: null, customerCode: '', customerName: '', contactName: '', phone: '', address: '', status: 1 })
  dialogVisible.value = true
}
/** 打开编辑弹窗：拷贝行数据到 form，保留 id 走更新分支 */
function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

/** 提交保存：必填校验后按 form.id 决定新增或更新，成功后关闭弹窗并刷新列表 */
async function handleSave() {
  if (!form.customerCode || !form.customerName) {
    ElMessage.warning('请填写编码和名称')
    return
  }
  try {
    if (form.id) await updateCustomer(form)
    else await addCustomer(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

/** 停用客户（逻辑删除，改 status=0）：二次确认后提交，历史销售单仍保留 */
async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定停用客户「${row.customerName}」吗？`, '提示', { type: 'warning' })
  try {
    await deleteCustomer(row.id)
    ElMessage.success('已停用')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>
