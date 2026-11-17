package com.warehouse.inventory.service;

import com.warehouse.common.BusinessException;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.entity.InventoryRecord;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.inventory.mapper.InventoryRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 库存过账服务：入库、出库、盘点调整，统一写库存流水。
 * 方法不自行开启事务，由调用方（采购/销售/盘点服务）在事务内调用，
 * 保证库存变化与流水在同一事务中提交或回滚。
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private final InventoryMapper inventoryMapper;
    private final InventoryRecordMapper recordMapper;

    /**
     * 入库（增加库存，首次入库自动创建零库存行）
     */
    public void stockIn(Long warehouseId, Long productId, BigDecimal qty,
                        String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                        Long operatorId, String remark) {
        Inventory inv = lockOrCreate(warehouseId, productId);
        BigDecimal before = inv.getQuantity();
        BigDecimal after = before.add(qty);
        updateInventory(inv, after);
        writeRecord(bizType, bizOrderId, bizOrderNo, bizItemId, warehouseId, productId,
                qty, before, after, operatorId, remark);
    }

    /**
     * 出库（扣减库存，不足则整单回滚）
     */
    public void stockOut(Long warehouseId, Long productId, BigDecimal qty,
                         String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                         Long operatorId, String remark) {
        Inventory inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        if (inv == null || inv.getQuantity().compareTo(qty) < 0) {
            throw new BusinessException("库存不足");
        }
        BigDecimal before = inv.getQuantity();
        BigDecimal after = before.subtract(qty);
        updateInventory(inv, after);
        writeRecord(bizType, bizOrderId, bizOrderNo, bizItemId, warehouseId, productId,
                qty.negate(), before, after, operatorId, remark);
    }

    /**
     * 盘点差异调整（difference = 实际 - 账面，可正可负，调整后库存不得为负）
     */
    public void adjust(Long warehouseId, Long productId, BigDecimal difference,
                       String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
                       Long operatorId, String remark) {
        Inventory inv = lockOrCreate(warehouseId, productId);
        BigDecimal before = inv.getQuantity();
        BigDecimal after = before.add(difference);
        if (after.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("盘点调整后库存不能为负");
        }
        updateInventory(inv, after);
        writeRecord(bizType, bizOrderId, bizOrderNo, bizItemId, warehouseId, productId,
                difference, before, after, operatorId, remark);
    }

    /**
     * 锁定库存行，不存在时在仓库锁保护下创建零库存行
     */
    private Inventory lockOrCreate(Long warehouseId, Long productId) {
        Inventory inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        if (inv == null) {
            Inventory created = new Inventory();
            created.setWarehouseId(warehouseId);
            created.setProductId(productId);
            created.setQuantity(BigDecimal.ZERO);
            created.setMinimumQuantity(BigDecimal.ZERO);
            created.setVersion(0);
            inventoryMapper.insert(created);
            inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        }
        return inv;
    }

    private void updateInventory(Inventory inv, BigDecimal newQuantity) {
        inv.setQuantity(newQuantity);
        inv.setVersion(inv.getVersion() + 1);
        inventoryMapper.updateById(inv);
    }

    private void writeRecord(String bizType, Long bizOrderId, String bizOrderNo, Long bizItemId,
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
    }

    private String generateRecordNo() {
        return "IR" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
