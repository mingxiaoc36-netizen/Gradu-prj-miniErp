package com.warehouse.business;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.common.BizConstant;
import com.warehouse.common.BusinessException;
import com.warehouse.common.CompletionReceipt;
import com.warehouse.common.CreateOrderResult;
import com.warehouse.inventory.entity.Inventory;
import com.warehouse.inventory.entity.InventoryRecord;
import com.warehouse.inventory.mapper.InventoryMapper;
import com.warehouse.inventory.mapper.InventoryRecordMapper;
import com.warehouse.masterdata.entity.Product;
import com.warehouse.masterdata.entity.Warehouse;
import com.warehouse.masterdata.mapper.ProductMapper;
import com.warehouse.masterdata.mapper.WarehouseMapper;
import com.warehouse.purchase.dto.PurchaseSaveRequest;
import com.warehouse.purchase.entity.PurchaseOrder;
import com.warehouse.purchase.service.PurchaseService;
import com.warehouse.sales.dto.SalesSaveRequest;
import com.warehouse.sales.entity.SalesOrder;
import com.warehouse.sales.service.SalesService;
import com.warehouse.stocktake.dto.StocktakeInputRequest;
import com.warehouse.stocktake.entity.StocktakeOrder;
import com.warehouse.stocktake.entity.StocktakeOrderItem;
import com.warehouse.stocktake.mapper.StocktakeOrderItemMapper;
import com.warehouse.stocktake.service.StocktakeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 业务正确性验收测试，逐条对应毕设方案 §5.5「必须通过的验收场景」。
 *
 * <p>这些场景是论文与答辩的核心工程证据：并发扣减、重复完成、首次入库竞争、
 * 中途失败回滚、盘点与出库竞争、乐观锁、越权拒绝。测试直接调用 Service 层（真实事务 + 真实锁），
 * 只有越权场景走 MockMvc 以覆盖 {@code @PreAuthorize} 与方法级权限链路。</p>
 *
 * <p>隔离策略：每个用例自建商品与库存，不依赖也不破坏演示数据的口径；
 * 盘点用例在 finally 中取消单据，保证仓库冻结标记不会泄漏到后续用例。</p>
 */
// 独立的内存库名：本类带 MockMvc，上下文缓存键与其他 @SpringBootTest 不同，
// 若共用 warehouse 库会重复执行 schema.sql 导致建表冲突。
// LOCK_TIMEOUT 放大到 10s，避免并发用例在慢机器上被 H2 默认锁超时误伤。
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:warehouse_business;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;LOCK_TIMEOUT=10000"
})
@AutoConfigureMockMvc
class BusinessScenarioTest {

    private static final long WAREHOUSE_ID = 1L;
    private static final long ADMIN_ID = 1L;
    private static final long SUPPLIER_ID = 1L;
    private static final long CUSTOMER_ID = 1L;

    @Autowired
    private PurchaseService purchaseService;
    @Autowired
    private SalesService salesService;
    @Autowired
    private StocktakeService stocktakeService;
    @Autowired
    private ProductMapper productMapper;
    @Autowired
    private InventoryMapper inventoryMapper;
    @Autowired
    private InventoryRecordMapper recordMapper;
    @Autowired
    private WarehouseMapper warehouseMapper;
    @Autowired
    private StocktakeOrderItemMapper stocktakeItemMapper;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    // ==================== 1. 超库存并发销售 ====================

