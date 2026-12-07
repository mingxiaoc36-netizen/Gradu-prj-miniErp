# 基于 Spring Boot 的小型仓库进销存管理系统

面向电子产品仓储经营场景的进销存一体化管理系统，覆盖采购、销售、库存、盘点四大业务闭环，并提供统计看板、库存风险分析与 AI 助手，实现 RBAC 权限控制与库存事务一致性。演示数据为智能手机、平板、智能穿戴、笔记本、显示器、外设与网络设备等电子产品。

## 技术栈

| 端 | 技术 |
|---|---|
| 后端 | Java 17 · Spring Boot 3.2 · Spring Security + JWT · MyBatis-Plus · H2（MySQL 兼容模式）/ MySQL 8.0 |
| 前端 | Vue 3 · TypeScript · Vite · Element Plus · Pinia · Vue Router |
| AI | 自研 OpenAI 兼容客户端对接 DeepSeek（Function Calling + 5 个只读白名单工具 + 审计） |
| 样式 | 对齐帝杰安智慧工厂（Fantastic-admin + shadcn 蓝白主题，企业蓝 #1552ff） |

## 功能清单

- **登录与权限**：JWT 登录、用户管理、角色管理、菜单/按钮级权限（RBAC），关键操作按钮按权限显隐
- **基础资料**：商品分类（两级）、商品、供应商、客户、默认仓库
- **采购管理**：草稿、确认、整单入库、取消、详情、幂等建单、预计到货日期
- **销售管理**：草稿、确认、整单出库、取消、详情、防负库存
- **库存管理**：实时库存、最低库存预警、库存流水追踪
- **盘点管理**：整仓冻结、账面快照、实盘录入、差异过账、解冻
- **统计看板**：采购/销售金额与环比、销售趋势、销量排行、分类占比、低库存与风险清单
- **库存风险分析**：30 天观测窗口、逐日投影、在途到货桶、逾期在途、滞销筛选、采购建议
- **AI 助手**：自然语言查数、风险解释、采购建议（只读工具、降级、建议行内填单）
- **AI 智能识别**：新增供应商/客户/商品时粘贴一段文字，模型抽取字段并回填表单（字段白名单、只填空白项、写入审计）
- **大模型配置**：运行期配置接口地址/模型/密钥、连通性测试、密钥脱敏
- **AI 调用日志**：工具调用审计查询（操作人、工具、状态、耗时、数据时点、规则版本）

## 目录结构

```
仓库进销存系统/
├── backend/          # Spring Boot 后端
│   ├── db/           # MySQL 8.0 空库初始化脚本与部署说明
│   ├── src/main/
│   │   ├── java/com/warehouse/   # 业务代码（含 analytics/ 与 ai/）
│   │   └── resources/
│   │       ├── schema.sql          # 建表脚本（20 张表）
│   │       ├── data.sql            # 基础种子数据（截至 2026-10-22）
│   │       ├── data-analytics.sql  # 统计分析演示数据（演示日 2026-12-07）
│   │       ├── application.yml     # 默认 H2 配置
│   │       └── application-mysql.yml
│   ├── src/test/     # 自动化测试（含 §5.5 业务验收场景）
│   └── tools/        # 演示数据生成、接口验收脚本、实验评估材料（eval/）
└── frontend/         # Vue 3 前端
    └── src/
        ├── views/    # 页面（业务、统计、AI、系统设置、404）
        ├── layouts/  # 布局
        ├── api/      # 接口封装
        ├── store/    # 状态管理
        └── utils/    # 金额、权限等工具
```

## 运行说明

### 一键启动（推荐）

在项目根目录 `仓库进销存系统/` 下任选一种：

| 场景 | 命令 |
|---|---|
| Windows（双击或终端） | `start.bat`，或终端执行 `.\start.bat` |
| Git Bash / Linux / macOS | `bash start.sh` |

脚本会自动完成这些事：

1. 把 `JAVA_HOME` 指向 JDK 17 并把 Maven 加入 `PATH`（本机系统默认是 JDK 8，且 `java` 命令指向损坏路径，直接手动启动会失败）
2. 首次运行自动执行 `npm install`
3. 先启动后端（8080），**等后端就绪后**再启动前端（5173），避免打开页面时接口报错
4. `start.bat` 打开两个独立窗口分别运行前后端；`start.sh` 后端放后台（日志写临时文件）、前端放前台

启动后访问：

- 前端页面：http://localhost:5173
- 后端接口：http://localhost:8080
- H2 控制台：http://localhost:8080/h2-console（JDBC URL `jdbc:h2:mem:warehouse`，用户名 `sa`，密码留空）
- 默认账号：`admin` / `123456`

> **请访问 `localhost`，不要写 `127.0.0.1`**：本机 Vite 5 默认只监听 IPv6 `[::1]:5173`。
> 如需用 `127.0.0.1` 或同一局域网的其他设备访问，可在 `frontend/vite.config.ts` 的 `server` 中加一行 `host: true`。

**停止服务**：`start.bat` 关闭那两个黑色窗口即可；`start.sh` 按 `Ctrl+C`。
若 8080 被残留进程占用，先查 PID 再结束：`netstat -ano | findstr :8080` → `taskkill /F /PID <PID>`。

