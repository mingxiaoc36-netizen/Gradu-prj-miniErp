package com.warehouse.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.inventory.service.InventoryService;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.Supplier;
import com.warehouse.masterdata.entity.Warehouse;
import com.warehouse.masterdata.mapper.ProductMapper;
import com.warehouse.masterdata.mapper.SupplierMapper;
import com.warehouse.masterdata.mapper.WarehouseMapper;
import com.warehouse.purchase.dto.PurchaseSaveRequest;
import com.warehouse.purchase.entity.PurchaseOrder;
import com.warehouse.purchase.entity.PurchaseOrderItem;
import com.warehouse.purchase.mapper.PurchaseOrderItemMapper;
import com.warehouse.purchase.mapper.PurchaseOrderMapper;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 采购单服务：草稿、确认、入库、取消
 */
@Service
@RequiredArgsConstructor
public class PurchaseService {

    private final PurchaseOrderMapper orderMapper;
    private final PurchaseOrderItemMapper itemMapper;
    private final WarehouseMapper warehouseMapper;
    private final SupplierMapper supplierMapper;
    private final ProductMapper productMapper;
    private final SysUserMapper userMapper;
    private final InventoryService inventoryService;

    /**
     * 创建采购草稿
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(PurchaseSaveRequest request, Long userId) {
        // 幂等：相同 clientRequestId 重试时返回原单据
        if (StringUtils.hasText(request.getClientRequestId())) {
            PurchaseOrder exist = orderMapper.selectOne(Wrappers.<PurchaseOrder>lambdaQuery()
                    .eq(PurchaseOrder::getClientRequestId, request.getClientRequestId()));
            if (exist != null) {
                return exist.getId();
            }
        }
        Warehouse warehouse = getDefaultWarehouse();

        PurchaseOrder order = new PurchaseOrder();
        order.setOrderNo(generateOrderNo());
        order.setClientRequestId(StringUtils.hasText(request.getClientRequestId())
                ? request.getClientRequestId() : UUID.randomUUID().toString());
        order.setSupplierId(request.getSupplierId());
        order.setWarehouseId(warehouse.getId());
        order.setOrderDate(request.getOrderDate());
        order.setExpectedArrivalDate(request.getExpectedArrivalDate());
        order.setStatus(BizConstant.DRAFT);
        order.setVersion(0);
        order.setCreatedBy(userId);
        order.setRemark(request.getRemark());
        order.setTotalAmount(calcTotal(request.getItems()));
        orderMapper.insert(order);

        insertItems(order.getId(), request.getItems());
        return order.getId();
    }

    /**
     * 编辑采购草稿（仅 DRAFT 状态）
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, PurchaseSaveRequest request) {
        PurchaseOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("采购单不存在");
        }
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能编辑");
        checkVersion(order, request.getVersion());

        order.setSupplierId(request.getSupplierId());
        order.setOrderDate(request.getOrderDate());
        order.setExpectedArrivalDate(request.getExpectedArrivalDate());
        order.setRemark(request.getRemark());
        order.setTotalAmount(calcTotal(request.getItems()));
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);

        itemMapper.delete(Wrappers.<PurchaseOrderItem>lambdaQuery()
                .eq(PurchaseOrderItem::getPurchaseOrderId, id));
        insertItems(id, request.getItems());
    }

    /**
     * 确认采购单（DRAFT → CONFIRMED）
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, Integer version, Long userId) {
        PurchaseOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("采购单不存在");
        }
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能确认");
        checkVersion(order, version);

        if (order.getExpectedArrivalDate() == null) {
            throw new BusinessException("确认前必须填写预计到货日期");
        }
        if (order.getExpectedArrivalDate().isBefore(LocalDate.now())) {
            throw new BusinessException("预计到货日期不能早于今天");
        }
        if (itemMapper.selectCount(Wrappers.<PurchaseOrderItem>lambdaQuery()
                .eq(PurchaseOrderItem::getPurchaseOrderId, id)) == 0) {
            throw new BusinessException("采购单没有明细");
        }

        order.setStatus(BizConstant.CONFIRMED);
        order.setConfirmedBy(userId);
        order.setConfirmedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 整单入库（CONFIRMED → COMPLETED）
     */
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long id, Integer version, Long userId) {
        PurchaseOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("采购单不存在");
        }
        // 幂等：已完成直接返回原结果
        if (BizConstant.COMPLETED.equals(order.getStatus())) {
            return;
        }
        requireStatus(order, BizConstant.CONFIRMED, "只有已确认的采购单才能入库");
        checkVersion(order, version);

        // 锁仓库并检查盘点冻结
        Warehouse warehouse = warehouseMapper.selectForUpdate(order.getWarehouseId());
        if (warehouse.getActiveStocktakeId() != null) {
            throw new BusinessException("仓库正在盘点，暂不能入库");
        }

        List<PurchaseOrderItem> items = itemMapper.selectList(
                Wrappers.<PurchaseOrderItem>lambdaQuery()
                        .eq(PurchaseOrderItem::getPurchaseOrderId, id)
                        .orderByAsc(PurchaseOrderItem::getProductId));
        for (PurchaseOrderItem item : items) {
            inventoryService.stockIn(warehouse.getId(), item.getProductId(), item.getQuantity(),
                    BizConstant.PURCHASE_IN, order.getId(), order.getOrderNo(), item.getId(),
                    userId, "采购入库");
        }

        order.setStatus(BizConstant.COMPLETED);
        order.setCompletedBy(userId);
        order.setCompletedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 取消采购单（DRAFT/CONFIRMED → CANCELLED）
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason, Long userId) {
        PurchaseOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("采购单不存在");
        }
        if (BizConstant.CANCELLED.equals(order.getStatus())) {
            return;
        }
        if (!BizConstant.DRAFT.equals(order.getStatus()) && !BizConstant.CONFIRMED.equals(order.getStatus())) {
            throw new BusinessException("已完成的采购单不能取消");
        }
        checkVersion(order, version);

        order.setStatus(BizConstant.CANCELLED);
        order.setCancelledBy(userId);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelReason(reason);
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 采购单详情（含明细）
     */
    public PurchaseOrder detail(Long id) {
        PurchaseOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException("采购单不存在");
        }
        Supplier supplier = supplierMapper.selectById(order.getSupplierId());
        order.setSupplierName(supplier != null ? supplier.getSupplierName() : null);
        if (order.getCreatedBy() != null) {
            SysUser creator = userMapper.selectById(order.getCreatedBy());
            order.setCreatedByName(creator != null ? creator.getRealName() : null);
        }
        List<PurchaseOrderItem> items = itemMapper.selectList(
                Wrappers.<PurchaseOrderItem>lambdaQuery()
                        .eq(PurchaseOrderItem::getPurchaseOrderId, id)
                        .orderByAsc(PurchaseOrderItem::getId));
        fillItemNames(items);
        order.setItems(items);
        return order;
    }

    /**
     * 采购单分页列表
     */
    public PageResult<PurchaseOrder> page(long pageNum, long pageSize, String keyword, String status) {
        Page<PurchaseOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<PurchaseOrder>lambdaQuery()
                        .like(StringUtils.hasText(keyword), PurchaseOrder::getOrderNo, keyword)
                        .eq(StringUtils.hasText(status), PurchaseOrder::getStatus, status)
                        .orderByDesc(PurchaseOrder::getId));
        fillOrderNames(page.getRecords());
        return PageResult.of(page);
    }

    // ==================== 辅助方法 ====================

    private void insertItems(Long orderId, List<PurchaseSaveRequest.Item> items) {
        for (PurchaseSaveRequest.Item it : items) {
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setPurchaseOrderId(orderId);
            item.setProductId(it.getProductId());
            item.setQuantity(it.getQuantity());
            item.setUnitPrice(it.getUnitPrice());
            item.setLineAmount(it.getQuantity().multiply(it.getUnitPrice()).setScale(2, RoundingMode.HALF_UP));
            itemMapper.insert(item);
        }
    }

    private BigDecimal calcTotal(List<PurchaseSaveRequest.Item> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (PurchaseSaveRequest.Item it : items) {
            total = total.add(it.getQuantity().multiply(it.getUnitPrice()));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private void fillItemNames(List<PurchaseOrderItem> items) {
        if (items.isEmpty()) {
            return;
        }
        List<Long> ids = items.stream().map(PurchaseOrderItem::getProductId).distinct().toList();
        Map<Long, Product> productMap = productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        for (PurchaseOrderItem item : items) {
            Product p = productMap.get(item.getProductId());
            if (p != null) {
                item.setProductCode(p.getProductCode());
                item.setProductName(p.getProductName());
                item.setUnitName(p.getUnitName());
            }
        }
    }

    private void fillOrderNames(List<PurchaseOrder> orders) {
        if (orders.isEmpty()) {
            return;
        }
        List<Long> supplierIds = orders.stream().map(PurchaseOrder::getSupplierId).distinct().toList();
        Map<Long, String> supplierNames = supplierMapper.selectBatchIds(supplierIds).stream()
                .collect(Collectors.toMap(Supplier::getId, Supplier::getSupplierName, (a, b) -> a));
        for (PurchaseOrder order : orders) {
            order.setSupplierName(supplierNames.get(order.getSupplierId()));
        }
    }

    private Warehouse getDefaultWarehouse() {
        List<Warehouse> list = warehouseMapper.selectList(
                Wrappers.<Warehouse>lambdaQuery().eq(Warehouse::getStatus, 1).last("limit 1"));
        if (list.isEmpty()) {
            throw new BusinessException("未配置仓库，请先维护默认仓库");
        }
        return list.get(0);
    }

    private void requireStatus(PurchaseOrder order, String expected, String message) {
        if (!expected.equals(order.getStatus())) {
            throw new BusinessException(message);
        }
    }

    private void checkVersion(PurchaseOrder order, Integer version) {
        if (version == null || !Objects.equals(order.getVersion(), version)) {
            throw new BusinessException("单据已被他人修改，请刷新后重试");
        }
    }

    private String generateOrderNo() {
        return "PO" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
