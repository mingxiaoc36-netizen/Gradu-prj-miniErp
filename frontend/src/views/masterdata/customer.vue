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
        <el-input v-model="query.keyword" placeholder="编码 / 名称 / 联系人" clearable style="width: 240px" @keyup.enter="loadData" />
        <el-button type="primary" @click="loadData">查询</el-button>
        <el-button @click="query.keyword = ''; loadData()">重置</el-button>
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
      <el-form :model="form" label-width="90px">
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
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCustomerPage, addCustomer, updateCustomer, deleteCustomer } from '@/api'

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const dialogVisible = ref(false)
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '' })
const form = reactive<any>({})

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

function openAdd() {
  Object.assign(form, { id: null, customerCode: '', customerName: '', contactName: '', phone: '', address: '', status: 1 })
  dialogVisible.value = true
}
function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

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
