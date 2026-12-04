package com.warehouse.stocktake.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.common.CompletionReceipt;
import com.warehouse.common.CreateOrderResult;
import com.warehouse.common.PageResult;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.entity.InventoryRecord;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.inventory.service.InventoryService;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.Warehouse;
import com.warehouse.masterdata.mapper.ProductMapper;
import com.warehouse.masterdata.mapper.WarehouseMapper;
import com.warehouse.stocktake.dto.StocktakeInputRequest;
import com.warehouse.stocktake.entity.StocktakeOrder;
import com.warehouse.stocktake.entity.StocktakeOrderItem;
import com.warehouse.stocktake.mapper.StocktakeOrderItemMapper;
import com.warehouse.stocktake.mapper.StocktakeOrderMapper;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 盘点服务：整仓冻结、账面快照、实盘录入、差异过账与解冻
 *
 * <p>加锁顺序同样遵守方案 §5.4（仓库行 → 单据行 → 库存行）；
 * 盘点完成还必须校验冻结标记仍属于本单，避免误过账。方案 §5.3 要求
 * "先锁仓库行，要求没有活动盘点；再锁定草稿盘点单并检查版本"，本类的 {@link #lockOrder} 正对应这一顺序。</p>
 */
@Service
@RequiredArgsConstructor
public class StocktakeService {

    private final StocktakeOrderMapper orderMapper;
    private final StocktakeOrderItemMapper itemMapper;
    private final WarehouseMapper warehouseMapper;
    private final ProductMapper productMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryService inventoryService;
    private final SysUserMapper userMapper;

    /**
     * 已加锁的盘点单及其所属仓库。
     */
    private record LockedOrder(StocktakeOrder order, Warehouse warehouse) {
    }

    /**
     * 创建盘点草稿。
     *
     * <p>幂等语义（方案 §5.2）：同一创建者同一 {@code clientRequestId} 重试返回原单及当前状态；
     * 其他创建者使用该标识时拒绝访问，不暴露原单内容。</p>
     */
    // 事务放 Service 层：草稿落库为原子操作；rollbackFor 让受检异常也回滚
    @Transactional(rollbackFor = Exception.class)
    public CreateOrderResult create(String remark, String clientRequestId, Long userId) {
        // 幂等键优先：网络重试或重复点击时直接返回原单，防止重复建单
        if (StringUtils.hasText(clientRequestId)) {
            StocktakeOrder exist = findByClientRequestId(clientRequestId);
            if (exist != null) {
                return reuseExisting(exist, userId);
            }
        }
        Warehouse warehouse = getDefaultWarehouse();

        StocktakeOrder order = new StocktakeOrder();
        order.setStocktakeNo(generateNo());
        order.setClientRequestId(StringUtils.hasText(clientRequestId)
                ? clientRequestId : UUID.randomUUID().toString());
        order.setWarehouseId(warehouse.getId());
        order.setStocktakeDate(LocalDate.now());
        order.setStatus(BizConstant.DRAFT);
        order.setVersion(0);
        order.setCreatedBy(userId);
        order.setRemark(remark);
        try {
            orderMapper.insert(order);
        } catch (DuplicateKeyException e) {
            // 并发同 key 时由唯一索引兜底，读取已落库的单返回，不把冲突暴露成 500
            StocktakeOrder exist = findByClientRequestId(clientRequestId);
            if (exist == null) {
                throw e;
            }
            return reuseExisting(exist, userId);
        }
        return CreateOrderResult.of(order.getId(), order.getStocktakeNo(), order.getStatus(), order.getVersion());
    }

    /**
     * 开始盘点：冻结仓库并生成账面快照（DRAFT → COUNTING）
     */
    // 冻结仓库、生成快照与状态变更须同一事务，避免只冻结未生成快照
    @Transactional(rollbackFor = Exception.class)
    public void start(Long id, Integer version, Long userId) {
        LockedOrder locked = lockOrder(id);
        StocktakeOrder order = locked.order();
        // 同一仓库同时只允许一个进行中的盘点，否则快照口径互相干扰
        if (locked.warehouse().getActiveStocktakeId() != null) {
            throw new BusinessException("仓库已有进行中的盘点单，请先完成或取消");
        }
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能开始盘点");
        // 乐观锁校验，防止并发开始/编辑盘点时相互覆盖
        checkVersion(order, version);

        // 生成账面快照：当前启用商品 ∪ 已有库存商品（含已停用但有库存的）
        // 方案 §5.3 的并集口径：停用且无库存的商品不应进入本次盘点范围
        Map<Long, BigDecimal> stockMap = inventoryMapper.selectList(
                        Wrappers.<Inventory>lambdaQuery().eq(Inventory::getWarehouseId, locked.warehouse().getId()))
                .stream().collect(Collectors.toMap(Inventory::getProductId, Inventory::getQuantity));
        List<Product> activeProducts = productMapper.selectList(
                Wrappers.<Product>lambdaQuery().eq(Product::getStatus, 1));
        Set<Long> productIds = new HashSet<>(stockMap.keySet());
        productIds.addAll(activeProducts.stream().map(Product::getId).toList());

        for (Long productId : productIds) {
            StocktakeOrderItem item = new StocktakeOrderItem();
            item.setStocktakeOrderId(id);
            item.setProductId(productId);
            item.setBookQuantity(stockMap.getOrDefault(productId, BigDecimal.ZERO));
            item.setActualQuantity(null);
            item.setDifferenceQuantity(null);
            itemMapper.insert(item);
        }

        // 写冻结标记：持久化到仓库表，采购入库/销售出库/盘点完成均检查此标记，期间禁止库存变更
        // 用显式 UPDATE 而不是 updateById：后者会跳过 null 字段，解冻时 setActiveStocktakeId(null) 会写不进去
        warehouseMapper.updateActiveStocktake(locked.warehouse().getId(), id);

        order.setStatus(BizConstant.COUNTING);
        order.setStartedBy(userId);
        order.setStartedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 录入实盘数量（COUNTING 期间）。
     *
     * <p>保存实盘同样提交 expectedVersion 并在成功后自增（方案 §5.2）：
     * 两人基于同一版本分别录入时，后提交者会收到冲突，而不是把先提交者的结果静默覆盖。</p>
     */
    // 多条明细实盘数须一次性原子写入，避免只录入了一部分
    @Transactional(rollbackFor = Exception.class)
    public void input(Long id, StocktakeInputRequest request) {
        StocktakeOrder order = lockOrder(id).order();
        requireStatus(order, BizConstant.COUNTING, "盘点未开始，无法录入实盘数");
        checkVersion(order, request.getVersion());

        for (StocktakeInputRequest.Item input : request.getItems()) {
            StocktakeOrderItem item = itemMapper.selectById(input.getItemId());
            if (item == null || !Objects.equals(item.getStocktakeOrderId(), id)) {
                throw new BusinessException("盘点明细不存在");
            }
            item.setActualQuantity(input.getActualQuantity());
            itemMapper.updateById(item);
        }

        // 版本自增：一次保存实盘就是一次对单据的写入，版本号必须随之推进
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 完成盘点：差异过账并解冻（COUNTING → COMPLETED），返回完成回执。
     * 重复完成时按单据与流水重建原回执，不重复过账。
     */
    // 差异过账、状态完成与解冻须同一事务，任一项失败则整体回滚
    @Transactional(rollbackFor = Exception.class)
    public CompletionReceipt complete(Long id, Integer version, Long userId) {
        LockedOrder locked = lockOrder(id);
        StocktakeOrder order = locked.order();
        List<StocktakeOrderItem> items = listItems(id);

        // 幂等：已完成直接返回按流水重建的回执，防止重复完成导致差异被重复过账
        if (BizConstant.COMPLETED.equals(order.getStatus())) {
            return rebuildReceipt(order, items);
        }
        requireStatus(order, BizConstant.COUNTING, "盘点未开始或已取消，无法完成");
        // 乐观锁校验，防止并发出库/编辑基于过期单据状态完成盘点
        checkVersion(order, version);

        // 确认冻结标记仍属于本单，防止被其它流程解冻后误过账
        if (!Objects.equals(locked.warehouse().getActiveStocktakeId(), id)) {
            throw new BusinessException("盘点冻结标记异常，无法完成");
        }

        List<CompletionReceipt.Item> receiptItems = new ArrayList<>();
        boolean hasDifference = false;
        // 校验实盘数已全部填写，并逐项校验库存基准，计算差异过账
        for (StocktakeOrderItem item : items) {
            if (item.getActualQuantity() == null) {
                throw new BusinessException("存在未录入实盘数量的商品，请先完成录入");
            }
            // 锁库存行并校验当前库存仍等于账面快照，防止冻结期间被改动导致差异错账
            Inventory inv = inventoryMapper.selectForUpdate(locked.warehouse().getId(), item.getProductId());
            BigDecimal current = inv != null ? inv.getQuantity() : BigDecimal.ZERO;
            if (current.compareTo(item.getBookQuantity()) != 0) {
                throw new BusinessException("库存基准已发生变化，请取消盘点后重新开始");
            }
            // 差异 = 实盘 - 账面，正数调增、负数调减
            BigDecimal diff = item.getActualQuantity().subtract(item.getBookQuantity());
            item.setDifferenceQuantity(diff);
            itemMapper.updateById(item);

            Long recordId = null;
            if (diff.compareTo(BigDecimal.ZERO) != 0) {
                // 有差异才过账并生成流水；差异为 0 的明细保留但不产生零流水（方案 §5.3）
                InventoryRecord record = inventoryService.adjust(locked.warehouse().getId(), item.getProductId(),
                        diff, BizConstant.STOCKTAKE_ADJUST, order.getId(), order.getStocktakeNo(),
                        item.getId(), userId, "盘点差异调整");
                recordId = record.getId();
                hasDifference = true;
            }
            receiptItems.add(CompletionReceipt.Item.of(item.getProductId(), diff,
                    item.getActualQuantity(), recordId));
        }

        // 完成并解冻（同一事务提交）
        order.setStatus(BizConstant.COMPLETED);
        order.setCompletedBy(userId);
        order.setCompletedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);

        // 解除冻结：必须真正把 active_stocktake_id 写回 NULL，否则仓库会永久冻结
        warehouseMapper.updateActiveStocktake(locked.warehouse().getId(), null);

        // 回执基于持久化后的单据行，保证首次完成与重复完成的 completedAt 完全一致
        StocktakeOrder persisted = orderMapper.selectById(id);
        CompletionReceipt receipt = buildReceipt(persisted, items, receiptItems);
        receipt.setHasDifference(hasDifference);
        return receipt;
    }

    /**
     * 取消盘点（DRAFT/COUNTING → CANCELLED），解冻但不修改库存
     */
    // 解冻与状态变更同一事务；rollbackFor 保证受检异常同样回滚
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason, Long userId) {
        LockedOrder locked = lockOrder(id);
        StocktakeOrder order = locked.order();
        // 幂等：已取消直接返回，避免重复解冻或覆盖原有取消原因
        if (BizConstant.CANCELLED.equals(order.getStatus())) {
            return;
        }
        if (!BizConstant.DRAFT.equals(order.getStatus()) && !BizConstant.COUNTING.equals(order.getStatus())) {
            throw new BusinessException("已完成的盘点单不能取消");
        }
        // 乐观锁校验，防止并发取消/录入导致状态相互覆盖
        checkVersion(order, version);

        // 确认冻结标记属于本单才解冻，避免误清掉其它盘点的冻结标记
        if (Objects.equals(locked.warehouse().getActiveStocktakeId(), id)) {
            warehouseMapper.updateActiveStocktake(locked.warehouse().getId(), null);
        }

        order.setStatus(BizConstant.CANCELLED);
        order.setCancelledBy(userId);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancelReason(reason);
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    public StocktakeOrder detail(Long id) {
        StocktakeOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException("盘点单不存在");
        }
        if (order.getCreatedBy() != null) {
            SysUser creator = userMapper.selectById(order.getCreatedBy());
            order.setCreatedByName(creator != null ? creator.getRealName() : null);
        }
        List<StocktakeOrderItem> items = listItems(id);
        fillItemNames(items);
        order.setItems(items);
        return order;
    }

    public PageResult<StocktakeOrder> page(long pageNum, long pageSize, String status) {
        Page<StocktakeOrder> page = orderMapper.selectPage(new Page<>(pageNum, pageSize),
                Wrappers.<StocktakeOrder>lambdaQuery()
                        .eq(StringUtils.hasText(status), StocktakeOrder::getStatus, status)
                        .orderByDesc(StocktakeOrder::getId));
        return PageResult.of(page);
    }

    // ==================== 加锁与幂等 ====================

    /**
     * 按方案 §5.4 的统一锁序加锁：先锁仓库行，再锁单据行，并校验两者仍然一致。
     */
    private LockedOrder lockOrder(Long id) {
        StocktakeOrder probe = orderMapper.selectById(id);
        if (probe == null) {
            throw new BusinessException("盘点单不存在");
        }
        Warehouse warehouse = warehouseMapper.selectForUpdate(probe.getWarehouseId());
        if (warehouse == null) {
            throw new BusinessException("盘点单所属仓库不存在");
        }
        StocktakeOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("盘点单不存在");
        }
        if (!Objects.equals(order.getWarehouseId(), warehouse.getId())) {
            throw new BusinessException(BizConstant.CODE_VERSION_CONFLICT, "单据所属仓库已变更，请刷新后重试");
        }
        return new LockedOrder(order, warehouse);
    }

    private StocktakeOrder findByClientRequestId(String clientRequestId) {
        return orderMapper.selectOne(Wrappers.<StocktakeOrder>lambdaQuery()
                .eq(StocktakeOrder::getClientRequestId, clientRequestId));
    }

    /**
     * 命中幂等键时复用原单：仅创建者本人可复用，其他人一律拒绝且不透露原单内容。
     */
    private CreateOrderResult reuseExisting(StocktakeOrder exist, Long userId) {
        if (!Objects.equals(exist.getCreatedBy(), userId)) {
            throw new BusinessException(403, "该请求标识已被其他用户占用，请重新提交");
        }
        return CreateOrderResult.of(exist.getId(), exist.getStocktakeNo(), exist.getStatus(), exist.getVersion());
    }

    // ==================== 回执组装 ====================

    private CompletionReceipt rebuildReceipt(StocktakeOrder order, List<StocktakeOrderItem> items) {
        Map<Long, InventoryRecord> recordMap = inventoryService
                .findRecords(BizConstant.STOCKTAKE_ADJUST, items.stream().map(StocktakeOrderItem::getId).toList())
                .stream().collect(Collectors.toMap(InventoryRecord::getBizItemId, Function.identity()));
        List<CompletionReceipt.Item> receiptItems = new ArrayList<>();
        boolean hasDifference = false;
        for (StocktakeOrderItem item : items) {
            InventoryRecord record = recordMap.get(item.getId());
            // 无差异明细本来就没有流水，差异与实盘取单据明细上已持久化的值
            BigDecimal diff = record != null ? record.getChangeQuantity() : item.getDifferenceQuantity();
            BigDecimal after = record != null ? record.getAfterQuantity() : item.getActualQuantity();
            Long recordId = record != null ? record.getId() : null;
            if (diff != null && diff.compareTo(BigDecimal.ZERO) != 0) {
                hasDifference = true;
            }
            receiptItems.add(CompletionReceipt.Item.of(item.getProductId(), diff, after, recordId));
        }
        // 重复完成路径读到的本身就是库中的单据行，直接用它拼装回执即可
        CompletionReceipt receipt = buildReceipt(order, items, receiptItems);
        receipt.setHasDifference(hasDifference);
        return receipt;
    }

    private CompletionReceipt buildReceipt(StocktakeOrder order, List<StocktakeOrderItem> items,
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
        receipt.setOrderNo(order.getStocktakeNo());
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

    private List<StocktakeOrderItem> listItems(Long orderId) {
        // 按商品升序处理，与库存行加锁顺序一致
        return itemMapper.selectList(Wrappers.<StocktakeOrderItem>lambdaQuery()
                .eq(StocktakeOrderItem::getStocktakeOrderId, orderId)
                .orderByAsc(StocktakeOrderItem::getProductId));
    }

    private Map<Long, Product> loadProducts(List<StocktakeOrderItem> items) {
        if (items.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = items.stream().map(StocktakeOrderItem::getProductId).distinct().toList();
        // 批量查商品后在内存建 id 索引，避免逐条明细查库造成 N+1 查询
        return productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
    }

    private void fillItemNames(List<StocktakeOrderItem> items) {
        Map<Long, Product> productMap = loadProducts(items);
        for (StocktakeOrderItem item : items) {
            Product p = productMap.get(item.getProductId());
            if (p != null) {
                item.setProductCode(p.getProductCode());
                item.setProductName(p.getProductName());
                item.setUnitName(p.getUnitName());
            }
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

    private void requireStatus(StocktakeOrder order, String expected, String message) {
        if (!expected.equals(order.getStatus())) {
            throw new BusinessException(message);
        }
    }

    private void checkVersion(StocktakeOrder order, Integer version) {
        if (version == null || !Objects.equals(order.getVersion(), version)) {
            throw new BusinessException(BizConstant.CODE_VERSION_CONFLICT, "盘点单已被他人修改，请刷新后重试");
        }
    }

    private String generateNo() {
        // 盘点单号：ST 前缀 + 毫秒时间戳 + 3 位随机数，兼顾可读与唯一
        return "ST" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
