# 代码导读（CODE GUIDE）

> 这份文档帮你**快速熟悉代码模块**：先看整体分层，再按模块找到每个类，最后跟着一条完整调用链走一遍。
> 代码里已补齐中文注释，配合本导读食用效果最佳。功能与运行说明见 [README.md](./README.md)。

---

## 一、先建立整体印象：分层架构

后端采用经典的**三层架构**（Controller → Service → Mapper），前端采用**页面 → API 封装 → 后端**的单向调用。

```
【浏览器】
   │  Vue 页面 (views/*.vue)
   │  ├─ 交互与展示，只负责调用 api，不写业务逻辑
   ▼
前端 API 封装 (api/index.ts + request.ts)
   │  ├─ index.ts：一个函数对应一个后端接口
   │  └─ request.ts：统一加 Token、统一处理 401/403、统一拆响应
   │  HTTP / JSON + JWT
   ▼
Controller 层 (com.warehouse.*.controller)
   │  ├─ 接收参数、@PreAuthorize 权限校验、调用 Service、包装 Result
   │  └─ 不做业务判断，只做"转发"
   ▼
Service 层 (com.warehouse.*.service)   ★ 业务逻辑都在这里
   │  ├─ 状态流转校验、事务边界(@Transactional)、幂等/乐观锁/防并发
   │  └─ 调用 Mapper 读写数据，调用 InventoryService 统一过账
   ▼
Mapper 层 (com.warehouse.*.mapper)
   │  ├─ MyBatis-Plus BaseMapper 通用 CRUD + 自定义 SQL
   │  └─ SELECT ... FOR UPDATE 行级锁就写在这一层
   ▼
H2 / MySQL 数据库 (schema.sql + data.sql)
```

**一句话记忆**：页面负责"长得好看"，Controller 负责"把门（权限）"，Service 负责"讲道理（业务规则）"，Mapper 负责"存取数据"。

---

## 二、后端模块地图

后端根包：`backend/src/main/java/com/warehouse/`

| 包 | 职责 | 关键类（先看这几个） |
|---|---|---|
| `WarehouseApplication.java` | 启动入口 | `@MapperScan` 扫描所有 Mapper |
| `common/` | 全局通用件 | `Result`（统一响应）、`PageResult`（分页）、`BizConstant`（状态/流水类型常量）、`BusinessException` + `GlobalExceptionHandler`（异常→友好提示） |
| `auth/` | 认证与权限 | `AuthController`（登录）、`AuthService`（校验密码）、`JwtUtil`（签发/解析 Token）、`JwtAuthenticationFilter`（每次请求解析 Token）、`UserDetailsServiceImpl`（加载用户权限）、`SecurityUtils`（取当前登录人）、`LoginUser` |
| `config/` | 框架配置 | `SecurityConfig`（放行规则/无状态/CORS/开启权限注解）、`MybatisPlusConfig`（分页插件）、`MyMetaObjectHandler`（自动填时间）、`DataInitializer`（启动时把种子密码加密成 BCrypt） |
| `system/` | 用户/角色/权限管理 | `UserController`、`RoleController`（RBAC 三张表的维护入口） |
| `masterdata/` | 基础资料 | `ProductController`（商品）、`ProductCategoryController`（两级分类树）、`SupplierController`、`CustomerController`、`WarehouseController` |
| `purchase/` | 采购管理 | `PurchaseController` → **`PurchaseService`（核心）** → `PurchaseOrder` / `PurchaseOrderItem` |
| `sales/` | 销售管理 | `SalesController` → **`SalesService`（核心）** |
| `inventory/` | 库存与流水 | **`InventoryService`（核心：入库/出库/盘点调整统一入口）**、`InventoryController`、`Inventory` / `InventoryRecord` |
| `stocktake/` | 盘点管理 | `StocktakeController` → **`StocktakeService`（核心：冻结→快照→实盘→差异过账）** |
| `analytics/` | 统计与风险分析 | `AnalyticsController`、`InventoryRiskService`（逐日投影）、`PurchaseSuggestionService`（采购建议公式） |
| `ai/` | AI 助手与智能识别 | `AiController`（/chat、/extract）、`AiAuditController`（调用日志）、`AiConfigController`（模型配置）、`AiAssistantService`（编排/降级）、`AiExtractService`（文本抽取字段，白名单+校验+审计）、`AiAuditService`（审计写入与查询）、`tool/` 下 5 个只读工具 |

