# 基于 Spring Boot 的小型仓库进销存管理系统

面向小型仓库的进销存一体化管理系统，覆盖采购、销售、库存、盘点四大业务闭环，并实现 RBAC 权限控制与库存事务一致性。

## 技术栈

| 端 | 技术 |
|---|---|
| 后端 | Java 17 · Spring Boot 3.2 · Spring Security + JWT · MyBatis-Plus · H2（MySQL 兼容模式） |
| 前端 | Vue 3 · TypeScript · Vite · Element Plus · Pinia · Vue Router |
| 样式 | 参考帝杰安智慧工厂（Fantastic-admin + shadcn 中性色）风格 |

## 功能清单

- **登录与权限**：JWT 登录、用户管理、角色管理、菜单/按钮权限（RBAC）
- **基础资料**：商品分类（两级）、商品、供应商、客户、默认仓库
- **采购管理**：草稿、确认、整单入库、取消、详情
- **销售管理**：草稿、确认、整单出库、取消、详情
- **库存管理**：实时库存、最低库存预警、库存流水追踪
- **盘点管理**：整仓冻结、账面快照、实盘录入、差异过账、解冻

## 目录结构

```
仓库进销存系统/
├── backend/          # Spring Boot 后端
│   └── src/main/
│       ├── java/com/warehouse/   # 业务代码
│       └── resources/
│           ├── schema.sql        # 建表脚本（18 张表）
│           └── data.sql          # 种子数据
└── frontend/         # Vue 3 前端
    └── src/
        ├── views/    # 页面
        ├── layouts/  # 布局
        ├── api/      # 接口封装
        └── store/    # 状态管理
```

## 运行说明

### 环境要求

- JDK 17（本机已装：`D:\HMCL-3.5.7\jdk-17.0.11.9-hotspot`）
- Maven 3.9（本机已装：`D:\tools\apache-maven-3.9.9`）
- Node.js 18+

> 本机 `java` 命令可能指向损坏路径，请使用 JDK 17 完整路径，或正确配置 `JAVA_HOME`。

### 启动后端（端口 8080）

```bash
export JAVA_HOME="D:/HMCL-3.5.7/jdk-17.0.11.9-hotspot"
cd backend
"D:/tools/apache-maven-3.9.9/bin/mvn" spring-boot:run
```

后端启动后自动在内存 H2 数据库建表并灌入种子数据，无需安装 MySQL。
H2 控制台：http://localhost:8080/h2-console （JDBC URL: `jdbc:h2:mem:warehouse`，用户名 `sa`，密码留空）

### 启动前端（端口 5173）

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

## 核心设计

- **库存一致性**：库存变化与流水在同一事务中提交，`before + change = after` 可追溯
- **防负库存**：销售出库使用行级锁定 + 库存充足校验，多商品单任一不足则整单回滚
- **幂等**：单据完成通过状态 + 流水唯一约束（`biz_type + biz_item_id`）保证不重复记账
- **盘点冻结**：整仓冻结（仓库表持久 `active_stocktake_id`），盘点期间拒绝一切库存变更
- **乐观锁**：单据编辑/确认/完成携带版本号，防止两人同时操作相互覆盖
- **RBAC**：用户-角色-权限三层模型，接口通过权限码鉴权

## 说明

- 数据库采用 H2 内存模式（MySQL 兼容），每次重启自动重建，适合开发与答辩演示。
- 如需切换正式 MySQL，修改 `application.yml` 中的数据源配置即可，表结构已在 `schema.sql` 中。
