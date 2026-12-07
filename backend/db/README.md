# MySQL 8.0 部署说明

开发与演示默认使用 H2 内存库（启动即建表、自动加载种子数据）。切换 MySQL 时按下面步骤操作。

## 1. 建库建表

```bash
mysql -u root -p < db/mysql-schema.sql
```

脚本会创建 `warehouse` 库（utf8mb4）与 20 张表（全部 InnoDB），包含毕设方案 6.7 节的全部修订字段：
`client_request_id`、`version`、`expected_arrival_date`、`active_stocktake_id`、
`cancelled_by/at/reason`、`started_by/at`、`actual_quantity`/`difference_quantity`（可空）、
`ai_operation_log`、`sys_config`。

如需修改库名，编辑脚本开头的 `CREATE DATABASE` 与 `USE` 两行。

## 2. 导入演示数据（可选）

```bash
mysql -u root -p warehouse < src/main/resources/data.sql
mysql -u root -p warehouse < src/main/resources/data-analytics.sql
```

`data.sql` 中用户密码为占位符 `PENDING`，后端首次启动时由 `DataInitializer` 统一加密为 `123456`。

## 3. 启动应用

```bash
export MYSQL_HOST=localhost
export MYSQL_PORT=3306
export MYSQL_DATABASE=warehouse
export MYSQL_USER=root
export MYSQL_PASSWORD=your-password
java -jar warehouse-backend-1.0.0.jar --spring.profiles.active=mysql
```

`application-mysql.yml` 将 `spring.sql.init.mode` 设为 `never`，不会在启动时重复执行建表或种子脚本。

## 4. 与 H2 的差异说明

业务代码未使用数据库方言特性：分页由 MyBatis-Plus 自动识别方言（见 `MybatisPlusConfig`），
库存并发依赖 `SELECT ... FOR UPDATE` 与带条件的单条 UPDATE，两者在 InnoDB 下语义一致。
切换后建议跑一遍 `mvn test`，尤其是 `BusinessScenarioTest` 中的并发用例，用于验证目标库的行锁行为。