每个业务模块内部目录结构一致，找到规律后一眼就能定位：

```
purchase/
├── controller/   # HTTP 接口
├── service/      # 业务逻辑（重点）
├── entity/       # 数据库表对应的实体（表头 + 明细）
├── dto/          # 入参对象（如 PurchaseSaveRequest）
└── mapper/       # 数据访问接口
```

> 实体字段的含义已在代码里逐字段注释；不确定字段类型/约束时，对照 `backend/src/main/resources/schema.sql`（20 张表，含 `sys_config` 与 `ai_operation_log`）。MySQL 版见 `backend/db/mysql-schema.sql`。

---

## 三、前端模块地图

前端根：`frontend/src/`

| 文件/目录 | 职责 | 建议先看 |
|---|---|---|
| `main.ts` | 应用入口，挂载 Pinia / Router / Element Plus | ✅ |
| `App.vue` | 根组件，仅作路由出口 | ✅ |
| `router/index.ts` | 路由表 + 全局前置守卫（检查 Token） | ✅ |
| `store/user.ts` | Pinia 用户状态：token、userId、permissions、login/logout | ✅ |
| `api/request.ts` | Axios 封装：加 Token、处理 401/403、拆响应 | ✅ |
| `api/index.ts` | 所有接口函数，按业务分组 | ✅ |
| `layouts/index.vue` | 主布局：白色单侧栏 + 标签页 + 工具栏 + 内容区；**菜单按权限过滤** | ✅ |
| `utils/permission.ts` | `usePermission()`：按钮级权限判断，供采购/销售/盘点/库存页控制操作按钮显隐 | ✅ |
| `utils/aiFill.ts` | `applyExtractedFields()`：AI 识别结果回填，只填空白字段、忽略未知键 | |
| `components/AiExtractPanel.vue` | AI 智能识别面板：新增供应商/客户/商品弹窗底部粘贴文本抽取字段 | |
| `views/login/index.vue` | 登录页 | |
| `views/dashboard/index.vue` | 统计看板：金额/单量卡片、销售趋势、销量排行、分类占比、低库存与风险清单、权限化快捷入口 | |
| `views/masterdata/*.vue` | 基础资料 5 页（分类/商品/供应商/客户/仓库） | |
| `views/purchase/index.vue` | 采购：列表 + 明细弹窗 + 详情抽屉 + 完成回执 | |
| `views/sales/index.vue` | 销售：结构与采购页几乎一样，可对照阅读 | |
| `views/inventory/index.vue` | 实时库存 + 库存流水两个标签页 | |
| `views/stocktake/index.vue` | 盘点：开始/录入实盘/完成/取消 | |
| `views/analytics/risk.vue` | 库存风险分析：逐日投影、在途桶、滞销筛选、采购建议与填单 | |
| `views/ai/index.vue` | AI 助手：对话、工具痕迹、建议填单、调用日志抽屉（`ai:audit`） | |
| `views/system/*.vue` | 用户管理、角色管理（权限树勾选）、大模型配置 | |
| `views/error/404.vue` | 兜底路由页面 | |

**规律**：业务页面大多是同一个套路 —— `loadData()` 拉列表 → 表格展示 → 弹窗表单 → 调 `api/index.ts` 的函数 → 刷新列表。读懂 `purchase/index.vue` 一个，其他页面就都会了。

### 3.1 列表页布局约定（整页不滚动，只有表格滚）

所有列表页共用一套骨架：**页头 + 筛选区固定，只有表格体滚动，整个页面不出现滚动条**。