    @Test
    @DisplayName("库存 10、两张销售单各出 7 并发完成：仅一单成功，另一单保持已确认，最终库存 3")
    void concurrentOversellOnlyOneSucceeds() throws Exception {
        Product product = newProduct("OS");
        setStock(product.getId(), "10");

        SalesOrder orderA = confirmedSales(product.getId(), "7");
        SalesOrder orderB = confirmedSales(product.getId(), "7");

        List<Throwable> results = runConcurrently(
                () -> salesService.complete(orderA.getId(), orderA.getVersion(), ADMIN_ID),
                () -> salesService.complete(orderB.getId(), orderB.getVersion(), ADMIN_ID));

        long succeeded = results.stream().filter(Objects::isNull).count();
        assertEquals(1, succeeded, "库存只够一单出库，必须恰好一单成功");

        Throwable failure = results.stream().filter(Objects::nonNull).findFirst().orElseThrow();
        assertTrue(failure instanceof BusinessException, "失败方应是业务异常而不是系统异常");
        assertTrue(failure.getMessage().contains("库存不足"), "失败提示应说明库存不足：" + failure.getMessage());

        SalesOrder orderAReloaded = salesService.detail(orderA.getId());
        SalesOrder orderBReloaded = salesService.detail(orderB.getId());
        String completedStatus = BizConstant.COMPLETED;
        long completedCount = List.of(orderAReloaded, orderBReloaded).stream()
                .filter(o -> completedStatus.equals(o.getStatus())).count();
        assertEquals(1, completedCount);
        SalesOrder pending = completedStatus.equals(orderAReloaded.getStatus()) ? orderBReloaded : orderAReloaded;
        assertEquals(BizConstant.CONFIRMED, pending.getStatus(), "失败单据应保持已确认，可稍后重试");

        assertEquals(0, new BigDecimal("3").compareTo(stockOf(product.getId())));
        long records = recordMapper.selectCount(Wrappers.<InventoryRecord>lambdaQuery()
                .eq(InventoryRecord::getBizType, BizConstant.SALES_OUT)
                .in(InventoryRecord::getBizOrderId, List.of(orderA.getId(), orderB.getId())));
        assertEquals(1L, records, "成功出库只产生一条流水，失败方不得留下流水");
    }

    // ==================== 2. 同一采购单并发完成 + 重复重试 ====================

    @Test
    @DisplayName("同一采购单两人同时完成、随后再次重试：只入库一次，每条明细只有一条流水，回执稳定")
    void concurrentCompleteSamePurchaseIsIdempotent() throws Exception {
        Product p1 = newProduct("PC1");
        Product p2 = newProduct("PC2");
        PurchaseOrder order = confirmedPurchase(List.of(p1.getId(), p2.getId()), List.of("20", "30"));

        List<Throwable> results = runConcurrently(
                () -> purchaseService.complete(order.getId(), order.getVersion(), ADMIN_ID),
                () -> purchaseService.complete(order.getId(), order.getVersion(), ADMIN_ID));
        assertTrue(results.stream().allMatch(Objects::isNull),
                "并发完成同一采购单应幂等成功，不应有一方报错：" + results);

        assertEquals(0, new BigDecimal("20").compareTo(stockOf(p1.getId())));
        assertEquals(0, new BigDecimal("30").compareTo(stockOf(p2.getId())));
        assertEquals(2L, purchaseRecordsOf(order.getId()), "两条明细各一条入库流水");

        // 再次重试：走 COMPLETED 幂等分支，按流水重建回执
        PurchaseOrder completed = purchaseService.detail(order.getId());
        CompletionReceipt retry1 = purchaseService.complete(order.getId(), completed.getVersion(), ADMIN_ID);
        CompletionReceipt retry2 = purchaseService.complete(order.getId(), completed.getVersion(), ADMIN_ID);
        assertEquals(BizConstant.COMPLETED, retry1.getStatus());
        assertEquals(retry1.getCompletedAt(), retry2.getCompletedAt(), "同一单据的重试回执必须完全一致");
        assertEquals(2L, purchaseRecordsOf(order.getId()), "重试不得重复入库");
        assertEquals(0, new BigDecimal("20").compareTo(stockOf(p1.getId())));
    }

    // ==================== 3. 两个采购单首次入库竞争 ====================