**换机器 / 安装路径变了**：改两个脚本顶部的 `WAREHOUSE_JAVA_HOME` 与 `WAREHOUSE_MAVEN_HOME`，
或先设置同名环境变量再运行（脚本优先使用环境变量的值）。

> `start.bat` 内容保持纯英文：Windows 的 `cmd.exe` 按系统 GBK 代码页解析 `.bat`，
> 文件里写中文会导致引号错乱、脚本无法执行，所以中文说明统一放在本文件。

### 环境要求

- JDK 17（本机已装：`D:\HMCL-3.5.7\jdk-17.0.11.9-hotspot`）
- Maven 3.9（本机已装：`D:\tools\apache-maven-3.9.9`）
- Node.js 18+

### 手动分步启动（脚本不可用时使用）

后端（端口 8080）：

```bash
export JAVA_HOME="D:/HMCL-3.5.7/jdk-17.0.11.9-hotspot"
cd backend
"D:/tools/apache-maven-3.9.9/bin/mvn" spring-boot:run
```

后端启动后自动在内存 H2 数据库建表并灌入种子数据，无需安装 MySQL。

前端（端口 5173）：

```bash
cd frontend
npm install   # 首次运行
npm run dev
```

浏览器访问 http://localhost:5173

## 默认账号

| 账号 | 密码 | 角色 |
|---|---|---|
| admin | 123456 | 系统管理员（兼任全部角色） |
| buyer | 123456 | 采购员 |
| seller | 123456 | 销售员 |
| keeper | 123456 | 仓库管理员 |
| manager | 123456 | 经营管理者 |

## 演示数据与刷新

- `data.sql`：基础业务数据（用户、权限、商品、供应商、客户、期初库存与历史单据），时间截至 2026-10-22。
- `data-analytics.sql`：统计分析演示数据，由 `backend/tools/gen_analytics_data.py` 生成，默认演示日 **2026-12-07**，30 天分析窗口 `[2026-11-07, 2026-12-07)`。

统计看板、风险分析与 AI 回答都依赖“最近 30 天”的滚动窗口。答辩前若演示日已推移，用同一脚本平移数据（场景结构不变）：

```bash
cd backend
python tools/gen_analytics_data.py                  # 默认演示日 2026-12-07
DEMO_DATE=2026-12-20 python tools/gen_analytics_data.py   # 答辩前一天刷新
```

生成后重启后端即可（H2 内存库每次启动重新加载）。不要手工改 `data-analytics.sql`。

> 自定义每日数据前的提示：`data.sql` 与 `data-analytics.sql` 的时间必须不重叠（前者截至 10-22，后者从 10-28 起），否则库存流水的期初会重复计算。

## 测试

```bash
cd backend
mvn test
```

`BusinessScenarioTest` 按方案 §5.5 覆盖：超库存并发销售、同一采购单并发完成与重试、两个采购单首次入库竞争、多商品出库中途不足回滚、盘点开始与出库并发、同版本实盘冲突、盘点 0 值/漏填/无差异无零流水、越权重试拒绝。AI 与算法域另有 `AiToolTest`、`AiAuditServiceTest`、`SuggestionFormulaTest`。

实验材料（AI 问答标注集、补货策略对照模拟）在 `backend/tools/eval/`，用法见其 README。

## 切换 MySQL 8.0

```bash
mysql -u root -p < backend/db/mysql-schema.sql
# 可选导入演示数据
mysql -u root -p warehouse < backend/src/main/resources/data.sql
mysql -u root -p warehouse < backend/src/main/resources/data-analytics.sql
```

然后设置 `MYSQL_HOST/MYSQL_PORT/MYSQL_DATABASE/MYSQL_USER/MYSQL_PASSWORD`，以 `--spring.profiles.active=mysql` 启动。详见 `backend/db/README.md`。

## 核心设计

- **库存一致性**：库存变化与流水在同一事务中提交，`before + change = after` 可追溯
- **防负库存**：销售出库使用行级锁定 + 库存充足校验，多商品单任一不足则整单回滚
- **幂等**：单据完成通过状态 + 流水唯一约束（`biz_type + biz_item_id`）保证不重复记账
- **盘点冻结**：整仓冻结（仓库表持久 `active_stocktake_id`），盘点期间拒绝一切库存变更
- **乐观锁**：单据编辑/确认/完成携带版本号，防止两人同时操作相互覆盖
- **RBAC**：用户-角色-权限三层模型，接口通过权限码鉴权，前端菜单与关键按钮按权限显隐
- **AI 只读闭环**：模型只能调用 5 个只读工具，写操作一律拒绝；每次工具调用写审计，可查询追溯
- **可解释分析**：风险与采购建议由后端规则计算，模型只负责解释，结果带数据时点与规则版本

## 说明

- 默认使用 H2 内存模式（MySQL 兼容），每次重启自动重建，适合开发与答辩演示；切换 MySQL 见上文。
- AI 助手默认通过环境变量 `DEEPSEEK_API_KEY` 注入密钥，未配置或调用失败时自动降级，不影响进销存业务。
- JWT 密钥可用环境变量 `JWT_SECRET` 覆盖；生产环境务必设置。
- H2 控制台仅在默认 H2 环境开放，MySQL profile 下关闭。
