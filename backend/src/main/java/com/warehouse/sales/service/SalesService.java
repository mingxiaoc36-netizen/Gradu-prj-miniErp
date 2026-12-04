package com.warehouse.sales.service;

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
import com.warehouse.masterdata.entity.Customer;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.Warehouse;
import com.warehouse.masterdata.mapper.CustomerMapper;
import com.warehouse.masterdata.mapper.ProductMapper;
import com.warehouse.masterdata.mapper.WarehouseMapper;
import com.warehouse.sales.dto.SalesSaveRequest;
import com.warehouse.sales.entity.SalesOrder;
import com.warehouse.sales.entity.SalesOrderItem;
import com.warehouse.sales.mapper.SalesOrderItemMapper;
import com.warehouse.sales.mapper.SalesOrderMapper;
import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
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
 * 销售单服务：草稿、确认、出库、取消
 *
 * <p>加锁顺序同采购：<b>仓库行 → 单据行 → 按 product_id 升序的库存行</b>（方案 §5.4）。</p>
 */
@Service
@RequiredArgsConstructor
public class SalesService {

    private final SalesOrderMapper orderMapper;
    private final SalesOrderItemMapper itemMapper;
    private final WarehouseMapper warehouseMapper;
    private final CustomerMapper customerMapper;
    private final ProductMapper productMapper;
    private final SysUserMapper userMapper;
    private final InventoryService inventoryService;

    /**
     * 已加锁的单据及其所属仓库，避免调用方重复查询仓库而使锁序变模糊。
     */
    private record LockedOrder(SalesOrder order, Warehouse warehouse) {
    }

    /**
     * 创建销售草稿。
     *
     * <p>幂等语义（方案 §5.2）：同一创建者同一 {@code clientRequestId} 重试返回原单及当前状态；
     * 其他创建者使用该标识时拒绝访问，不暴露原单内容。</p>
     */
    // 事务放 Service 层：单据头与明细需原子创建；rollbackFor 让受检异常也回滚，避免半截单据
    @Transactional(rollbackFor = Exception.class)
    public CreateOrderResult create(SalesSaveRequest request, Long userId) {
        // 幂等键优先：网络重试或重复点击时直接返回原单，防止重复建单
        if (StringUtils.hasText(request.getClientRequestId())) {
            SalesOrder exist = findByClientRequestId(request.getClientRequestId());
            if (exist != null) {
                return reuseExisting(exist, userId);
            }
        }
        Warehouse warehouse = getDefaultWarehouse();

        SalesOrder order = new SalesOrder();
        order.setOrderNo(generateOrderNo());
        order.setClientRequestId(StringUtils.hasText(request.getClientRequestId())
                ? request.getClientRequestId() : UUID.randomUUID().toString());
        order.setCustomerId(request.getCustomerId());
        order.setWarehouseId(warehouse.getId());
        order.setOrderDate(request.getOrderDate());
        order.setStatus(BizConstant.DRAFT);
        order.setVersion(0);
        order.setCreatedBy(userId);
        order.setRemark(request.getRemark());
        order.setTotalAmount(calcTotal(request.getItems()));
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException e) {
            // 并发同 key 时由唯一索引兜底，读取已落库的单返回，不把冲突暴露成 500
            SalesOrder exist = findByClientRequestId(request.getClientRequestId());
            if (exist == null) {
                throw e;
            }
            return reuseExisting(exist, userId);
        }