    @Test
    @DisplayName("两个采购单同时对无库存行的同一商品首次入库：仅一条库存行，数量为两单之和")
    void concurrentFirstStockInCreatesSingleInventoryRow() throws Exception {
        Product product = newProduct("FI");
        assertNull(findInventory(product.getId()), "前置条件：该商品尚无库存行");

        PurchaseOrder orderA = confirmedPurchase(List.of(product.getId()), List.of("5"));
        PurchaseOrder orderB = confirmedPurchase(List.of(product.getId()), List.of("7"));

        List<Throwable> results = runConcurrently(
                () -> purchaseService.complete(orderA.getId(), orderA.getVersion(), ADMIN_ID),
                () -> purchaseService.complete(orderB.getId(), orderB.getVersion(), ADMIN_ID));
        assertTrue(results.stream().allMatch(Objects::isNull),
                "仓库行锁应把两次首次入库串行化，两单都应成功：" + results);

        List<Inventory> rows = inventoryMapper.selectList(Wrappers.<Inventory>lambdaQuery()
                .eq(Inventory::getWarehouseId, WAREHOUSE_ID)
                .eq(Inventory::getProductId, product.getId()));
        assertEquals(1, rows.size(), "唯一约束下只能保留一条实时库存");
        assertEquals(0, new BigDecimal("12").compareTo(rows.get(0).getQuantity()), "数量应为两单入库量之和");
        assertEquals(2L, purchaseRecordsOf(orderA.getId()) + purchaseRecordsOf(orderB.getId()));
    }

    // ==================== 4. 多商品出库中途不足回滚 ====================

    @Test
    @DisplayName("多商品出库中途不足：单据状态、已扣库存、已写流水全部回滚")
    void midWayInsufficientRollsBackEverything() {
        Product enough = newProduct("RB1");
        Product insufficient = newProduct("RB2");
        setStock(enough.getId(), "100");
        setStock(insufficient.getId(), "1");

        // 按商品 ID 升序处理明细：enough 先入库成功，insufficient 才失败，用于验证前一项已回滚
        SalesOrder order = confirmedSales(List.of(enough.getId(), insufficient.getId()), List.of("5", "5"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> salesService.complete(order.getId(), order.getVersion(), ADMIN_ID));
        assertTrue(ex.getMessage().contains("库存不足"), ex.getMessage());

        assertEquals(BizConstant.CONFIRMED, salesService.detail(order.getId()).getStatus());
        assertEquals(0, new BigDecimal("100").compareTo(stockOf(enough.getId())), "先处理商品的扣减必须回滚");
        assertEquals(0, new BigDecimal("1").compareTo(stockOf(insufficient.getId())));
        assertEquals(0L, recordMapper.selectCount(Wrappers.<InventoryRecord>lambdaQuery()
                .eq(InventoryRecord::getBizType, BizConstant.SALES_OUT)
                .eq(InventoryRecord::getBizOrderId, order.getId())), "整单回滚后不得残留流水");
    }

    // ==================== 5. 开始盘点与销售出库并发 ====================

    @Test
    @DisplayName("开始盘点与销售出库并发：出库被快照纳入或被冻结拒绝，不出现覆盖")
    void stocktakeStartRacesWithSalesOut() throws Exception {
        Product product = newProduct("ST1");
        setStock(product.getId(), "10");
        SalesOrder sale = confirmedSales(product.getId(), "3");

        CreateOrderResult draft = stocktakeService.create("并发场景测试", "test-st-race-" + UUID.randomUUID(), ADMIN_ID);
        Long stocktakeId = draft.getId();

        List<Throwable> results;
        try {
            results = runConcurrently(
                    () -> stocktakeService.start(stocktakeId, draft.getVersion(), ADMIN_ID),
                    () -> salesService.complete(sale.getId(), sale.getVersion(), ADMIN_ID));

            assertNull(results.get(0), "开始盘点应最终成功：" + results.get(0));

            boolean saleSucceeded = results.get(1) == null;
            StocktakeOrderItem item = findStocktakeItem(stocktakeId, product.getId());
            assertNotNull(item, "盘点快照应包含该商品");
            if (saleSucceeded) {
                // 出库先完成：快照必须看到扣减后的库存
                assertEquals(0, new BigDecimal("7").compareTo(item.getBookQuantity()),
                        "出库先完成时，账面快照应包含这次出库");
            } else {
                assertTrue(results.get(1).getMessage().contains("正在盘点"),
                        "盘点先冻结时，出库应被拒绝：" + results.get(1).getMessage());
                assertEquals(0, new BigDecimal("10").compareTo(item.getBookQuantity()),
                        "出库被拒绝时，账面快照应保持原值");
            }
            assertEquals(0, new BigDecimal(saleSucceeded ? "7" : "10").compareTo(stockOf(product.getId())));
        } finally {
            cancelStocktakeQuietly(stocktakeId);
        }
    }

    // ==================== 6. 两人保存同版本实盘 ====================

    @Test
    @DisplayName("两人基于同版本保存实盘：后提交者收到 409 冲突，不覆盖先提交者")
    void staleStocktakeInputRejected() {
        Product product = newProduct("ST2");
        setStock(product.getId(), "5");

        CreateOrderResult draft = stocktakeService.create("版本冲突测试", "test-st-stale-" + UUID.randomUUID(), ADMIN_ID);
        Long stocktakeId = draft.getId();
        try {
            stocktakeService.start(stocktakeId, draft.getVersion(), ADMIN_ID);
            StocktakeOrderItem item = findStocktakeItem(stocktakeId, product.getId());
            assertNotNull(item);

            StocktakeInputRequest first = inputRequest(draft.getVersion() + 1, item.getId(), "5");
            stocktakeService.input(stocktakeId, first);

            StocktakeInputRequest stale = inputRequest(draft.getVersion() + 1, item.getId(), "99");
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> stocktakeService.input(stocktakeId, stale));
            assertEquals(BizConstant.CODE_VERSION_CONFLICT, ex.getCode(), "陈旧版本应返回 409");
            assertEquals(0, new BigDecimal("5").compareTo(
                    findStocktakeItem(stocktakeId, product.getId()).getActualQuantity()),
                    "冲突请求不得覆盖已保存的实盘数");
        } finally {
            cancelStocktakeQuietly(stocktakeId);
        }
    }

