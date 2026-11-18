package com.warehouse.stocktake.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
import com.warehouse.inventory.entity.Inventory;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
     * 创建盘点草稿
     */
    // 事务放 Service 层：草稿落库为原子操作；rollbackFor 让受检异常也回滚
    @Transactional(rollbackFor = Exception.class)
    public Long create(String remark, String clientRequestId, Long userId) {
        // 幂等键查重：网络重试或重复点击时直接返回原盘点单，防止重复建单
        if (StringUtils.hasText(clientRequestId)) {
            StocktakeOrder exist = orderMapper.selectOne(Wrappers.<StocktakeOrder>lambdaQuery()
                    .eq(StocktakeOrder::getClientRequestId, clientRequestId));
            if (exist != null) {
                return exist.getId();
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
        orderMapper.insert(order);
        return order.getId();
    }

    /**
     * 开始盘点：冻结仓库并生成账面快照（DRAFT → COUNTING）
     */
    // 冻结仓库、生成快照与状态变更须同一事务，避免只冻结未生成快照
    @Transactional(rollbackFor = Exception.class)
    public void start(Long id, Integer version, Long userId) {
        StocktakeOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("盘点单不存在");
        }
        requireStatus(order, BizConstant.DRAFT, "只有草稿状态才能开始盘点");
        // 乐观锁校验，防止并发开始/编辑盘点时相互覆盖
        checkVersion(order, version);

        // 锁仓库，要求没有进行中的盘点
        // 行锁使"检查是否已有盘点 + 写入冻结标记"互斥，防止并发开启两个盘点
        Warehouse warehouse = warehouseMapper.selectForUpdate(order.getWarehouseId());
        // 同一仓库同时只允许一个进行中的盘点，否则快照口径互相干扰
        if (warehouse.getActiveStocktakeId() != null) {
            throw new BusinessException("仓库已有进行中的盘点单，请先完成或取消");
        }

        // 生成账面快照：全部启用商品 + 已有库存商品（含停用）
        Map<Long, BigDecimal> stockMap = inventoryMapper.selectList(
                        Wrappers.<Inventory>lambdaQuery().eq(Inventory::getWarehouseId, warehouse.getId()))
                .stream().collect(Collectors.toMap(Inventory::getProductId, Inventory::getQuantity));
        List<Product> products = productMapper.selectList(null);
        Set<Long> productIds = new HashSet<>(stockMap.keySet());
        productIds.addAll(products.stream().map(Product::getId).toList());

        for (Long productId : productIds) {
            StocktakeOrderItem item = new StocktakeOrderItem();
            item.setStocktakeOrderId(id);
            item.setProductId(productId);
            item.setBookQuantity(stockMap.getOrDefault(productId, BigDecimal.ZERO));
            item.setActualQuantity(null);
            item.setDifferenceQuantity(null);
            itemMapper.insert(item);
        }

        // 写冻结标记
        // 持久化到仓库表，采购入库/销售出库/盘点完成均检查此标记，期间禁止库存变更
        warehouse.setActiveStocktakeId(id);
        warehouseMapper.updateById(warehouse);

        order.setStatus(BizConstant.COUNTING);
        order.setStartedBy(userId);
        order.setStartedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    /**
     * 录入实盘数量（COUNTING 期间）
     */
    // 多条明细实盘数须一次性原子写入，避免只录入了一部分
    @Transactional(rollbackFor = Exception.class)
    public void input(Long id, StocktakeInputRequest request) {
        StocktakeOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("盘点单不存在");
        }
        requireStatus(order, BizConstant.COUNTING, "盘点未开始，无法录入实盘数");

        for (StocktakeInputRequest.Item input : request.getItems()) {
            StocktakeOrderItem item = itemMapper.selectById(input.getItemId());
            if (item == null || !Objects.equals(item.getStocktakeOrderId(), id)) {
                throw new BusinessException("盘点明细不存在");
            }
            item.setActualQuantity(input.getActualQuantity());
            itemMapper.updateById(item);
        }
    }

    /**
     * 完成盘点：差异过账并解冻（COUNTING → COMPLETED）
     */
    // 差异过账、状态完成与解冻须同一事务，任一项失败则整体回滚
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long id, Integer version, Long userId) {
        StocktakeOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("盘点单不存在");
        }
        // 幂等：已完成直接返回，防止重复完成导致差异被重复过账
        if (BizConstant.COMPLETED.equals(order.getStatus())) {
            return;
        }
        requireStatus(order, BizConstant.COUNTING, "盘点未开始或已取消，无法完成");
        // 乐观锁校验，防止并发出库/编辑基于过期单据状态完成盘点
        checkVersion(order, version);

        // 锁住仓库行，保证完成与取消/其它盘点互斥
        Warehouse warehouse = warehouseMapper.selectForUpdate(order.getWarehouseId());
        // 确认冻结标记仍属于本单，防止被其它流程解冻后误过账
        if (!Objects.equals(warehouse.getActiveStocktakeId(), id)) {
            throw new BusinessException("盘点冻结标记异常，无法完成");
        }

        List<StocktakeOrderItem> items = itemMapper.selectList(
                Wrappers.<StocktakeOrderItem>lambdaQuery()
                        .eq(StocktakeOrderItem::getStocktakeOrderId, id)
                        .orderByAsc(StocktakeOrderItem::getProductId));

        // 校验实盘数已全部填写，并逐项校验库存基准，计算差异过账
        for (StocktakeOrderItem item : items) {
            if (item.getActualQuantity() == null) {
                throw new BusinessException("存在未录入实盘数量的商品，请先完成录入");
            }
            // 锁库存行并校验当前库存仍等于账面快照，防止冻结期间被改动导致差异错账
            Inventory inv = inventoryMapper.selectForUpdate(warehouse.getId(), item.getProductId());
            BigDecimal current = inv != null ? inv.getQuantity() : BigDecimal.ZERO;
            if (current.compareTo(item.getBookQuantity()) != 0) {
                throw new BusinessException("库存基准已发生变化，请取消盘点后重新开始");
            }
            // 差异 = 实盘 - 账面，正数调增、负数调减；adjust 内部按 before/after/change 写流水
            BigDecimal diff = item.getActualQuantity().subtract(item.getBookQuantity());
            item.setDifferenceQuantity(diff);
            itemMapper.updateById(item);
            if (diff.compareTo(BigDecimal.ZERO) != 0) {
                inventoryService.adjust(warehouse.getId(), item.getProductId(), diff,
                        BizConstant.STOCKTAKE_ADJUST, order.getId(), order.getStocktakeNo(),
                        item.getId(), userId, "盘点差异调整");
            }
        }

        // 完成并解冻（同一事务提交）
        // 冻结标记与库存调整一并提交，杜绝已解冻但差异未过账的中间态
        order.setStatus(BizConstant.COMPLETED);
        order.setCompletedBy(userId);
        order.setCompletedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);

        warehouse.setActiveStocktakeId(null);
        warehouseMapper.updateById(warehouse);
    }

    /**
     * 取消盘点（DRAFT/COUNTING → CANCELLED），解冻但不修改库存
     */
    // 解冻与状态变更同一事务；rollbackFor 保证受检异常同样回滚
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason, Long userId) {
        StocktakeOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("盘点单不存在");
        }
        // 幂等：已取消直接返回，避免重复解冻或覆盖原有取消原因
        if (BizConstant.CANCELLED.equals(order.getStatus())) {
            return;
        }
        if (!BizConstant.DRAFT.equals(order.getStatus()) && !BizConstant.COUNTING.equals(order.getStatus())) {
            throw new BusinessException("已完成的盘点单不能取消");
        }
        // 乐观锁校验，防止并发取消/录入导致状态相互覆盖
        checkVersion(order, version);

        // 行锁下确认冻结标记属于本单才解冻，避免误清掉其它盘点的冻结标记
        Warehouse warehouse = warehouseMapper.selectForUpdate(order.getWarehouseId());
        if (Objects.equals(warehouse.getActiveStocktakeId(), id)) {
            warehouse.setActiveStocktakeId(null);
            warehouseMapper.updateById(warehouse);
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
        List<StocktakeOrderItem> items = itemMapper.selectList(
                Wrappers.<StocktakeOrderItem>lambdaQuery()
                        .eq(StocktakeOrderItem::getStocktakeOrderId, id)
                        .orderByAsc(StocktakeOrderItem::getId));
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

    // ==================== 辅助方法 ====================

    private void fillItemNames(List<StocktakeOrderItem> items) {
        if (items.isEmpty()) {
            return;
        }
        List<Long> ids = items.stream().map(StocktakeOrderItem::getProductId).distinct().toList();
        // 批量查商品后在内存建 id 索引，避免逐条明细查库造成 N+1 查询
        Map<Long, Product> productMap = productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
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
            throw new BusinessException("盘点单已被他人修改，请刷新后重试");
        }
    }

    private String generateNo() {
        // 盘点单号：ST 前缀 + 毫秒时间戳 + 3 位随机数，兼顾可读与唯一
        return "ST" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
