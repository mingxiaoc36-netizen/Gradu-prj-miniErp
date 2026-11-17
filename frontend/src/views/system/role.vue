<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">角色管理</div>
        <div class="page-subtitle">角色与权限分配</div>
      </div>
      <el-button type="primary" @click="openAdd">新增角色</el-button>
    </div>

    <div class="card-panel">
      <el-table :data="list" v-loading="loading">
        <el-table-column prop="roleCode" label="角色编码" width="140" />
        <el-table-column prop="roleName" label="角色名称" width="160" />
        <el-table-column prop="remark" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑角色' : '新增角色'" width="520px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="角色编码" required>
          <el-input v-model="form.roleCode" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input v-model="form.roleName" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" />
        </el-form-item>
        <el-form-item label="权限">
          <div class="perm-tree">
            <el-tree
              ref="treeRef"
              :data="permTree"
              show-checkbox
              node-key="id"
              check-strictly
              default-expand-all
              :props="{ label: 'permissionName', children: 'children' }"
            />
          </div>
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
import { getRoleList, getPermissionTree, getRolePermissions, addRole, updateRole, deleteRole } from '@/api'

const loading = ref(false)
const list = ref<any[]>([])
const dialogVisible = ref(false)
const form = reactive<any>({})
const permTree = ref<any[]>([])
const treeRef = ref()
const parentMap = new Map<number, number | null>()

async function loadData() {
  loading.value = true
  try {
    const res = await getRoleList()
    list.value = res.data
  } finally {
    loading.value = false
  }
}

function buildParentMap(nodes: any[], parentId: number | null = null) {
  nodes.forEach((n) => {
    parentMap.set(n.id, parentId)
    if (n.children?.length) buildParentMap(n.children, n.id)
  })
}

function openAdd() {
  Object.assign(form, { id: null, roleCode: '', roleName: '', status: 1, remark: '' })
  dialogVisible.value = true
  nextTickClear()
}

function nextTickClear() {
  setTimeout(() => treeRef.value?.setCheckedKeys([]), 0)
}

async function openEdit(row: any) {
  Object.assign(form, { id: row.id, roleCode: row.roleCode, roleName: row.roleName, status: row.status, remark: row.remark })
  dialogVisible.value = true
  const res = await getRolePermissions(row.id)
  setTimeout(() => treeRef.value?.setCheckedKeys(res.data), 0)
}

async function handleSave() {
  if (!form.roleCode || !form.roleName) return ElMessage.warning('请填写角色编码和名称')
  const checked = treeRef.value?.getCheckedKeys() || []
  const permissionIds = collectWithAncestors(checked)
  try {
    if (form.id) await updateRole({ ...form, permissionIds })
    else await addRole({ ...form, permissionIds })
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

function collectWithAncestors(ids: number[]) {
  const set = new Set<number>(ids)
  ids.forEach((id) => {
    let p = parentMap.get(id)
    while (p != null) {
      set.add(p)
      p = parentMap.get(p)
    }
  })
  return [...set]
}

async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定删除角色「${row.roleName}」吗？`, '提示', { type: 'warning' })
  try {
    await deleteRole(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch (e) {}
}

onMounted(async () => {
  loadData()
  const res = await getPermissionTree()
  permTree.value = res.data
  buildParentMap(res.data)
})
</script>

<style scoped>
.perm-tree {
  width: 100%;
  max-height: 300px;
  overflow: auto;
  border: 1px solid var(--border);
  border-radius: 6px;
  padding: 8px;
}
</style>