    // ==================== 7. 盘点 0 值 / 漏填 / 无差异无零流水 ====================

    @Test
    @DisplayName("盘点：漏填拒绝、实盘 0 可提交、无差异不产生零流水、完成后解冻")
    void stocktakeZeroMissingAndNoZeroRecord() {
        Product product = newProduct("ST3");
        setStock(product.getId(), "5");

        CreateOrderResult draft = stocktakeService.create("盘点口径测试", "test-st-zero-" + UUID.randomUUID(), ADMIN_ID);
        Long stocktakeId = draft.getId();
        try {
            stocktakeService.start(stocktakeId, draft.getVersion(), ADMIN_ID);

            // 未录入直接完成 → 拒绝
            BusinessException missing = assertThrows(BusinessException.class,
                    () -> stocktakeService.complete(stocktakeId, draft.getVersion() + 1, ADMIN_ID));
            assertTrue(missing.getMessage().contains("未录入"), missing.getMessage());

            // 全量录入：目标商品实盘 0，其余按账面值（无差异）
            List<StocktakeOrderItem> items = stocktakeItemMapper.selectList(
                    Wrappers.<StocktakeOrderItem>lambdaQuery()
                            .eq(StocktakeOrderItem::getStocktakeOrderId, stocktakeId));
            StocktakeInputRequest request = new StocktakeInputRequest();
            request.setVersion(draft.getVersion() + 1);
            List<StocktakeInputRequest.Item> inputItems = new ArrayList<>();
            for (StocktakeOrderItem item : items) {
                BigDecimal actual = Objects.equals(item.getProductId(), product.getId())
                        ? BigDecimal.ZERO : item.getBookQuantity();
                StocktakeInputRequest.Item input = new StocktakeInputRequest.Item();
                input.setItemId(item.getId());
                input.setActualQuantity(actual);
                inputItems.add(input);
            }
            request.setItems(inputItems);
            stocktakeService.input(stocktakeId, request);

            CompletionReceipt receipt = stocktakeService.complete(stocktakeId, draft.getVersion() + 2, ADMIN_ID);
            assertTrue(receipt.getHasDifference(), "0 与 5 的差异应被识别");
            assertEquals(0, BigDecimal.ZERO.compareTo(stockOf(product.getId())), "实盘 0 应合法提交并过账");

            Long adjustRecords = recordMapper.selectCount(Wrappers.<InventoryRecord>lambdaQuery()
                    .eq(InventoryRecord::getBizType, BizConstant.STOCKTAKE_ADJUST)
                    .eq(InventoryRecord::getBizOrderId, stocktakeId));
            assertEquals(1L, adjustRecords, "无差异明细不产生零流水，只有目标商品一条调整流水");
            assertTrue(recordMapper.selectList(Wrappers.<InventoryRecord>lambdaQuery()
                            .eq(InventoryRecord::getBizType, BizConstant.STOCKTAKE_ADJUST)
                            .eq(InventoryRecord::getBizOrderId, stocktakeId))
                    .stream().noneMatch(r -> r.getChangeQuantity().compareTo(BigDecimal.ZERO) == 0));

            Warehouse warehouse = warehouseMapper.selectById(WAREHOUSE_ID);
            assertNull(warehouse.getActiveStocktakeId(), "盘点完成后必须解冻");
        } finally {
            cancelStocktakeQuietly(stocktakeId);
        }
    }

