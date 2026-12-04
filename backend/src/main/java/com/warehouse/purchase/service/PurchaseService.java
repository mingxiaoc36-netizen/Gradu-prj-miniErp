package com.warehouse.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.common.CompletionReceipt;
import com.warehouse.common.CreateOrderResult;
import com.warehouse.common.MoneyUtils;
import com.warehouse.common.PageResult;
import com.warehouse.inventory.entity.InventoryRecord;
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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 采购单服务：草稿、确认、入库、取消
 *
 * <p>事务内的加锁顺序严格遵守方案 §5.4：<b>仓库行 → 单据行 → 按 product_id 升序的库存行</b>。
 * 统一顺序是本模块所有写操作的硬约定：一旦出现"先锁单据再锁仓库"的路径，
 * 与盘点流程就会形成 ABBA 死锁。</p>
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
     * 已加锁的单据及其所属仓库：把"先仓库后单据"的加锁结果一并带出，
     * 避免调用方再查一次仓库（重复查询虽在同一把锁内，但会让锁序变模糊）。
     */
    private record LockedOrder(PurchaseOrder order, Warehouse warehouse) {
    }

    /**
     * 创建采购草稿。
     *
     * <p>幂等语义（方案 §5.2）：同一创建者用同一 {@code clientRequestId} 重试时返回原单据及当前状态；
     * 其他创建者使用该标识时直接拒绝，不暴露原单内容。</p>
     */
    // 事务放在 Service 层：单据头与明细须同事务提交；rollbackFor 让受检异常也回滚，避免半截单据
    @Transactional(rollbackFor = Exception.class)
    public CreateOrderResult create(PurchaseSaveRequest request, Long userId) {
        // 幂等键优先：网络重试或重复点击时直接返回原单据，不再新建
        if (StringUtils.hasText(request.getClientRequestId())) {
            PurchaseOrder exist = findByClientRequestId(request.getClientRequestId());
            if (exist != null) {
                return reuseExisting(exist, userId);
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
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException e) {
            // 两个并发请求带着同一 clientRequestId 同时通过上面的判空时，由唯一索引兜底：
            // 捕获后读取已落库的那张单返回，而不是把冲突暴露成 500。
            PurchaseOrder exist = findByClientRequestId(request.getClientRequestId());
            if (exist == null) {
                throw e;
            }
            return reuseExisting(exist, userId);
        }

        insertItems(order.getId(), request.getItems());
        return CreateOrderResult.of(order.getId(), order.getOrderNo(), order.getStatus(), order.getVersion());
    }

    /**
     * 编辑采购草稿（仅 DRAFT 状态）
     */
    // 删旧明细再插新明细须原子完成，事务内执行避免其它请求读到半更新状态
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, PurchaseSaveRequest request) {
        PurchaseOrder order = lockOrder(id).order();
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能编辑");
        // 乐观锁：携带的 version 须与库中一致，防止多人同时编辑时后提交覆盖先提交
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
    // 确认含多项校验与状态更新，事务内执行保证校验通过后状态原子落库
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, Integer version, Long userId) {
        PurchaseOrder order = lockOrder(id).order();
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能确认");
        // 乐观锁校验，防止确认操作并发覆盖他人对单据的修改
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
     * 整单入库（CONFIRMED → COMPLETED），返回完成回执。
     *
     * <p>重复完成属于例外（方案 §5.2）：再次校验权限后，若单据已完成，
     * 直接按单据字段与流水重建原回执，不重扣库存，也不用当前库存重新拼接。</p>
     */
    // 整单入库写多行库存与流水，与单据状态同一事务；任一商品失败则整单回滚
    @Transactional(rollbackFor = Exception.class)
    public CompletionReceipt complete(Long id, Integer version, Long userId) {
        LockedOrder locked = lockOrder(id);
        PurchaseOrder order = locked.order();
        List<PurchaseOrderItem> items = listItems(id);

        // 幂等：已完成直接返回按流水重建的回执
        // 防止重复入库导致库存与流水重复记账（biz_type + biz_item_id 唯一约束兜底）
        if (BizConstant.COMPLETED.equals(order.getStatus())) {
            return rebuildReceipt(order, items);
        }
        requireStatus(order, BizConstant.CONFIRMED, "只有已确认的采购单才能入库");
        // 乐观锁校验，避免并发入库时基于过期单据状态重复操作
        checkVersion(order, version);

        // 仓库行已在本事务的 lockOrder 中锁定，此处读到的是稳定值
        // 盘点期间账面快照固定，若允许入库会使实盘与账面失去可比性
        if (locked.warehouse().getActiveStocktakeId() != null) {
            throw new BusinessException("仓库正在盘点，暂不能入库");
        }

        List<CompletionReceipt.Item> receiptItems = new ArrayList<>();
        for (PurchaseOrderItem item : items) {
            InventoryRecord record = inventoryService.stockIn(locked.warehouse().getId(), item.getProductId(),
                    item.getQuantity(), BizConstant.PURCHASE_IN, order.getId(), order.getOrderNo(),
                    item.getId(), userId, "采购入库");
            receiptItems.add(CompletionReceipt.Item.of(item.getProductId(),
                    record.getChangeQuantity(), record.getAfterQuantity(), record.getId()));
        }

        order.setStatus(BizConstant.COMPLETED);
        order.setCompletedBy(userId);
        order.setCompletedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);

        // 回执必须基于"持久保存"的单据字段（方案 §5.2）：
        // 内存中的时间带纳秒、数据库只存到秒/微秒，若直接拿内存对象拼装，
        // 首次完成与重复完成返回的 completedAt 会不一致"同一份回执"。此处回读一次单据行。
        PurchaseOrder persisted = orderMapper.selectById(id);
        return buildReceipt(persisted, items, receiptItems);
    }

    /**
     * 取消采购单（DRAFT/CONFIRMED → CANCELLED）
     */
    // 取消需原子更新单据状态与审计字段；rollbackFor 保证受检异常同样回滚
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason, Long userId) {
        PurchaseOrder order = lockOrder(id).order();
        // 幂等：已取消直接返回，避免重复取消覆盖原有的取消原因与时间
        if (BizConstant.CANCELLED.equals(order.getStatus())) {
            return;
        }
        if (!BizConstant.DRAFT.equals(order.getStatus()) && !BizConstant.CONFIRMED.equals(order.getStatus())) {
            throw new BusinessException("已完成的采购单不能取消");
        }
        // 乐观锁校验，防止并发取消/编辑导致状态相互覆盖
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
        List<PurchaseOrderItem> items = listItems(id);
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

    // ==================== 加锁与幂等 ====================

    /**
     * 按方案 §5.4 的统一锁序加锁：先锁仓库行，再锁单据行，并校验两者仍然一致。
     *
     * <p>为什么要先无锁读一次单据：锁仓库需要 warehouseId，而 warehouseId 记在单据上，
     * 这构成了"鸡生蛋"问题。首版单仓库且建单后不允许换仓（方案 §5.1），
     * 因此先读后锁是安全的；但锁后必须重新校验 warehouseId 未变，这一步不能省。</p>
     */
    private LockedOrder lockOrder(Long id) {
        PurchaseOrder probe = orderMapper.selectById(id);
        if (probe == null) {
            throw new BusinessException("采购单不存在");
        }
        Warehouse warehouse = warehouseMapper.selectForUpdate(probe.getWarehouseId());
        if (warehouse == null) {
            throw new BusinessException("采购单所属仓库不存在");
        }
        PurchaseOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("采购单不存在");
        }
        if (!Objects.equals(order.getWarehouseId(), warehouse.getId())) {
            throw new BusinessException(BizConstant.CODE_VERSION_CONFLICT, "单据所属仓库已变更，请刷新后重试");
        }
        return new LockedOrder(order, warehouse);
    }

    private PurchaseOrder findByClientRequestId(String clientRequestId) {
        return orderMapper.selectOne(Wrappers.<PurchaseOrder>lambdaQuery()
                .eq(PurchaseOrder::getClientRequestId, clientRequestId));
    }

    /**
     * 命中幂等键时复用原单：仅创建者本人可复用，其他人一律拒绝且不透露原单内容。
     */
    private CreateOrderResult reuseExisting(PurchaseOrder exist, Long userId) {
        if (!Objects.equals(exist.getCreatedBy(), userId)) {
            throw new BusinessException(403, "该请求标识已被其他用户占用，请重新提交");
        }
        return CreateOrderResult.of(exist.getId(), exist.getOrderNo(), exist.getStatus(), exist.getVersion());
    }

    // ==================== 回执组装 ====================

    private CompletionReceipt rebuildReceipt(PurchaseOrder order, List<PurchaseOrderItem> items) {
        Map<Long, InventoryRecord> recordMap = inventoryService
                .findRecords(BizConstant.PURCHASE_IN, items.stream().map(PurchaseOrderItem::getId).toList())
                .stream().collect(Collectors.toMap(InventoryRecord::getBizItemId, Function.identity()));
        List<CompletionReceipt.Item> receiptItems = new ArrayList<>();
        for (PurchaseOrderItem item : items) {
            InventoryRecord record = recordMap.get(item.getId());
            Long recordId = record != null ? record.getId() : null;
            BigDecimal change = record != null ? record.getChangeQuantity() : null;
            BigDecimal after = record != null ? record.getAfterQuantity() : null;
            receiptItems.add(CompletionReceipt.Item.of(item.getProductId(), change, after, recordId));
        }
        return buildReceipt(order, items, receiptItems);
    }

    private CompletionReceipt buildReceipt(PurchaseOrder order, List<PurchaseOrderItem> items,
                                           List<CompletionReceipt.Item> receiptItems) {
        Map<Long, Product> productMap = loadProducts(items);
        for (CompletionReceipt.Item receiptItem : receiptItems) {
            Product product = productMap.get(receiptItem.getProductId());
            if (product != null) {
                receiptItem.setProductCode(product.getProductCode());
                receiptItem.setProductName(product.getProductName());
            }
        }
        CompletionReceipt receipt = new CompletionReceipt();
        receipt.setOrderId(order.getId());
        receipt.setOrderNo(order.getOrderNo());
        receipt.setStatus(order.getStatus());
        receipt.setOperatorId(order.getCompletedBy());
        receipt.setCompletedAt(order.getCompletedAt());
        if (order.getCompletedBy() != null) {
            SysUser operator = userMapper.selectById(order.getCompletedBy());
            receipt.setOperatorName(operator != null ? operator.getRealName() : null);
        }
        receipt.setItems(receiptItems);
        return receipt;
    }

    // ==================== 辅助方法 ====================

    private List<PurchaseOrderItem> listItems(Long orderId) {
        // 按商品升序处理明细，与加锁顺序（product_id 升序的库存行）保持一致，避免交叉等待
        return itemMapper.selectList(Wrappers.<PurchaseOrderItem>lambdaQuery()
                .eq(PurchaseOrderItem::getPurchaseOrderId, orderId)
                .orderByAsc(PurchaseOrderItem::getProductId));
    }

    private void insertItems(Long orderId, List<PurchaseSaveRequest.Item> items) {
        for (PurchaseSaveRequest.Item it : items) {
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setPurchaseOrderId(orderId);
            item.setProductId(it.getProductId());
            item.setQuantity(it.getQuantity());
            item.setUnitPrice(it.getUnitPrice());
            // 与总额同源：都走 MoneyUtils.line，保证 SUM(line_amount) == total_amount
            item.setLineAmount(MoneyUtils.line(it.getQuantity(), it.getUnitPrice()));
            itemMapper.insert(item);
        }
    }

    private BigDecimal calcTotal(List<PurchaseSaveRequest.Item> items) {
        List<BigDecimal> lines = new ArrayList<>();
        for (PurchaseSaveRequest.Item it : items) {
            lines.add(MoneyUtils.line(it.getQuantity(), it.getUnitPrice()));
        }
        return MoneyUtils.sum(lines);
    }

    private Map<Long, Product> loadProducts(List<PurchaseOrderItem> items) {
        if (items.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = items.stream().map(PurchaseOrderItem::getProductId).distinct().toList();
        // 批量查商品后在内存建 id 索引，避免逐条明细查库造成 N+1 查询
        return productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }

    private void fillItemNames(List<PurchaseOrderItem> items) {
        Map<Long, Product> productMap = loadProducts(items);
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
        // 先批量取回全部供应商再建 Map，避免分页记录逐条查库（N+1 查询）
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
            // 409 与普通参数错误区分开：前端据此提示"请刷新后重试"，自动化测试也可据此断言
            throw new BusinessException(BizConstant.CODE_VERSION_CONFLICT, "单据已被他人修改，请刷新后重试");
        }
    }

    private String generateOrderNo() {
        // 采购单号：PO 前缀 + 毫秒时间戳 + 3 位随机数，兼顾可读与唯一
        return "PO" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