```
.page-container           height:100% + overflow:hidden —— 整页不滚
├── .page-header          固定（标题 + 新增按钮）
└── .card-panel           flex:1 + min-height:0 —— 吃满剩余高度
    ├── .search-bar / .status-tabs   固定
    ├── .el-table         flex:1       表头固定、表体内部滚动
    └── .pagination-wrap             固定，贴在卡片底部
```

关键 CSS 全部集中在 `frontend/src/styles/index.css`，改这一处就全局生效：

| 选择器 | 作用 |
|---|---|
| `.page-container` | `height:100%` + `overflow:hidden`，页面整体不产生滚动条 |
| `.page-container > .page-header` | `flex:0 0 auto`，页头不参与压缩 |
| `.page-container > .card-panel` | `flex:1` + `min-height:0`，面板占满剩余高度 |
| `.page-container > .card-panel > .el-table` | `flex:1` + `height:auto`，**覆盖 Element Plus 默认的 `height:fit-content`**（不覆盖就拉不高） |

表格能"表头固定 + 表体滚动"并不是写了 `sticky`，而是 Element Plus 自带 flex 结构：
`.el-table__inner-wrapper`（纵向 flex）→ 表头 `flex-shrink:0` + 表体 `flex:1`（内部 `el-scrollbar`）。
只要 `.el-table` 有一个确定高度，这套结构就自动生效。

两处例外已单独处理：

- **库存管理**：表格在 `el-tabs` 里，需要 `.el-tabs` → `.el-tabs__content` → `.el-tab-pane` 逐层 `flex:1 min-height:0`。
- **统计看板**：内容较长，`.page-container.dashboard` 允许 `overflow-y:auto`，滚动只发生在看板自身区域。

新增列表页时，沿用 `<div class="page-container">` → `.page-header` + `.card-panel` → `el-table` 这套结构，就自动获得上述行为。

---

## 四、跟着一条完整调用链走一遍（强烈建议）

以**销售出库**（点击"出库"按钮 → 扣减库存 → 写流水）为例，这是全系统最能体现设计的一条链：

```
① 前端 views/sales/index.vue
   用户点"出库" → doComplete(row) → 带 row.version 调 completeSales(...)

② api/index.ts 的 completeSales(id, { version })
   → request.ts 加上 Authorization: Bearer <token> 发出 POST /api/sales/{id}/complete

③ SalesController.complete(@PathVariable id, @RequestBody OperationRequest)
   → @PreAuthorize("hasAuthority('sales:complete')") 先校验权限
   → 取当前操作人 SecurityUtils.getUserId()，转调 Service

④ SalesService.complete(id, version, userId)   ★ 核心
   → selectByIdForUpdate 锁单据 + requireStatus 校验必须是 CONFIRMED
   → checkVersion 校验乐观锁（防止别人刚改过）
   → 锁仓库行，检查 activeStocktakeId 是否正在盘点（盘点冻结）
   → 预查商品名（用于库存不足时友好提示）
   → 逐项调 inventoryService.stockOut(...)

⑤ InventoryService.stockOut(...)   ★ 统一过账
   → selectForUpdate 锁库存行
   → 校验库存是否充足，不足抛 BusinessException（整单回滚）
   → before - qty = after，更新库存 + version+1
   → writeRecord 写一条流水（before / change / after 三个值都记下来）

⑥ 回到 SalesService：单据状态改 COMPLETED，写完成人和完成时间
   上述全部在 @Transactional 里，任何一步失败整单回滚
```

把这条链在 IDE 里跟着断点走一遍，比读十遍文档都管用。采购入库走的是同一套骨架，只是第⑤步换成 `stockIn`。

---

## 五、核心设计速查（答辩重点 → 代码位置）

