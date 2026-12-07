<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">商品分类</div>
        <div class="page-subtitle">支持两级分类管理</div>
      </div>
      <el-button type="primary" @click="openAdd(null)">新增分类</el-button>
    </div>

    <div class="card-panel">
      <el-table :data="treeData" row-key="id" :tree-props="{ children: 'children' }" v-loading="loading">
        <el-table-column prop="categoryName" label="分类名称" min-width="200" />
        <el-table-column prop="categoryCode" label="分类编码" width="160" />
        <el-table-column prop="sortNo" label="排序" width="80" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openAdd(row)">添加子类</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 新增/编辑弹窗 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑分类' : '新增分类'" width="440px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="上级分类">
          <el-select v-model="form.parentId" placeholder="不选则为一级分类" clearable style="width: 100%">
            <el-option v-for="c in rootCategories" :key="c.id" :label="c.categoryName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="分类名称" required>
          <el-input v-model="form.categoryName" placeholder="请输入分类名称" />
        </el-form-item>
        <el-form-item label="分类编码" required>
          <el-input v-model="form.categoryCode" placeholder="请输入分类编码" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortNo" :min="0" />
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
 * 商品分类页：维护商品的两级分类树（一级分类 + 子分类），供商品建档时归类使用。
 * 关键流程：后端返回带 children 的树形结构 → 前端用 el-table 的 tree-props 直接展开显示；
 *          新增时可指定 parentId（不选则为一级分类），编辑/删除均针对单个节点。
 * 注意：删除分类的校验（是否已被商品引用）由后端负责，前端只发起请求并刷新树。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCategoryTree, addCategory, updateCategory, deleteCategory } from '@/api'

// ===== 列表数据 =====
const loading = ref(false)
const treeData = ref<any[]>([]) // 分类树，每个节点含 children 子节点数组

// ===== 弹窗状态 =====
const dialogVisible = ref(false)
const form = reactive<any>({ id: null, parentId: null, categoryName: '', categoryCode: '', sortNo: 0, status: 1 })

// ===== 派生数据 =====
// 上级分类下拉的可选项。当前直接取整个分类树；后端应阻止把节点挂到自身/其子下形成环
const rootCategories = computed(() => treeData.value)

/** 加载分类树列表 */
async function loadData() {
  loading.value = true
  try {
    const res = await getCategoryTree()
    treeData.value = res.data
  } finally {
    loading.value = false
  }
}

/**
 * 打开新增弹窗。
 * @param parent 传入某节点表示"添加子类"（parentId 预置为该节点 id）；传 null 表示新增一级分类
 */
function openAdd(parent: any) {
  Object.assign(form, { id: null, parentId: parent?.id ?? null, categoryName: '', categoryCode: '', sortNo: 0, status: 1 })
  dialogVisible.value = true
}

/** 打开编辑弹窗：把行数据拷贝到 form（id 保留，提交时走更新分支） */
function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

/** 提交保存：必填校验后，依据 form.id 决定走新增还是更新，成功后关闭弹窗并刷新树 */
async function handleSave() {
  if (!form.categoryName || !form.categoryCode) {
    ElMessage.warning('请填写分类名称和编码')
    return
  }
  try {
    if (form.id) {
      await updateCategory(form)
    } else {
      await addCategory(form)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

/** 删除分类：二次确认后调用删除接口，成功后刷新树 */
async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定删除分类「${row.categoryName}」吗？`, '提示', { type: 'warning' })
  try {
    await deleteCategory(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>