        insertItems(order.getId(), request.getItems());
        return CreateOrderResult.of(order.getId(), order.getOrderNo(), order.getStatus(), order.getVersion());
    }

    // 删旧明细再插新明细须原子完成，事务内执行避免其它请求读到半更新状态
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SalesSaveRequest request) {
        SalesOrder order = lockOrder(id).order();
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能编辑");
        // 乐观锁：携带的 version 须与库中一致，防止多人同时编辑时后提交覆盖先提交
        checkVersion(order, request.getVersion());

        order.setCustomerId(request.getCustomerId());
        order.setOrderDate(request.getOrderDate());
        order.setRemark(request.getRemark());
        order.setTotalAmount(calcTotal(request.getItems()));
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);

        itemMapper.delete(Wrappers.<SalesOrderItem>lambdaQuery()
                .eq(SalesOrderItem::getSalesOrderId, id));
        insertItems(id, request.getItems());
    }

    // 确认含状态校验与更新，事务内执行保证校验通过后状态原子落库
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id, Integer version, Long userId) {
        SalesOrder order = lockOrder(id).order();
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能确认");
        // 乐观锁校验，防止确认操作并发覆盖他人对单据的修改
        checkVersion(order, version);

        if (itemMapper.selectCount(Wrappers.<SalesOrderItem>lambdaQuery()
                .eq(SalesOrderItem::getSalesOrderId, id)) == 0) {
            throw new BusinessException("销售单没有明细");
        }

        order.setStatus(BizConstant.CONFIRMED);
        order.setConfirmedBy(userId);
        order.setConfirmedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 整单出库（CONFIRMED → COMPLETED），返回完成回执。
     * 重复完成时按单据字段与流水重建原回执，不重复扣减。
     */
    // 整单出库扣多商品库存并写流水，与单据状态同一事务；任一商品不足则整单回滚
    @Transactional(rollbackFor = Exception.class)
    public CompletionReceipt complete(Long id, Integer version, Long userId) {
        LockedOrder locked = lockOrder(id);
        SalesOrder order = locked.order();
        List<SalesOrderItem> items = listItems(id);

        // 幂等：已完成直接返回按流水重建的回执，防止重复出库导致库存与流水重复记账
        if (BizConstant.COMPLETED.equals(order.getStatus())) {
            return rebuildReceipt(order, items);
        }
        requireStatus(order, BizConstant.CONFIRMED, "只有已确认的销售单才能出库");
        // 乐观锁校验，避免并发出库时基于过期单据状态重复操作
        checkVersion(order, version);

        // 仓库行已锁定；盘点期间账面快照固定，若允许出库会使实盘与账面失去可比性
        if (locked.warehouse().getActiveStocktakeId() != null) {
            throw new BusinessException("仓库正在盘点，暂不能出库");
        }

        Map<Long, String> productNames = loadProductNames(items);
        List<CompletionReceipt.Item> receiptItems = new ArrayList<>();
        for (SalesOrderItem item : items) {
            InventoryRecord record;
            try {
                record = inventoryService.stockOut(locked.warehouse().getId(), item.getProductId(),
                        item.getQuantity(), BizConstant.SALES_OUT, order.getId(), order.getOrderNo(),
                        item.getId(), userId, "销售出库");
            } catch (BusinessException e) {
                // 只把"库存不足"换成带商品名的友好提示，其它业务异常原样抛出，
                // 避免用统一文案覆盖掉真实原因（如库存行异常、约束冲突）
                if (BizConstant.MSG_INSUFFICIENT_STOCK.equals(e.getMessage())) {
                    throw new BusinessException("商品「" + productNames.get(item.getProductId())
                            + "」库存不足，整单无法出库");
                }
                throw e;
            }
            receiptItems.add(CompletionReceipt.Item.of(item.getProductId(),
                    record.getChangeQuantity(), record.getAfterQuantity(), record.getId()));
        }

        order.setStatus(BizConstant.COMPLETED);
        order.setCompletedBy(userId);
        order.setCompletedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);

        // 回执基于持久化后的单据行，保证首次完成与重复完成的 completedAt 完全一致
        SalesOrder persisted = orderMapper.selectById(id);
        return buildReceipt(persisted, items, receiptItems);
    }

    // 取消需原子更新单据状态与审计字段；rollbackFor 保证受检异常同样回滚
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason, Long userId) {
        SalesOrder order = lockOrder(id).order();
        // 幂等：已取消直接返回，避免重复取消覆盖原有的取消原因与时间
        if (BizConstant.CANCELLED.equals(order.getStatus())) {
            return;
        }
        if (!BizConstant.DRAFT.equals(order.getStatus()) && !BizConstant.CONFIRMED.equals(order.getStatus())) {
            throw new BusinessException("已完成的销售单不能取消");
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

    public SalesOrder detail(Long id) {
        SalesOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException("销售单不存在");
        }
        Customer customer = customerMapper.selectById(order.getCustomerId());
        order.setCustomerName(customer != null ? customer.getCustomerName() : null);
        if (order.getCreatedBy() != null) {
            SysUser creator = userMapper.selectById(order.getCreatedBy());
            order.setCreatedByName(creator != null ? creator.getRealName() : null);
        }
        List<SalesOrderItem> items = listItems(id);
        fillItemNames(items);
        order.setItems(items);
        return order;
    }

    public PageResult<SalesOrder> page(long pageNum, long pageSize, String keyword, String status) {
        Page<SalesOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<SalesOrder>lambdaQuery()
                        .like(StringUtils.hasText(keyword), SalesOrder::getOrderNo, keyword)
                        .eq(StringUtils.hasText(status), SalesOrder::getStatus, status)
                        .orderByDesc(SalesOrder::getId));
        fillOrderNames(page.getRecords());
        return PageResult.of(page);
    }

    // ==================== 加锁与幂等 ====================

    /**
     * 按方案 §5.4 的统一锁序加锁：先锁仓库行，再锁单据行，并校验两者仍然一致。
     * 首版单仓库且建单后不允许换仓（方案 §5.1），因此"先无锁读、再锁、再校验"是安全的。
     */
    private LockedOrder lockOrder(Long id) {
        SalesOrder probe = orderMapper.selectById(id);
        if (probe == null) {
            throw new BusinessException("销售单不存在");
        }
        Warehouse warehouse = warehouseMapper.selectForUpdate(probe.getWarehouseId());
        if (warehouse == null) {
            throw new BusinessException("销售单所属仓库不存在");
        }
        SalesOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("销售单不存在");
        }
        if (!Objects.equals(order.getWarehouseId(), warehouse.getId())) {
            throw new BusinessException(BizConstant.CODE_VERSION_CONFLICT, "单据所属仓库已变更，请刷新后重试");
        }
        return new LockedOrder(order, warehouse);
    }

    private SalesOrder findByClientRequestId(String clientRequestId) {
        return orderMapper.selectOne(Wrappers.<SalesOrder>lambdaQuery()
                .eq(SalesOrder::getClientRequestId, clientRequestId));
    }

    /**
     * 命中幂等键时复用原单：仅创建者本人可复用，其他人一律拒绝且不透露原单内容。
     */
    private CreateOrderResult reuseExisting(SalesOrder exist, Long userId) {
        if (!Objects.equals(exist.getCreatedBy(), userId)) {
            throw new BusinessException(403, "该请求标识已被其他用户占用，请重新提交");
        }
        return CreateOrderResult.of(exist.getId(), exist.getOrderNo(), exist.getStatus(), exist.getVersion());
    }

    // ==================== 回执组装 ====================

    private CompletionReceipt rebuildReceipt(SalesOrder order, List<SalesOrderItem> items) {
        Map<Long, InventoryRecord> recordMap = inventoryService
                .findRecords(BizConstant.SALES_OUT, items.stream().map(SalesOrderItem::getId).toList())
                .stream().collect(Collectors.toMap(InventoryRecord::getBizItemId, Function.identity()));
        List<CompletionReceipt.Item> receiptItems = new ArrayList<>();
        for (SalesOrderItem item : items) {
            InventoryRecord record = recordMap.get(item.getId());
            Long recordId = record != null ? record.getId() : null;
            BigDecimal change = record != null ? record.getChangeQuantity() : null;
            BigDecimal after = record != null ? record.getAfterQuantity() : null;
            receiptItems.add(CompletionReceipt.Item.of(item.getProductId(), change, after, recordId));
        }
        return buildReceipt(order, items, receiptItems);
    }

    private CompletionReceipt buildReceipt(SalesOrder order, List<SalesOrderItem> items,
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

    private List<SalesOrderItem> listItems(Long orderId) {
        // 按商品升序处理明细，与库存行加锁顺序一致，避免交叉等待
        return itemMapper.selectList(Wrappers.<SalesOrderItem>lambdaQuery()
                .eq(SalesOrderItem::getSalesOrderId, orderId)
                .orderByAsc(SalesOrderItem::getProductId));
    }

    private void insertItems(Long orderId, List<SalesSaveRequest.Item> items) {
        for (SalesSaveRequest.Item it : items) {
            SalesOrderItem item = new SalesOrderItem();
            item.setSalesOrderId(orderId);
            item.setProductId(it.getProductId());
            item.setQuantity(it.getQuantity());
            item.setUnitPrice(it.getUnitPrice());
            // 与总额同源：都走 MoneyUtils.line，保证 SUM(line_amount) == total_amount
            item.setLineAmount(MoneyUtils.line(it.getQuantity(), it.getUnitPrice()));
            itemMapper.insert(item);
        }
    }

    private BigDecimal calcTotal(List<SalesSaveRequest.Item> items) {
        List<BigDecimal> lines = new ArrayList<>();
        for (SalesSaveRequest.Item it : items) {
            lines.add(MoneyUtils.line(it.getQuantity(), it.getUnitPrice()));
        }
        return MoneyUtils.sum(lines);
    }

    private Map<Long, String> loadProductNames(List<SalesOrderItem> items) {
        if (items.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = items.stream().map(SalesOrderItem::getProductId).distinct().toList();
        // 按商品去重后一次性取回，避免出库循环中反复查库
        return productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId,
                        p -> p.getProductName() != null ? p.getProductName() : String.valueOf(p.getId())));
    }

    private Map<Long, Product> loadProducts(List<SalesOrderItem> items) {
        if (items.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = items.stream().map(SalesOrderItem::getProductId).distinct().toList();
        // 批量查商品后在内存建 id 索引，避免逐条明细查库造成 N+1 查询
        return productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }

    private void fillItemNames(List<SalesOrderItem> items) {
        Map<Long, Product> productMap = loadProducts(items);
        for (SalesOrderItem item : items) {
            Product p = productMap.get(item.getProductId());
            if (p != null) {
                item.setProductCode(p.getProductCode());
                item.setProductName(p.getProductName());
                item.setUnitName(p.getUnitName());
            }
        }
    }

    private void fillOrderNames(List<SalesOrder> orders) {
        if (orders.isEmpty()) {
            return;
        }
        List<Long> customerIds = orders.stream().map(SalesOrder::getCustomerId).distinct().toList();
        // 先批量取回全部客户再建 Map，避免分页记录逐条查库（N+1 查询）
        Map<Long, String> customerNames = customerMapper.selectBatchIds(customerIds).stream()
                .collect(Collectors.toMap(Customer::getId, Customer::getCustomerName, (a, b) -> a));
        for (SalesOrder order : orders) {
            order.setCustomerName(customerNames.get(order.getCustomerId()));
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

    private void requireStatus(SalesOrder order, String expected, String message) {
        if (!expected.equals(order.getStatus())) {
            throw new BusinessException(message);
        }
    }

    private void checkVersion(SalesOrder order, Integer version) {
        if (version == null || !Objects.equals(order.getVersion(), version)) {
            throw new BusinessException(BizConstant.CODE_VERSION_CONFLICT, "单据已被他人修改，请刷新后重试");
        }
    }

    private String generateOrderNo() {
        // 销售单号：SO 前缀 + 毫秒时间戳 + 3 位随机数，兼顾可读与唯一
        return "SO" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
