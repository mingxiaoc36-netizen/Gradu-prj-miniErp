package com.warehouse.inventory.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.entity.InventoryRecord;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.inventory.mapper.InventoryRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 库存过账服务：入库、出库、盘点调整，统一写库存流水。
 * 方法不自行开启事务，由调用方（采购/销售/盘点服务）在事务内调用，
 * 保证库存变化与流水在同一事务中提交或回滚。
 *
 * <p>并发口径（方案 §5.4、§6.5）：先用 {@code SELECT ... FOR UPDATE} 取得变动前库存作为流水基准，
 * 再用<b>单条 UPDATE</b> 在数据库内完成数量变更；出库与盘亏使用带 {@code quantity + delta >= 0}
 * 条件的原子更新，影响行数不为 1 即视为库存不足，由外层事务整单回滚。</p>
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryMapper inventoryMapper;
    private final InventoryRecordMapper recordMapper;

    /**
     * 入库（增加库存，首次入库自动创建零库存行）
     *
     * @return 本次生成的库存流水（含 ID、变动量与变动后库存），供完成回执引用
     */
    public InventoryRecord stockIn(Long warehouseId, Long productId, BigDecimal qty,
                        String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                        Long operatorId, String remark) {
        Inventory inv = lockOrCreate(warehouseId, productId);
        // 流水三要素：before 为变动前库存（锁内读取），after = before + 本次变动量，据此每笔流水都可追溯
        BigDecimal before = inv.getQuantity();
        inventoryMapper.changeQuantity(inv.getId(), qty);
        BigDecimal after = before.add(qty);
        return writeRecord(bizType, bizOrderId, bizOrderNo, bizItemId, warehouseId, productId,
                qty, before, after, operatorId, remark);
    }

    /**
     * 出库（扣减库存，不足则整单回滚）
     *
     * @return 本次生成的库存流水（含 ID、变动量与变动后库存）
     */
    public InventoryRecord stockOut(Long warehouseId, Long productId, BigDecimal qty,
                         String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                         Long operatorId, String remark) {
        // 行级锁锁定库存行，取到稳定的变动前库存，同时与并发扣减互斥
        Inventory inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        // 库存行不存在等同库存不足，不在此处建行（方案 §5.4：出库缺少库存行视为不足）
        if (inv == null) {
            throw new BusinessException(BizConstant.MSG_INSUFFICIENT_STOCK);
        }
        BigDecimal before = inv.getQuantity();
        // 扣减与余额判断在一条 UPDATE 内完成；影响行数不为 1 说明余额不足，整单回滚
        int affected = inventoryMapper.changeQuantityIfEnough(inv.getId(), qty.negate());
        if (affected != 1) {
            throw new BusinessException(BizConstant.MSG_INSUFFICIENT_STOCK);
        }
        BigDecimal after = before.subtract(qty);
        // 出库按负的变动量记账，使 before + change = after 与入库、盘点口径一致
        return writeRecord(bizType, bizOrderId, bizOrderNo, bizItemId, warehouseId, productId,
                qty.negate(), before, after, operatorId, remark);
    }

    /**
     * 盘点差异调整（difference = 实际 - 账面，可正可负，调整后库存不得为负）
     *
     * @return 本次生成的库存流水（含 ID、变动量与变动后库存）
     */
    public InventoryRecord adjust(Long warehouseId, Long productId, BigDecimal difference,
                       String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                       Long operatorId, String remark) {
        Inventory inv = lockOrCreate(warehouseId, productId);
        BigDecimal before = inv.getQuantity();
        BigDecimal after = before.add(difference);
        if (difference.signum() >= 0) {
            inventoryMapper.changeQuantity(inv.getId(), difference);
        } else {
            // 盘亏等同扣减：同样走带条件的原子更新，保证调整后库存不会为负
            int affected = inventoryMapper.changeQuantityIfEnough(inv.getId(), difference);
            if (affected != 1) {
                throw new BusinessException("盘点调整后库存不能为负");
            }
        }
        return writeRecord(bizType, bizOrderId, bizOrderNo, bizItemId, warehouseId, productId,
                difference, before, after, operatorId, remark);
    }

    /**
     * 按业务类型与明细 ID 批量查流水，供"已完成单据重试"时重建完成回执。
     * 依赖唯一约束 uk_inventory_record_source(biz_type, biz_item_id)，每条明细至多一条流水。
     */
    public List<InventoryRecord> findRecords(String bizType, Collection<Long> bizItemIds) {
        if (bizItemIds == null || bizItemIds.isEmpty()) {
            return List.of();
        }
        return recordMapper.selectList(Wrappers.<InventoryRecord>lambdaQuery()
                .eq(InventoryRecord::getBizType, bizType)
                .in(InventoryRecord::getBizItemId, bizItemIds));
    }

    /**
     * 锁定库存行，不存在时创建零库存行（仅入库/盘盈可用，出库不得建行）
     */
    private Inventory lockOrCreate(Long warehouseId, Long productId) {
        // 先加行锁；库存行不存在（首次入库）时新建零库存行，再重新加锁取回
        Inventory inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        if (inv == null) {
            Inventory created = new Inventory();
            created.setWarehouseId(warehouseId);
            created.setProductId(productId);
            created.setQuantity(BigDecimal.ZERO);
            created.setMinimumQuantity(BigDecimal.ZERO);
            created.setVersion(0);
            inventoryMapper.insert(created);
            // 重新加锁读取，拿到数据库落库后的行（含主键与 version），供本次变动使用
            inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        }
        return inv;
    }

    /**
     * 写库存流水并返回流水实体。
     * 三要素满足 before + change = after，任一时点都能反推并核对库存变化。
     */
    private InventoryRecord writeRecord(String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                             Long warehouseId, Long productId, BigDecimal change,
                             BigDecimal before, BigDecimal after, Long operatorId, String remark) {
        InventoryRecord record = new InventoryRecord();
        record.setRecordNo(generateRecordNo());
        record.setBizType(bizType);
        record.setBizOrderId(bizOrderId);
        record.setBizOrderNo(bizOrderNo);
        record.setBizItemId(bizItemId);
        record.setWarehouseId(warehouseId);
        record.setProductId(productId);
        record.setChangeQuantity(change);
        record.setBeforeQuantity(before);
        record.setAfterQuantity(after);
        record.setOperatorId(operatorId);
        record.setOccurredAt(LocalDateTime.now());
        record.setRemark(remark);
        recordMapper.insert(record);
        return record;
    }

    private String generateRecordNo() {
        // 流水号：IR 前缀 + 毫秒时间戳 + 3 位随机数，降低同毫秒内重号概率
        return "IR" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
