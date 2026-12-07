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
        <div class="filter-item">
          <label>用户</label>
          <el-input v-model="query.keyword" placeholder="用户名 / 姓名" clearable @keyup.enter="loadData" />
        </div>
        <div class="filter-actions">
          <el-button type="primary" @click="loadData">
            <el-icon><Search /></el-icon>
            <span>查询</span>
          </el-button>
        </div>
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
      <el-form :model="form" label-width="100px">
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
/*
 * 用户管理页：维护系统账号，并为用户分配一个或多个角色（角色决定其可见菜单与操作权限）。
 * 关键约定：用户名创建后不可修改；编辑时密码框留空表示不改动密码；可单独重置密码。
 * 用户的权限 = 其所有角色权限的并集，由后端在登录/鉴权时计算，本页只维护"用户-角色"关联。
 * 状态启用/停用用于禁用账号登录，不物理删除用户，以保留其操作过的业务单据记录。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getUserPage, getRoleList, addUser, updateUser, resetPassword } from '@/api'

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '' })
const roles = ref<any[]>([]) // 全部角色，供表单多选与列表角色名称回显

// ===== 新增/编辑弹窗 =====
const dialogVisible = ref(false)
const form = reactive<any>({})

// ===== 重置密码弹窗 =====
const resetVisible = ref(false)
const currentUser = ref<any>(null) // 当前要重置密码的用户
const resetPwd = ref('')

// ===== 派生数据 =====
// 角色 id → 角色名称 的映射，用于把列表中的 roleIds 显示成可读的角色名
const roleNameMap = computed(() => {
  const map: Record<number, string> = {}
  roles.value.forEach((r) => (map[r.id] = r.roleName))
  return map
})

/** 加载用户分页列表（条件来自 query） */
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

/** 打开新增弹窗：重置表单，默认启用、无角色 */
function openAdd() {
  Object.assign(form, { id: null, username: '', password: '', realName: '', phone: '', status: 1, roleIds: [] })
  dialogVisible.value = true
}

/** 打开编辑弹窗：回填用户信息；密码置空（留空表示不修改），并回显已分配角色 */
function openEdit(row: any) {
  Object.assign(form, { id: row.id, username: row.username, password: '', realName: row.realName, phone: row.phone, status: row.status, roleIds: row.roleIds || [] })
  dialogVisible.value = true
}

/** 保存用户：新增必填密码、编辑密码可留空；按 form.id 决定新增或更新 */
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

/** 打开重置密码弹窗：记录目标用户并清空输入框 */
function openReset(row: any) {
  currentUser.value = row
  resetPwd.value = ''
  resetVisible.value = true
}

/** 提交密码重置：为新密码不能为空，成功后关闭弹窗 */
async function handleReset() {
  if (!resetPwd.value) return ElMessage.warning('请输入新密码')
  try {
    await resetPassword(currentUser.value.id, { password: resetPwd.value })
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } catch (e) {}
}

/** 页面挂载：加载用户列表，并拉取全部角色供分配与回显 */
onMounted(async () => {
  loadData()
  const res = await getRoleList()
  roles.value = res.data
})
</script>
