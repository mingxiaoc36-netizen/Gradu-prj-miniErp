package com.warehouse.sales.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.common.PageResult;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 销售单服务：草稿、确认、出库、取消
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

    // 事务放 Service 层：单据头与明细需原子创建；rollbackFor 让受检异常也回滚，避免半截单据
    @Transactional(rollbackFor = Exception.class)
    public Long create(SalesSaveRequest request, Long userId) {
        // 幂等键查重：网络重试或重复点击时直接返回原单，防止重复建单
        if (StringUtils.hasText(request.getClientRequestId())) {
            SalesOrder exist = orderMapper.selectOne(Wrappers.<SalesOrder>lambdaQuery()
                    .eq(SalesOrder::getClientRequestId, request.getClientRequestId()));
            if (exist != null) {
                return exist.getId();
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
        orderMapper.insert(order);

        insertItems(order.getId(), request.getItems());
        return order.getId();
    }

    // 删旧明细再插新明细须原子完成，事务内执行避免其它请求读到半更新状态
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SalesSaveRequest request) {
        SalesOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("销售单不存在");
        }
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
        SalesOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("销售单不存在");
        }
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

    // 整单出库扣多商品库存并写流水，与单据状态同一事务；任一商品不足则整单回滚
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long id, Integer version, Long userId) {
        SalesOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("销售单不存在");
        }
        // 幂等：已完成直接返回，防止重复出库导致库存与流水重复记账（唯一约束兜底）
        if (BizConstant.COMPLETED.equals(order.getStatus())) {
            return;
        }
        requireStatus(order, BizConstant.CONFIRMED, "只有已确认的销售单才能出库");
        // 乐观锁校验，避免并发出库时基于过期单据状态重复操作
        checkVersion(order, version);

        // 锁住仓库行，使冻结标记检查与本次出库互斥，避免检查后被并发盘点冻结
        Warehouse warehouse = warehouseMapper.selectForUpdate(order.getWarehouseId());
        // 盘点期间账面快照固定，若允许出库会使实盘与账面失去可比性
        if (warehouse.getActiveStocktakeId() != null) {
            throw new BusinessException("仓库正在盘点，暂不能出库");
        }

        List<SalesOrderItem> items = itemMapper.selectList(
                Wrappers.<SalesOrderItem>lambdaQuery()
                        .eq(SalesOrderItem::getSalesOrderId, id)
                        .orderByAsc(SalesOrderItem::getProductId));

        // 预查商品名称，用于库存不足时给出友好提示
        // 按商品去重后一次性取回，避免出库循环中反复查库；逐项出库失败由事务回滚整单
        Map<Long, String> productNames = items.stream()
                .map(SalesOrderItem::getProductId).distinct()
                .collect(Collectors.toMap(Function.identity(), pid -> {
                    Product p = productMapper.selectById(pid);
                    return p != null ? p.getProductName() : String.valueOf(pid);
                }));

        for (SalesOrderItem item : items) {
            try {
                inventoryService.stockOut(warehouse.getId(), item.getProductId(), item.getQuantity(),
                        BizConstant.SALES_OUT, order.getId(), order.getOrderNo(), item.getId(),
                        userId, "销售出库");
            } catch (BusinessException e) {
                throw new BusinessException("商品「" + productNames.get(item.getProductId())
                        + "」库存不足，整单无法出库");
            }
        }

        order.setStatus(BizConstant.COMPLETED);
        order.setCompletedBy(userId);
        order.setCompletedAt(LocalDateTime.now());
        order.setVersion(order.getVersion() + 1);
        orderMapper.updateById(order);
    }

    // 取消需原子更新单据状态与审计字段；rollbackFor 保证受检异常同样回滚
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Integer version, String reason, Long userId) {
        SalesOrder order = orderMapper.selectByIdForUpdate(id);
        if (order == null) {
            throw new BusinessException("销售单不存在");
        }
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
        List<SalesOrderItem> items = itemMapper.selectList(
                Wrappers.<SalesOrderItem>lambdaQuery()
                        .eq(SalesOrderItem::getSalesOrderId, id)
                        .orderByAsc(SalesOrderItem::getId));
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

    // ==================== 辅助方法 ====================

    private void insertItems(Long orderId, List<SalesSaveRequest.Item> items) {
        for (SalesSaveRequest.Item it : items) {
            SalesOrderItem item = new SalesOrderItem();
            item.setSalesOrderId(orderId);
            item.setProductId(it.getProductId());
            item.setQuantity(it.getQuantity());
            item.setUnitPrice(it.getUnitPrice());
            item.setLineAmount(it.getQuantity().multiply(it.getUnitPrice()).setScale(2, RoundingMode.HALF_UP));
            itemMapper.insert(item);
        }
    }

    private BigDecimal calcTotal(List<SalesSaveRequest.Item> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (SalesSaveRequest.Item it : items) {
            total = total.add(it.getQuantity().multiply(it.getUnitPrice()));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    private void fillItemNames(List<SalesOrderItem> items) {
        if (items.isEmpty()) {
            return;
        }
        List<Long> ids = items.stream().map(SalesOrderItem::getProductId).distinct().toList();
        // 批量查商品后在内存建 id 索引，避免逐条明细查库造成 N+1 查询
        Map<Long, Product> productMap = productMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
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
            throw new BusinessException("单据已被他人修改，请刷新后重试");
        }
    }

    private String generateOrderNo() {
        // 销售单号：SO 前缀 + 毫秒时间戳 + 3 位随机数，兼顾可读与唯一
        return "SO" + System.currentTimeMillis()
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
    }
}
