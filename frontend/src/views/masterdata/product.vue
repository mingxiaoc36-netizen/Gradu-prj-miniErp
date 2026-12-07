<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">商品管理</div>
        <div class="page-subtitle">维护智能终端与电脑办公类电子产品主数据</div>
      </div>
      <div class="page-header-actions">
        <el-button type="primary" @click="openAdd">
          <el-icon><Plus /></el-icon>
          新增商品
        </el-button>
      </div>
    </div>

    <div class="card-panel product-workspace">
      <!-- 左侧分类树：对齐帝杰安产品/库存页的分类侧栏 -->
      <aside class="category-aside">
        <div class="aside-head">
          <span>商品分类</span>
          <el-tag type="info" size="small">{{ categoryCount }} 类</el-tag>
        </div>
        <el-input
          v-model="categoryFilter"
          class="category-search"
          placeholder="搜索分类"
          clearable
          :prefix-icon="Search"
        />
        <el-scrollbar class="category-scroll">
          <el-tree
            ref="categoryTreeRef"
            :data="categoryTreeWithAll"
            :props="{ label: 'categoryName', children: 'children' }"
            node-key="id"
            default-expand-all
            highlight-current
            :expand-on-click-node="false"
            :filter-node-method="filterCategoryNode"
            @node-click="handleCategoryClick"
          >
            <template #default="{ data }">
              <span class="category-node">
                <el-icon>
                  <component :is="data.id === ALL_CATEGORY ? 'Grid' : (data.children && data.children.length ? 'Folder' : 'Document')" />
                </el-icon>
                <span class="category-name">{{ data.categoryName }}</span>
              </span>
            </template>
          </el-tree>
        </el-scrollbar>
      </aside>

      <!-- 右侧商品表 -->
      <section class="product-main">
        <div class="search-bar">
          <div class="filter-item">
            <label>商品</label>
            <el-input
              v-model="query.keyword"
              placeholder="编码 / 名称 / 条码"
              clearable
              @keyup.enter="loadData"
            />
          </div>
          <div class="filter-actions">
            <span class="result-count">共 {{ total }} 件电子产品</span>
            <el-button type="primary" @click="loadData">
              <el-icon><Search /></el-icon>
              <span>查询</span>
            </el-button>
            <el-button @click="resetQuery">
              <el-icon><RefreshLeft /></el-icon>
              <span>重置</span>
            </el-button>
          </div>
        </div>

        <el-table :data="list" v-loading="loading">
          <el-table-column label="商品信息" min-width="200">
            <template #default="{ row }">
              <div class="product-cell">
                <span class="product-thumb">
                  <el-icon><Goods /></el-icon>
                </span>
                <div class="product-text">
                  <b>{{ row.productName }}</b>
                  <small>{{ row.productCode }}<template v-if="row.barcode"> · {{ row.barcode }}</template></small>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="categoryName" label="分类" width="96" />
          <el-table-column prop="specification" label="规格" min-width="120" show-overflow-tooltip />
          <el-table-column prop="unitName" label="单位" width="60" align="center" />
          <el-table-column label="采购价" width="104" align="right">
            <template #default="{ row }">
              <span class="tabular-nums">¥{{ money(row.purchasePrice) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="销售价" width="104" align="right">
            <template #default="{ row }">
              <span class="price-text tabular-nums">¥{{ money(row.salePrice) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="88" align="center">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
                {{ row.status === 1 ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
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
      </section>
    </div>

    <!-- 新增 / 编辑商品 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑商品' : '新增商品'" width="640px">
      <el-form :model="form" label-width="100px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="商品编码" required>
              <el-input v-model="form.productCode" :disabled="!!form.id" placeholder="如：P009" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品名称" required>
              <el-input v-model="form.productName" placeholder="如：华为 Mate 70 Pro" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="商品分类" required>
              <el-tree-select
                v-model="form.categoryId"
                :data="categoryTree"
                :props="{ label: 'categoryName', value: 'id', children: 'children' }"
                check-strictly
                placeholder="请选择分类"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="条码">
              <el-input v-model="form.barcode" placeholder="扫码或手动录入" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="规格型号">
              <el-input v-model="form.specification" placeholder="如：12GB+512GB" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计量单位" required>
              <el-input v-model="form.unitName" placeholder="如：台 / 件 / 套" />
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

      <!-- AI 智能识别：只在新增加载，编辑已有商品时不出现，避免误覆盖 -->
      <AiExtractPanel
        v-if="!form.id"
        ref="aiPanelRef"
        entity-type="PRODUCT"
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
 * 商品管理页：帝杰安智慧工厂风格的「左分类树 + 右商品表」布局。
 * 商品定位为电子产品（智能手机 / 平板 / 穿戴 / 智能家居 / 笔记本 / 显示器 / 外设 / 网络设备）。
 * 业务逻辑保持不变：分页查询、分类筛选、新增/编辑、停用（逻辑删除）。
 */
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { getProductPage, getCategoryTree, addProduct, updateProduct, deleteProduct } from '@/api'
import AiExtractPanel from '@/components/AiExtractPanel.vue'
import { applyExtractedFields } from '@/utils/aiFill'

const ALL_CATEGORY = '__all__'

/** AI 智能识别的演示文本，方便答辩时现场展示 */
const AI_SAMPLE_TEXT =
  '商品编码：P009，商品名称：华为 Mate 70 Pro，分类：智能手机，规格型号：12GB+512GB，' +
  '计量单位：台，采购价：5200 元，销售价：6499 元，条码：6901234567892'

// ===== 列表数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const total = ref(0)
const categoryTree = ref<any[]>([])
const categoryTreeRef = ref()
const categoryFilter = ref('')

// ===== 弹窗状态 =====
const dialogVisible = ref(false)
const form = reactive<any>({})
const aiPanelRef = ref()

// ===== 查询条件 =====
const query = reactive<any>({ pageNum: 1, pageSize: 10, keyword: '', categoryId: null })

// 左侧树：追加“全部商品”根节点
const categoryTreeWithAll = computed(() => [
  { id: ALL_CATEGORY, categoryName: '全部商品', children: categoryTree.value },
])

// 分类数量（仅一级 + 二级）
const categoryCount = computed(() => {
  const count = (nodes: any[]): number =>
    nodes.reduce((sum, node) => sum + 1 + (node.children?.length ? count(node.children) : 0), 0)
  return count(categoryTree.value)
})

function money(value: any) {
  return Number(value || 0).toFixed(2)
}

/** 加载商品分页列表（条件来自 query） */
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

/** 重置查询条件（关键字、分类、回第一页）并重新加载 */
function resetQuery() {
  query.keyword = ''
  query.categoryId = null
  query.pageNum = 1
  categoryFilter.value = ''
  categoryTreeRef.value?.setCurrentKey(ALL_CATEGORY)
  loadData()
}

/** 点击分类节点：切换筛选并回到第一页 */
function handleCategoryClick(data: any) {
  query.categoryId = data.id === ALL_CATEGORY ? null : data.id
  query.pageNum = 1
  loadData()
}

/** 分类树关键字过滤 */
function filterCategoryNode(value: string, data: any) {
  if (!value) return true
  return String(data.categoryName || '').includes(value)
}

watch(categoryFilter, (value) => {
  categoryTreeRef.value?.filter(value)
})

/** 打开新增弹窗：重置表单，status 默认启用 */
function openAdd() {
  aiPanelRef.value?.reset()
  Object.assign(form, {
    id: null,
    productCode: '',
    productName: '',
    categoryId: null,
    barcode: '',
    specification: '',
    unitName: '',
    purchasePrice: 0,
    salePrice: 0,
    status: 1,
  })
  dialogVisible.value = true
}

/** AI 识别结果回填：只填空白字段；价格默认 0 也视为空白，便于回填 */
function applyAiFields(fields: Record<string, any>) {
  applyExtractedFields(form, fields, ['purchasePrice', 'salePrice'])
}

/** 打开编辑弹窗：拷贝行数据到 form，保留 id 走更新分支 */
function openEdit(row: any) {
  Object.assign(form, { ...row })
  dialogVisible.value = true
}

/** 提交保存：必填校验后按 form.id 决定新增或更新，成功后关闭弹窗并刷新列表 */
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

/** 停用商品（逻辑删除，改 status=0）：二次确认后提交，历史单据仍保留该商品信息 */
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
  await nextTick()
  categoryTreeRef.value?.setCurrentKey(ALL_CATEGORY)
})
</script>

<style scoped>
/* 工作区：左树右表。高度由外层 .card-panel 的剩余空间决定，不再写死最小高度 */
.product-workspace {
  display: flex;
  flex: 1;
  flex-direction: row;
  min-height: 0;
  padding: 0;
  overflow: hidden;
}

.category-aside {
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  width: 216px;
  padding: 14px 12px;
  background: var(--surface);
  border-right: 1px solid var(--border-subtle);
}

.aside-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 2px 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-strong);
}

.category-search {
  margin-bottom: 8px;
}

.category-search :deep(.el-input__wrapper) {
  min-height: 30px;
  background: var(--surface);
}

.category-scroll {
  flex: 1;
  min-height: 0;
}

.category-node {
  display: flex;
  gap: 7px;
  align-items: center;
  min-width: 0;
  font-size: 13px;
}

.category-node .el-icon {
  flex-shrink: 0;
  font-size: 15px;
  color: var(--text-disabled);
}

.category-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.category-aside :deep(.el-tree) {
  background: transparent;
}

.category-aside :deep(.el-tree-node__content) {
  height: 32px;
  margin: 1px 0;
}

.category-aside :deep(.el-tree-node.is-current > .el-tree-node__content) .el-icon {
  color: var(--primary);
}

/* 右侧主体：纵向布局，搜索区固定、表格占满剩余高度并内部滚动 */
.product-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  padding: 16px;
}

/* 商品表列多，单元格左右留白略收窄，给内容更多显示空间 */
.product-main :deep(.el-table .cell) {
  padding: 0 12px;
}

.result-count {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
}

.product-cell {
  display: flex;
  gap: 10px;
  align-items: center;
  min-width: 0;
}

.product-thumb {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-size: 17px;
  color: var(--primary);
  background: var(--primary-soft);
  border-radius: 8px;
}

.product-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.product-text b {
  overflow: hidden;
  font-size: 13px;
  font-weight: 500;
  line-height: 19px;
  color: var(--text-strong);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-text small {
  overflow: hidden;
  font-size: 11px;
  line-height: 16px;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.price-text {
  font-weight: 600;
  color: var(--primary);
}

@media (max-width: 960px) {
  .product-workspace {
    flex-direction: column;
    min-height: 0;
  }

  .category-aside {
    width: 100%;
    max-height: 240px;
    border-right: none;
    border-bottom: 1px solid var(--border-subtle);
  }
}
</style>