| 设计点 | 一句话说明 | 去哪里看 |
|---|---|---|
| **库存一致性** | 库存变化与流水同事务提交，`before + change = after` | `InventoryService` 的 `stockIn/stockOut/adjust` + `writeRecord` |
| **防负库存** | 出库行级锁 + 充足校验，任一商品不足整单回滚 | `InventoryService.stockOut`（`selectForUpdate`）、`SalesService.complete` |
| **幂等** | 建单靠 `clientRequestId`；完成靠状态 + 流水唯一约束 `(biz_type, biz_item_id)` | 各 Service 的 `create`（查重）与 `complete`（已完成直接 return）；`schema.sql` 唯一约束 |
| **盘点冻结** | 仓库表持久 `active_stocktake_id`，盘点期间拒绝一切出入库 | `StocktakeService.start/complete` + `PurchaseService.complete` / `SalesService.complete` 里的冻结检查 |
| **乐观锁** | 编辑/确认/完成带 `version`，不一致就提示刷新 | 各 Service 的 `checkVersion` + 实体 `version` 字段 |
| **RBAC** | 用户-角色-权限三层；接口权限码鉴权，前端菜单按权限过滤 | `SecurityConfig`、`sys_*` 三表、`@PreAuthorize`、`layouts/index.vue` |

---

## 六、数据库表关系（20 张表）

```
系统域：sys_user ──< sys_user_role >── sys_role ──< sys_role_permission >── sys_permission
基础域：product_category(自关联两级) ──< product ──<...(被各单据明细引用)
        supplier / customer / warehouse
业务域：purchase_order ──< purchase_order_item
        sales_order    ──< sales_order_item
        stocktake_order ──< stocktake_order_item
库存域：inventory（仓库×商品 唯一）  ← 被出入库更新
        inventory_record（流水，记录 before/change/after，biz_item_id 唯一防重复）
分析域：sys_config（统计口径可靠起点、规则版本）
AI 域：ai_operation_log（一次工具调用一行，request_id+tool_call_id 唯一）
```

> 表结构、字段类型、唯一约束、索引都在 `schema.sql`；MySQL 8.0 版在 `db/mysql-schema.sql`。初始演示数据在 `data.sql`，统计分析数据在 `data-analytics.sql`（由 `tools/gen_analytics_data.py` 生成，金额与库存流水已通过脚本自检）。

---

## 七、建议的阅读顺序

1. **先跑起来**：按 README 启动前后端，用 `admin / 123456` 登录，随手点几个页面，建立感性认识。
2. **看数据长什么样**：读 `schema.sql` + `data.sql`，理解 20 张表和它们之间的关系。
3. **看统一约定**：`common/Result.java`、`BizConstant.java`（状态常量）、`api/request.ts`（前后端如何约定响应格式）。
4. **走一条竖线**：按第四节调用链，从前端按钮跟到数据库，读懂"销售出库"。
5. **对照读采购**：`PurchaseService` 结构与销售几乎一致，快速扫一遍。
6. **啃最难的盘点**：`StocktakeService`（冻结 → 快照 → 实盘 → 差异过账），这是毕设方案修订的亮点。
7. **看分析与 AI**：`analytics/`（风险投影与采购建议公式）→ `ai/`（工具白名单、编排、审计）；前端对应 `views/analytics/risk.vue` 与 `views/ai/index.vue`。
8. **最后看权限**：`SecurityConfig` + `JwtAuthenticationFilter` + `store/user.ts` + `layouts/index.vue`（菜单过滤）+ `utils/permission.ts`（按钮过滤）。

---

## 八、调试小技巧

- **看 SQL**：`application.yml` 开启 `logging.level.com.warehouse=debug` 可打印 MyBatis-Plus 执行的 SQL。
- **看数据**：H2 控制台 http://localhost:8080/h2-console（JDBC URL `jdbc:h2:mem:warehouse`，用户 `sa`，密码空）。数据是内存态，**重启即重置**。
- **看流水是否自洽**：每次出入库后查 `inventory_record`，确认 `before + change = after`，且同一 `biz_item_id` 只有一条流水。
- **改代码后**：后端 `mvn test`（含 §5.5 并发验收场景）、前端 `npm run build` 快速验证没写坏。
- **演示数据过期**：`python tools/gen_analytics_data.py`（可用 `DEMO_DATE` 指定演示日），重启后端即可。

祝阅读顺利 —— 代码里的中文注释就是为你准备的。