    // ==================== 8. 越权拒绝（接口级） ====================

    @Test
    @DisplayName("无权用户重试已完成单仍被拒绝；管理员重试返回原结果且不重复入库")
    void unauthorizedRetryRejectedOverHttp() throws Exception {
        long before = purchaseRecordsOf(1L);

        // manager 只有采购菜单查看权，没有 purchase:complete；即便单据已完成，幂等分支也不得越过权限
        String managerToken = login("manager");
        mockMvc.perform(post("/api/purchase/1/complete")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(403));
        assertEquals(before, purchaseRecordsOf(1L), "越权请求不得触碰库存");

        String adminToken = login("admin");
        mockMvc.perform(post("/api/purchase/1/complete")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
        assertEquals(before, purchaseRecordsOf(1L), "幂等重试不得重复入库");
    }

    // ==================== 辅助方法 ====================

    private Product newProduct(String prefix) {
        Product product = new Product();
        product.setProductCode(prefix + "-" + UUID.randomUUID().toString().substring(0, 8));
        product.setProductName("场景测试商品 " + prefix);
        product.setCategoryId(11L);
        product.setUnitName("件");
        product.setPurchasePrice(new BigDecimal("10.00"));
        product.setSalePrice(new BigDecimal("12.00"));
        product.setStatus(1);
        productMapper.insert(product);
        return product;
    }

    private Inventory findInventory(Long productId) {
        return inventoryMapper.selectOne(Wrappers.<Inventory>lambdaQuery()
                .eq(Inventory::getWarehouseId, WAREHOUSE_ID)
                .eq(Inventory::getProductId, productId));
    }

    private void setStock(Long productId, String quantity) {
        Inventory inv = findInventory(productId);
        if (inv == null) {
            Inventory created = new Inventory();
            created.setWarehouseId(WAREHOUSE_ID);
            created.setProductId(productId);
            created.setQuantity(new BigDecimal(quantity));
            created.setMinimumQuantity(BigDecimal.ZERO);
            created.setVersion(0);
            inventoryMapper.insert(created);
        } else {
            inventoryMapper.changeQuantity(inv.getId(),
                    new BigDecimal(quantity).subtract(inv.getQuantity()));
        }
    }

    private BigDecimal stockOf(Long productId) {
        Inventory inv = findInventory(productId);
        return inv == null ? BigDecimal.ZERO : inv.getQuantity();
    }

    private PurchaseOrder confirmedPurchase(List<Long> productIds, List<String> quantities) {
        PurchaseSaveRequest request = new PurchaseSaveRequest();
        request.setSupplierId(SUPPLIER_ID);
        request.setOrderDate(LocalDate.now());
        request.setExpectedArrivalDate(LocalDate.now().plusDays(3));
        request.setClientRequestId("test-po-" + UUID.randomUUID());
        request.setItems(buildPurchaseItems(productIds, quantities));
        CreateOrderResult created = purchaseService.create(request, ADMIN_ID);
        purchaseService.confirm(created.getId(), created.getVersion(), ADMIN_ID);
        return purchaseService.detail(created.getId());
    }

    private List<PurchaseSaveRequest.Item> buildPurchaseItems(List<Long> productIds, List<String> quantities) {
        List<PurchaseSaveRequest.Item> items = new ArrayList<>();
        for (int i = 0; i < productIds.size(); i++) {
            PurchaseSaveRequest.Item item = new PurchaseSaveRequest.Item();
            item.setProductId(productIds.get(i));
            item.setQuantity(new BigDecimal(quantities.get(i)));
            item.setUnitPrice(new BigDecimal("10.00"));
            items.add(item);
        }
        return items;
    }

    private SalesOrder confirmedSales(Long productId, String quantity) {
        return confirmedSales(List.of(productId), List.of(quantity));
    }

    private SalesOrder confirmedSales(List<Long> productIds, List<String> quantities) {
        SalesSaveRequest request = new SalesSaveRequest();
        request.setCustomerId(CUSTOMER_ID);
        request.setOrderDate(LocalDate.now());
        request.setClientRequestId("test-so-" + UUID.randomUUID());
        List<SalesSaveRequest.Item> items = new ArrayList<>();
        for (int i = 0; i < productIds.size(); i++) {
            SalesSaveRequest.Item item = new SalesSaveRequest.Item();
            item.setProductId(productIds.get(i));
            item.setQuantity(new BigDecimal(quantities.get(i)));
            item.setUnitPrice(new BigDecimal("12.00"));
            items.add(item);
        }
        request.setItems(items);
        CreateOrderResult created = salesService.create(request, ADMIN_ID);
        salesService.confirm(created.getId(), created.getVersion(), ADMIN_ID);
        return salesService.detail(created.getId());
    }

    private long purchaseRecordsOf(Long orderId) {
        return recordMapper.selectCount(Wrappers.<InventoryRecord>lambdaQuery()
                .eq(InventoryRecord::getBizType, BizConstant.PURCHASE_IN)
                .eq(InventoryRecord::getBizOrderId, orderId));
    }

    private StocktakeOrderItem findStocktakeItem(Long stocktakeId, Long productId) {
        return stocktakeItemMapper.selectOne(Wrappers.<StocktakeOrderItem>lambdaQuery()
                .eq(StocktakeOrderItem::getStocktakeOrderId, stocktakeId)
                .eq(StocktakeOrderItem::getProductId, productId));
    }

    private StocktakeInputRequest inputRequest(Integer version, Long itemId, String actual) {
        StocktakeInputRequest request = new StocktakeInputRequest();
        request.setVersion(version);
        StocktakeInputRequest.Item item = new StocktakeInputRequest.Item();
        item.setItemId(itemId);
        item.setActualQuantity(new BigDecimal(actual));
        request.setItems(List.of(item));
        return request;
    }

    /** 取消盘点并解冻；已完成或用例失败时都不影响后续用例 */
    private void cancelStocktakeQuietly(Long stocktakeId) {
        try {
            StocktakeOrder order = stocktakeService.detail(stocktakeId);
            if (!BizConstant.COMPLETED.equals(order.getStatus())
                    && !BizConstant.CANCELLED.equals(order.getStatus())) {
                stocktakeService.cancel(stocktakeId, order.getVersion(), "自动化测试清理", ADMIN_ID);
            }
        } catch (Exception ignored) {
            // 清理失败不应掩盖用例本身的断言结果
        }
    }

    /** 两线程在同一个起跑线上并发执行，返回各自的异常（成功为 null） */
    private List<Throwable> runConcurrently(Runnable... tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.length);
        CountDownLatch ready = new CountDownLatch(tasks.length);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Throwable>> futures = new ArrayList<>();
        try {
            for (Runnable task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    try {
                        task.run();
                        return null;
                    } catch (Throwable t) {
                        return t;
                    }
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "并发线程未能就绪");
            go.countDown();
            List<Throwable> results = new ArrayList<>();
            for (Future<Throwable> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private String login(String username) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("token").asText();
    }
}
