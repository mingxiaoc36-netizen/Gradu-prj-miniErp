<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">仓库管理</div>
        <div class="page-subtitle">首版使用单一默认仓库</div>
      </div>
    </div>

    <!-- 仓库概况卡：档案信息 + 库存概览 -->
    <section v-if="current" class="wh-overview" v-loading="loading">
      <div class="wh-info">
        <div class="wh-name">
          {{ current.warehouseName }}
          <el-tag :type="current.activeStocktakeId ? 'warning' : 'success'" size="small">
            {{ current.activeStocktakeId ? '盘点冻结中' : '正常' }}
          </el-tag>
        </div>
        <div class="wh-meta">
          <span class="wh-meta-item">仓库编码：{{ current.warehouseCode }}</span>
          <span class="wh-meta-item">负责人：{{ current.managerName || '未指定' }}</span>
          <span class="wh-meta-item">地址：{{ current.address || '—' }}</span>
        </div>
      </div>
      <div class="wh-stats">
        <div class="wh-stat">
          <em>{{ overview.productKindCount ?? '—' }}</em>
          <label>库存商品种类</label>
        </div>
        <div class="wh-stat">
          <em>{{ overview.totalQuantity != null ? Number(overview.totalQuantity) : '—' }}</em>
          <label>库存总量</label>
        </div>
        <div class="wh-stat">
          <em :class="{ 'is-danger': Number(overview.lowStockCount) > 0 }">
            {{ overview.lowStockCount ?? '—' }}
          </em>
          <label>低库存商品</label>
        </div>
      </div>
    </section>

    <div class="card-panel">
      <el-table :data="list" v-loading="loading">
        <el-table-column prop="warehouseCode" label="仓库编码" width="140" />
        <el-table-column prop="warehouseName" label="仓库名称" min-width="180" />
        <el-table-column label="负责人" width="120">
          <template #default="{ row }">
            {{ row.managerName || '—' }}
          </template>
        </el-table-column>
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
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="仓库名称" prop="warehouseName">
          <el-input v-model="form.warehouseName" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item label="负责人" prop="managerId">
          <el-select v-model="form.managerId" placeholder="请选择负责人" clearable style="width: 100%">
            <el-option
              v-for="u in userOptions"
              :key="u.id"
              :label="u.realName"
              :value="u.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="地址" prop="address">
          <el-input v-model="form.address" maxlength="255" />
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
 *
 * 顶部概况卡展示档案信息（编码/负责人/地址/盘点状态）与库存概览（商品种类/总量/低库存数）；
 * 列表中"盘点状态"来自 activeStocktakeId：非空表示当前仓库正处于盘点冻结期，
 * 此时业务单据会被后端限制，解冻（盘点完成/取消）后恢复正常。
 */
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { getWarehouseList, getWarehouseOverview, getUserList, updateWarehouse } from '@/api'

// ===== 列表与概况数据 =====
const loading = ref(false)
const list = ref<any[]>([])
const overview = ref<any>({})
const userOptions = ref<any[]>([])

// 单仓库：概况卡直接取列表第一条
const current = computed(() => list.value[0] || null)

// ===== 弹窗状态 =====
const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const form = reactive<any>({})

// ===== 表单校验规则 =====
const rules: FormRules = {
  warehouseName: [{ required: true, message: '请填写仓库名称', trigger: 'blur' }],
}

/** 加载仓库列表与概况（负责人下拉数据一并加载） */
async function loadData() {
  loading.value = true
  try {
    const [whRes, userRes] = await Promise.all([getWarehouseList(), getUserList()])
    list.value = whRes.data
    userOptions.value = userRes.data
    if (list.value.length) {
      const ovRes = await getWarehouseOverview(list.value[0].id)
      overview.value = ovRes.data
    }
  } finally {
    loading.value = false
  }
}

/** 打开编辑弹窗：拷贝行数据到 form（仓库编码不可改） */
function openEdit(row: any) {
  Object.assign(form, {
    id: row.id,
    warehouseName: row.warehouseName,
    managerId: row.managerId,
    address: row.address,
  })
  dialogVisible.value = true
}

/** 提交保存：先走表单校验，通过后调用更新接口，成功后关闭弹窗并刷新 */
async function handleSave() {
  try {
    // 校验失败会 reject 并已显示表单错误，这里一并 catch 避免未处理异常
    await formRef.value?.validate()
    await updateWarehouse({
      id: form.id,
      warehouseName: form.warehouseName,
      managerId: form.managerId ?? null,
      address: form.address ?? null,
    })
    ElMessage.success('保存成功')
    dialogVisible.value = false
    loadData()
  } catch (e) {
    /* 校验失败或接口错误已由拦截器/表单统一提示 */
  }
}

onMounted(loadData)
</script>

<style scoped>
/* ==================== 概况卡 ==================== */
.wh-overview {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  align-items: center;
  justify-content: space-between;
  padding: 20px 22px;
  margin-bottom: var(--content-gap);
  background: var(--surface);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}

.wh-info {
  min-width: 0;
}

.wh-name {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 10px;
  font-size: 20px;
  font-weight: 600;
  line-height: 28px;
  color: var(--text-strong);
}

.wh-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
}

.wh-meta-item {
  font-size: 12.5px;
  color: var(--text-secondary);
}

/* ==================== 库存统计 ==================== */
.wh-stats {
  display: flex;
  gap: 12px;
}

.wh-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  min-width: 110px;
  padding: 12px 16px;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
}

.wh-stat em {
  font-size: 22px;
  font-weight: 600;
  line-height: 28px;
  color: var(--text-strong);
  font-variant-numeric: tabular-nums;
}

.wh-stat em.is-danger {
  color: var(--danger);
}

.wh-stat label {
  margin-top: 2px;
  font-size: 11px;
  color: var(--text-secondary);
}

@media (max-width: 720px) {
  .wh-stats {
    width: 100%;
  }

  .wh-stat {
    flex: 1;
    min-width: 0;
  }
}
</style>
