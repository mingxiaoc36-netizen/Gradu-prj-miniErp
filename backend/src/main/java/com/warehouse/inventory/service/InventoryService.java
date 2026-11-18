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
        // 流水三要素：before 为变动前库存，after = before + 本次变动量，据此每笔流水都可追溯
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
        // 行级锁锁定库存行，防止并发出库把库存扣成负数（超卖）
        Inventory inv = inventoryMapper.selectForUpdate(warehouseId, productId);
        // 库存充足校验：不足立即抛异常，由调用方事务回滚整单，不留下部分扣减
        if (inv == null || inv.getQuantity().compareTo(qty) < 0) {
            throw new BusinessException("库存不足");
        }
        BigDecimal before = inv.getQuantity();
        BigDecimal after = before.subtract(qty);
        updateInventory(inv, after);
        // 出库按负的变动量记账，使 before + change = after 与入库、盘点口径一致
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
        // 差异可正可负，但调整后的账面库存不允许为负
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

    private void updateInventory(Inventory inv, BigDecimal newQuantity) {
        inv.setQuantity(newQuantity);
        // 版本号自增，配合乐观锁插件防止并发更新相互覆盖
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
        // 三要素满足 before + change = after，任一时点都能反推并核对库存变化
        record.setChangeQuantity(change);
        record.setBeforeQuantity(before);
        record.setAfterQuantity(after);
        record.setOperatorId(operatorId);
        record.setOccurredAt(LocalDateTime.now());
        record.setRemark(remark);
        recordMapper.insert(record);
    }

    private String generateRecordNo() {
        // 流水号：IR 前缀 + 毫秒时间戳 + 3 位随机数，降低同毫秒内重号概率
        return "IR" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
