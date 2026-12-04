<template>
  <el-dialog
    :model-value="modelValue"
    title="完成回执"
    width="760px"
    @update:model-value="(v: boolean) => emit('update:modelValue', v)"
  >
    <template v-if="receipt">
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="单据号">{{ receipt.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag size="small" type="success">已完成</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="操作人">{{ receipt.operatorName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="完成时间">{{ receipt.completedAt || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="hasDifferenceFlag" label="是否存在差异">
          {{ receipt.hasDifference ? '有差异，已按差异过账' : '无差异，未产生调整流水' }}
        </el-descriptions-item>
      </el-descriptions>

      <el-table :data="receipt.items" border size="small" style="margin-top: 12px" max-height="320">
        <el-table-column prop="productCode" label="商品编码" width="100" />
        <el-table-column prop="productName" label="商品名称" min-width="200" show-overflow-tooltip />
        <el-table-column label="变动量" width="110" align="right">
          <template #default="{ row }">
            <span :class="Number(row.changeQuantity) < 0 ? 'qty-down' : 'qty-up'">{{ signed(row.changeQuantity) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="afterQuantity" label="变动后库存" width="110" align="right" />
        <el-table-column label="流水 ID" width="110" align="right">
          <template #default="{ row }">
            <span v-if="row.recordId">{{ row.recordId }}</span>
            <span v-else class="no-record">无差异</span>
          </template>
        </el-table-column>
      </el-table>

      <p class="receipt-tip">
        回执由持久保存的单据状态、操作人、完成时间与库存流水生成，不含当前库存；
        对同一单据重复完成会返回这同一份回执，不会重复过账。
      </p>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
/*
 * 完成回执弹窗（采购入库 / 销售出库 / 盘点完成共用）。
 * 数据直接来自后端 complete 接口的返回值：单据状态、操作人、完成时间、
 * 逐明细的变动量、变动后库存与对应库存流水 ID —— 用它证明"一次完成只产生一次流水"。
 */
import { computed } from 'vue'

const props = defineProps<{ modelValue: boolean; receipt: any }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

/** 盘点单才有"是否有差异"这一行，采购/销售不显示 */
const hasDifferenceFlag = computed(
  () => props.receipt?.hasDifference !== null && props.receipt?.hasDifference !== undefined,
)

/** 变动量带符号展示：入库/盘盈为 +，出库/盘亏为 - */
function signed(value: any) {
  const num = Number(value)
  if (Number.isNaN(num)) return '-'
  return num > 0 ? `+${num}` : `${num}`
}
</script>

<style scoped>
.qty-up {
  font-weight: 500;
  color: var(--success-strong);
}

.qty-down {
  font-weight: 500;
  color: var(--danger-strong);
}

.no-record {
  color: var(--text-disabled);
}

.receipt-tip {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--text-secondary);
}
</style>
