<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">商品管理</div>
        <div class="page-subtitle">维护商品主数据</div>
      </div>
      <el-button type="primary" @click="openAdd">新增商品</el-button>
    </div>

    <div class="card-panel">
      <div class="search-bar">
        <el-input v-model="query.keyword" placeholder="编码 / 名称 / 条码" clearable style="width: 220px" @keyup.enter="loadData" />
        <el-tree-select
          v-model="query.categoryId"
          :data="categoryTree"
          :props="{ label: 'categoryName', value: 'id', children: 'children' }"
          placeholder="全部分类"
          clearable
          check-strictly
          style="width: 180px"
          @change="loadData"
        />
        <el-button type="primary" @click="loadData">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="productCode" label="编码" width="110" />
        <el-table-column prop="productName" label="商品名称" min-width="160" />
        <el-table-column prop="categoryName" label="分类" width="110" />
        <el-table-column prop="specification" label="规格" min-width="120" show-overflow-tooltip />
        <el-table-column prop="unitName" label="单位" width="70" align="center" />
        <el-table-column prop="purchasePrice" label="采购价(¥)" width="100" align="right" />
        <el-table-column prop="salePrice" label="销售价(¥)" width="100" align="right" />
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
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @size-change="loadData"
          @current-change="loadData"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑商品' : '新增商品'" width="560px">
      <el-form :model="form" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="商品编码" required>
              <el-input v-model="form.productCode" :disabled="!!form.id" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品名称" required>
              <el-input v-model="form.productName" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品分类" required>
              <el-tree-select
                v-model="form.categoryId"
                :data="categoryTree"
                :props="{ label: 'categoryName', value: 'id', children: 'children' }"
                check-strictly
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="条码">
              <el-input v-model="form.barcode" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规格">
              <el-input v-model="form.specification" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计量单位" required>
              <el-input v-model="form.unitName" placeholder="如：箱 / 袋 / 瓶" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="采购价(¥)">
              <el-input-number v-model="form.purchasePrice" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="销售价(¥)">
              <el-input-number v-model="form.salePrice" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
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
import { getProductPage, getCategoryTree, addProduct, updateProduct, deleteProduct } from '@/api'

const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const categoryTree = ref<any[]>([])
const dialogVisible = ref(false)
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '', categoryId: null })
const form = reactive<any>({})

async function loadData() {
  loading.value = true
  try {
    const res = await getProductPage(query)
    list.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  query.keyword = ''
  query.categoryId = null
  query.pageNum = 1
  loadData()
}

function openAdd() {
  Object.assign(form, { id: null, productCode: '', productName: '', categoryId: null, barcode: '', specification: '', unitName: '', purchasePrice: 0, salePrice: 0, status: 1 })
  dialogVisible.value = true
}

function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

async function handleSave() {
  if (!form.productCode || !form.productName || !form.categoryId || !form.unitName) {
    ElMessage.warning('请填写完整必填项')
    return
  }
  try {
    if (form.id) {
      await updateProduct(form)
    } else {
      await addProduct(form)
    }
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {}
}

async function handleDelete(row: any) {
  await ElMessageBox.confirm(`确定停用商品「${row.productName}」吗？停用后不影响历史记录。`, '提示', { type: 'warning' })
  try {
    await deleteProduct(row.id)
    ElMessage.success('已停用')
    loadData()
  } catch (e) {}
}

onMounted(async () => {
  loadData()
  const res = await getCategoryTree()
  categoryTree.value = res.data
})
</script>
