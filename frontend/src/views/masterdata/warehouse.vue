<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">仓库管理</div>
        <div class="page-subtitle">首版使用单一默认仓库</div>
      </div>
    </div>

    <div class="card-panel">
      <el-table :data="list" v-loading="loading">
        <el-table-column prop="warehouseCode" label="仓库编码" width="140" />
        <el-table-column prop="warehouseName" label="仓库名称" min-width="180" />
        <el-table-column prop="address" label="地址" min-width="220" show-overflow-tooltip />
        <el-table-column label="盘点状态" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="row.activeStocktakeId ? 'warning' : 'success'" size="small">
              {{ row.activeStocktakeId ? '盘点冻结中' : '正常' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" title="编辑仓库" width="480px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="仓库名称" required>
          <el-input v-model="form.warehouseName" />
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
 * 仓库管理页：首版固定使用单一默认仓库，因此只提供编辑，不提供新增/删除。
 * 列表中"盘点状态"来自 activeStocktakeId：非空表示当前仓库正处于盘点冻结期，
 * 此时业务单据会被后端限制，解冻（盘点完成/取消）后恢复正常。
 */
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getWarehouseList, updateWarehouse } from '@/api'

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])

// ===== 弹窗状态 =====
const dialogVisible = ref(false)
const form = reactive<any>({})

/** 加载仓库列表 */
async function loadData() {
  loading.value = true
  try {
    const res = await getWarehouseList()
    list.value = res.data
  } finally {
    loading.value = false
  }
}

/** 打开编辑弹窗：拷贝行数据到 form（仓库编码不可改） */
function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

/** 提交保存：校验名称后调用更新接口，成功后关闭弹窗并刷新列表 */
async function handleSave() {
  if (!form.warehouseName) {
    ElMessage.warning('请填写仓库名称')
    return
  }
  try {
    await updateWarehouse(form)
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

onMounted(loadData)
</script>
