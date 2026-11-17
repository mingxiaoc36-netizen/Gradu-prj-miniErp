<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">用户管理</div>
        <div class="page-subtitle">系统用户与角色分配</div>
      </div>
      <el-button type="primary" @click="openAdd">新增用户</el-button>
    </div>

    <div class="card-panel">
      <div class="search-bar">
        <el-input v-model="query.keyword" placeholder="用户名 / 姓名" clearable style="width: 220px" @keyup.enter="loadData" />
        <el-button type="primary" @click="loadData">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="username" label="用户名" width="130" />
        <el-table-column prop="realName" label="姓名" width="120" />
        <el-table-column prop="phone" label="电话" width="150" />
        <el-table-column label="角色" min-width="200">
          <template #default="{ row }">
            <el-tag v-for="rid in row.roleIds" :key="rid" size="small" style="margin-right: 4px">
              {{ roleNameMap[rid] || rid }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="openReset(row)">重置密码</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination v-model:current-page="query.pageNum" v-model:page-size="query.pageSize" :total="total"
          layout="total, prev, pager, next" @current-change="loadData" />
      </div>
    </div>

    <!-- 新增/编辑 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑用户' : '新增用户'" width="480px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="用户名" required>
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item :label="form.id ? '新密码' : '密码'" :required="!form.id">
          <el-input v-model="form.password" type="password" show-password :placeholder="form.id ? '留空则不修改' : '请输入密码'" />
        </el-form-item>
        <el-form-item label="姓名" required>
          <el-input v-model="form.realName" />
        </el-form-item>
        <el-form-item label="电话">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.roleIds" multiple placeholder="请选择角色" style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码 -->
    <el-dialog v-model="resetVisible" title="重置密码" width="400px">
      <p style="margin-top: 0">为用户 <b>{{ currentUser?.realName }}</b> 设置新密码：</p>
      <el-input v-model="resetPwd" type="password" show-password placeholder="请输入新密码" />
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" @click="handleReset">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getUserPage, getRoleList, addUser, updateUser, resetPassword } from '@/api'

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '' })
const roles = ref<any[]>([])

const dialogVisible = ref(false)
const form = reactive<any>({})
const resetVisible = ref(false)
const currentUser = ref<any>(null)
const resetPwd = ref('')

const roleNameMap = computed(() => {
  const map: Record<number, string> = {}
  roles.value.forEach((r) => (map[r.id] = r.roleName))
  return map
})

async function loadData() {
  loading.value = true
  try {
    const res = await getUserPage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function openAdd() {
  Object.assign(form, { id: null, username: '', password: '', realName: '', phone: '', status: 1, roleIds: [] })
  dialogVisible.value = true
}

function openEdit(row: any) {
  Object.assign(form, { id: row.id, username: row.username, password: '', realName: row.realName, phone: row.phone, status: row.status, roleIds: row.roleIds || [] })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.username || !form.realName) return ElMessage.warning('请填写用户名和姓名')
  if (!form.id && !form.password) return ElMessage.warning('请填写密码')
  try {
    if (form.id) await updateUser(form)
    else await addUser(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

function openReset(row: any) {
  currentUser.value = row
  resetPwd.value = ''
  resetVisible.value = true
}

async function handleReset() {
  if (!resetPwd.value) return ElMessage.warning('请输入新密码')
  try {
    await resetPassword(currentUser.value.id, { password: resetPwd.value })
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } catch (e) {}
}

onMounted(async () => {
  loadData()
  const res = await getRoleList()
  roles.value = res.data
})
</script>
