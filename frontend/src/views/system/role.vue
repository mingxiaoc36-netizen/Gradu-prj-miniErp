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
      <el-form :model="form" label-width="100px">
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
/*
 * 角色管理页：定义角色并为其勾选权限，实现基于角色的访问控制（RBAC）。
 * 权限以树形结构展示（菜单/按钮分级），el-tree 使用 check-strictly，父子勾选互不联动。
 * 关键逻辑：由于父子不联动，保存时不能只提交勾选的叶子节点，
 *          必须用 collectWithAncestors 把每个勾选节点的祖先一并补齐，否则父级菜单不会显示。
 * 角色编码创建后不可修改；停用角色会使该角色的登录用户失去对应权限；删除角色由后端校验是否仍被用户引用。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getRoleList, getPermissionTree, getRolePermissions, addRole, updateRole, deleteRole } from '@/api'

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])

// ===== 弹窗与表单 =====
const dialogVisible = ref(false)
const form = reactive<any>({})

// ===== 权限树 =====
const permTree = ref<any[]>([]) // 权限树数据
const treeRef = ref() // el-tree 实例，用于读写勾选状态
const parentMap = new Map<number, number | null>() // 权限 id → 父权限 id，供补齐祖先使用

/** 加载角色列表 */
async function loadData() {
  loading.value = true
  try {
    const res = await getRoleList()
    list.value = res.data
  } finally {
    loading.value = false
  }
}

/** 递归遍历权限树，建立"子节点 → 父节点"映射（根节点的父为 null） */
function buildParentMap(nodes: any[], parentId: number | null = null) {
  nodes.forEach((n) => {
    parentMap.set(n.id, parentId)
    if (n.children?.length) buildParentMap(n.children, n.id)
  })
}

/** 打开新增弹窗：重置表单，并清空权限树的勾选 */
function openAdd() {
  Object.assign(form, { id: null, roleCode: '', roleName: '', status: 1, remark: '' })
  dialogVisible.value = true
  nextTickClear()
}

/** 等待弹窗与树渲染完成后，清空所有勾选（用 setTimeout 保证 treeRef 已存在） */
function nextTickClear() {
  setTimeout(() => treeRef.value?.setCheckedKeys([]), 0)
}

/** 打开编辑弹窗：回填角色信息，并异步加载该角色已有权限、回显到树上 */
async function openEdit(row: any) {
  Object.assign(form, { id: row.id, roleCode: row.roleCode, roleName: row.roleName, status: row.status, remark: row.remark })
  dialogVisible.value = true
  const res = await getRolePermissions(row.id)
  setTimeout(() => treeRef.value?.setCheckedKeys(res.data), 0)
}

/** 保存角色：读取勾选权限，补齐祖先后提交新增或更新 */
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

/**
 * 权限补齐：对每个勾选节点，沿 parentMap 向上收集所有祖先权限 id。
 * 因为 el-tree 采用 check-strictly（父子不联动），只勾子节点时父节点不会被自动勾选；
 * 若不补齐祖先，用户将因缺少父级菜单权限而无法进入对应页面。用 Set 去重后返回数组。
 */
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

/** 删除角色：二次确认后提交，是否仍被用户引用由后端校验 */
async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定删除角色「${row.roleName}」吗？`, '提示', { type: 'warning' })
  try {
    await deleteRole(row.id)
    ElMessage.success('已删除')
    loadData()
  } catch (e) {}
}

/** 页面挂载：加载角色列表，并拉取权限树、构建父节点映射表 */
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
