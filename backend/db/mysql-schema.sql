-- ============================================================
-- 基于 Spring Boot 的小型仓库进销存管理系统 - MySQL 8.0 空库初始化脚本
-- 由 schema.sql 同步生成（20 张表，含方案 6.7 节修订字段）
--
-- 用法（二选一）：
--   mysql -u root -p < schema-mysql.sql
--   mysql -u root -p -e "CREATE DATABASE warehouse ..." 后再导入
--
-- 说明：本脚本只建库建表；演示数据可用
--   mysql -u root -p warehouse < src/main/resources/data.sql
--   mysql -u root -p warehouse < src/main/resources/data-analytics.sql
-- 或启动后端时通过 spring.sql.init 加载（见 application-mysql.yml 注释）。
-- ============================================================
CREATE DATABASE IF NOT EXISTS warehouse
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE warehouse;

-- ------------------------------------------------------------
-- 1. 系统用户
-- ------------------------------------------------------------
CREATE TABLE sys_user (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    real_name     VARCHAR(50)  NOT NULL,
    phone         VARCHAR(20),
    status        TINYINT      NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_user_username UNIQUE (username),
    CONSTRAINT uk_sys_user_phone UNIQUE (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 2. 系统角色
-- ------------------------------------------------------------
CREATE TABLE sys_role (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_code  VARCHAR(50)  NOT NULL,
    role_name  VARCHAR(50)  NOT NULL,
    status     TINYINT      NOT NULL DEFAULT 1,
    remark     VARCHAR(255),
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_role_code UNIQUE (role_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 3. 系统权限（菜单 / 按钮 / 接口）
-- ------------------------------------------------------------
CREATE TABLE sys_permission (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id       BIGINT,
    permission_code VARCHAR(100) NOT NULL,
    permission_name VARCHAR(100) NOT NULL,
    permission_type VARCHAR(20)  NOT NULL,
    route_path      VARCHAR(255),
    sort_no         INT          NOT NULL DEFAULT 0,
    status          TINYINT      NOT NULL DEFAULT 1,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_permission_code UNIQUE (permission_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 4. 用户-角色关联
-- ------------------------------------------------------------
CREATE TABLE sys_user_role (
    user_id    BIGINT   NOT NULL,
    role_id    BIGINT   NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 5. 角色-权限关联
-- ------------------------------------------------------------
CREATE TABLE sys_role_permission (
    role_id       BIGINT   NOT NULL,
    permission_id BIGINT   NOT NULL,
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (role_id, permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 6. 仓库（首版单仓库，保留 active_stocktake_id 持久冻结标记）
-- ------------------------------------------------------------
CREATE TABLE warehouse (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    warehouse_code      VARCHAR(30)  NOT NULL,
    warehouse_name      VARCHAR(100) NOT NULL,
    address             VARCHAR(255),
    manager_id          BIGINT,
    status              TINYINT      NOT NULL DEFAULT 1,
    active_stocktake_id BIGINT,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_warehouse_code UNIQUE (warehouse_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 7. 商品分类（两级）
-- ------------------------------------------------------------
CREATE TABLE product_category (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id     BIGINT,
    category_code VARCHAR(30)  NOT NULL,
    category_name VARCHAR(100) NOT NULL,
    sort_no       INT          NOT NULL DEFAULT 0,
    status        TINYINT      NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_product_category_code UNIQUE (category_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 8. 商品
-- ------------------------------------------------------------
CREATE TABLE product (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_code   VARCHAR(50)  NOT NULL,
    barcode        VARCHAR(50),
    product_name   VARCHAR(150) NOT NULL,
    category_id    BIGINT       NOT NULL,
    specification  VARCHAR(100),
    unit_name      VARCHAR(20)  NOT NULL,
    purchase_price DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    sale_price     DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    status         TINYINT      NOT NULL DEFAULT 1,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_product_code UNIQUE (product_code),
    CONSTRAINT uk_product_barcode UNIQUE (barcode)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 9. 供应商
-- ------------------------------------------------------------
CREATE TABLE supplier (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    supplier_code VARCHAR(30)  NOT NULL,
    supplier_name VARCHAR(150) NOT NULL,
    contact_name  VARCHAR(50),
    phone         VARCHAR(20),
    address       VARCHAR(255),
    status        TINYINT      NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_supplier_code UNIQUE (supplier_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 10. 客户
-- ------------------------------------------------------------
CREATE TABLE customer (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_code VARCHAR(30)  NOT NULL,
    customer_name VARCHAR(150) NOT NULL,
    contact_name  VARCHAR(50),
    phone         VARCHAR(20),
    address       VARCHAR(255),
    status        TINYINT      NOT NULL DEFAULT 1,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_customer_code UNIQUE (customer_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 11. 采购单表头
-- ------------------------------------------------------------
CREATE TABLE purchase_order (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no              VARCHAR(40)  NOT NULL,
    client_request_id     VARCHAR(64)  NOT NULL,
    supplier_id           BIGINT       NOT NULL,
    warehouse_id          BIGINT       NOT NULL,
    order_date            DATE         NOT NULL,
    expected_arrival_date DATE,
    status                VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    total_amount          DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    version               INT          NOT NULL DEFAULT 0,
    created_by            BIGINT       NOT NULL,
    confirmed_by          BIGINT,
    confirmed_at          DATETIME,
    completed_by          BIGINT,
    completed_at          DATETIME,
    cancelled_by          BIGINT,
    cancelled_at          DATETIME,
    cancel_reason         VARCHAR(500),
    remark                VARCHAR(500),
    created_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_purchase_order_no UNIQUE (order_no),
    CONSTRAINT uk_purchase_client_request UNIQUE (client_request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 12. 采购单明细
-- ------------------------------------------------------------
CREATE TABLE purchase_order_item (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    purchase_order_id BIGINT        NOT NULL,
    product_id       BIGINT         NOT NULL,
    quantity         DECIMAL(14,3)  NOT NULL,
    unit_price       DECIMAL(12,2)  NOT NULL,
    line_amount      DECIMAL(14,2)  NOT NULL,
    created_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_purchase_item_product UNIQUE (purchase_order_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 13. 销售单表头
-- ------------------------------------------------------------
CREATE TABLE sales_order (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no          VARCHAR(40)  NOT NULL,
    client_request_id VARCHAR(64)  NOT NULL,
    customer_id       BIGINT       NOT NULL,
    warehouse_id      BIGINT       NOT NULL,
    order_date        DATE         NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    total_amount      DECIMAL(14,2) NOT NULL DEFAULT 0.00,
    version           INT          NOT NULL DEFAULT 0,
    created_by        BIGINT       NOT NULL,
    confirmed_by      BIGINT,
    confirmed_at      DATETIME,
    completed_by      BIGINT,
    completed_at      DATETIME,
    cancelled_by      BIGINT,
    cancelled_at      DATETIME,
    cancel_reason     VARCHAR(500),
    remark            VARCHAR(500),
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sales_order_no UNIQUE (order_no),
    CONSTRAINT uk_sales_client_request UNIQUE (client_request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 14. 销售单明细
-- ------------------------------------------------------------
CREATE TABLE sales_order_item (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    sales_order_id BIGINT        NOT NULL,
    product_id     BIGINT        NOT NULL,
    quantity       DECIMAL(14,3) NOT NULL,
    unit_price     DECIMAL(12,2) NOT NULL,
    line_amount    DECIMAL(14,2) NOT NULL,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sales_item_product UNIQUE (sales_order_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 15. 实时库存
-- ------------------------------------------------------------
CREATE TABLE inventory (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    warehouse_id     BIGINT        NOT NULL,
    product_id       BIGINT        NOT NULL,
    quantity         DECIMAL(14,3) NOT NULL DEFAULT 0.000,
    minimum_quantity DECIMAL(14,3) NOT NULL DEFAULT 0.000,
    version          INT           NOT NULL DEFAULT 0,
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_inventory_warehouse_product UNIQUE (warehouse_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 16. 库存流水
-- ------------------------------------------------------------
CREATE TABLE inventory_record (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    record_no       VARCHAR(50)  NOT NULL,
    biz_type        VARCHAR(30)  NOT NULL,
    biz_order_id    BIGINT       NOT NULL,
    biz_order_no    VARCHAR(40)  NOT NULL,
    biz_item_id     BIGINT       NOT NULL,
    warehouse_id    BIGINT       NOT NULL,
    product_id      BIGINT       NOT NULL,
    change_quantity DECIMAL(14,3) NOT NULL,
    before_quantity DECIMAL(14,3) NOT NULL,
    after_quantity  DECIMAL(14,3) NOT NULL,
    operator_id     BIGINT       NOT NULL,
    occurred_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    remark          VARCHAR(500),
    CONSTRAINT uk_inventory_record_no UNIQUE (record_no),
    CONSTRAINT uk_inventory_record_source UNIQUE (biz_type, biz_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 17. 盘点单表头
-- ------------------------------------------------------------
CREATE TABLE stocktake_order (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    stocktake_no      VARCHAR(40)  NOT NULL,
    client_request_id VARCHAR(64)  NOT NULL,
    warehouse_id      BIGINT       NOT NULL,
    stocktake_date    DATE         NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    version           INT          NOT NULL DEFAULT 0,
    created_by        BIGINT       NOT NULL,
    started_by        BIGINT,
    started_at        DATETIME,
    completed_by      BIGINT,
    completed_at      DATETIME,
    cancelled_by      BIGINT,
    cancelled_at      DATETIME,
    cancel_reason     VARCHAR(500),
    remark            VARCHAR(500),
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_stocktake_no UNIQUE (stocktake_no),
    CONSTRAINT uk_stocktake_client_request UNIQUE (client_request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 18. 盘点单明细（actual/difference 允许 NULL，区分未录入与实盘为 0）
-- ------------------------------------------------------------
CREATE TABLE stocktake_order_item (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    stocktake_order_id BIGINT        NOT NULL,
    product_id         BIGINT        NOT NULL,
    book_quantity      DECIMAL(14,3) NOT NULL,
    actual_quantity    DECIMAL(14,3),
    difference_quantity DECIMAL(14,3),
    created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_stocktake_item_product UNIQUE (stocktake_order_id, product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 19. 系统配置（统计口径的可靠数据起点、规则版本等键值配置）
-- ------------------------------------------------------------
CREATE TABLE sys_config (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key   VARCHAR(100) NOT NULL,
    config_value VARCHAR(500) NOT NULL,
    value_type   VARCHAR(20)  NOT NULL DEFAULT 'STRING',
    remark       VARCHAR(255),
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_config_key UNIQUE (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 20. AI 助手工具调用审计（每次模型工具调用一行，可追溯）
-- ------------------------------------------------------------
CREATE TABLE ai_operation_log (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id    VARCHAR(64)  NOT NULL,
    tool_call_id  VARCHAR(64)  NOT NULL,
    user_id       BIGINT,
    warehouse_id  BIGINT,
    model_name    VARCHAR(64),
    prompt_version VARCHAR(32),
    tool_name     VARCHAR(64),
    request_params_summary VARCHAR(500),
    response_summary       VARCHAR(1000),
    data_as_of    DATETIME,
    rule_version  VARCHAR(32),
    execution_status VARCHAR(20),
    error_code    VARCHAR(64),
    duration_ms   BIGINT,
    created_at    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ai_log_toolcall UNIQUE (request_id, tool_call_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ------------------------------------------------------------
-- 索引
-- ------------------------------------------------------------
CREATE INDEX idx_product_category ON product (category_id);
CREATE INDEX idx_category_parent ON product_category (parent_id);
CREATE INDEX idx_purchase_supplier_date ON purchase_order (supplier_id, order_date);
CREATE INDEX idx_purchase_status ON purchase_order (status);
CREATE INDEX idx_sales_customer_date ON sales_order (customer_id, order_date);
CREATE INDEX idx_sales_status ON sales_order (status);
CREATE INDEX idx_stocktake_date_status ON stocktake_order (stocktake_date, status);
CREATE INDEX idx_inventory_product ON inventory (product_id);
CREATE INDEX idx_record_query ON inventory_record (warehouse_id, product_id, occurred_at);
CREATE INDEX idx_record_order ON inventory_record (biz_type, biz_order_id);
CREATE INDEX idx_ai_log_request ON ai_operation_log (request_id);
