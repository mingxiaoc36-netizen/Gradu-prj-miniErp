-- ============================================================
-- 种子数据：用户、角色、权限、基础资料、演示单据
-- 默认账号密码均为 123456（启动时由 DataInitializer 加密）
-- ============================================================

-- ------------------------------------------------------------
-- 系统用户（密码占位 PENDING，启动时统一加密为 123456 的 BCrypt 值）
-- ------------------------------------------------------------
INSERT INTO sys_user (id, username, password_hash, real_name, phone, status) VALUES
(1, 'admin',  'PENDING', '系统管理员',   '13800000001', 1),
(2, 'buyer',  'PENDING', '采购员',       '13800000002', 1),
(3, 'seller', 'PENDING', '销售员',       '13800000003', 1),
(4, 'keeper', 'PENDING', '仓库管理员',   '13800000004', 1),
(5, 'manager','PENDING', '经营管理者',   '13800000005', 1);

-- ------------------------------------------------------------
-- 系统角色
-- ------------------------------------------------------------
INSERT INTO sys_role (id, role_code, role_name, status, remark) VALUES
(1, 'ADMIN',   '系统管理员', 1, '拥有全部权限'),
(2, 'BUYER',   '采购员',     1, '负责采购业务'),
(3, 'SELLER',  '销售员',     1, '负责销售业务'),
(4, 'KEEPER',  '仓库管理员', 1, '负责入库出库盘点'),
(5, 'MANAGER', '经营管理者', 1, '查看统计与分析');

-- ------------------------------------------------------------
-- 用户-角色关联（admin 兼任全部角色，便于演示切换）
-- ------------------------------------------------------------
INSERT INTO sys_user_role (user_id, role_id) VALUES
(1, 1), (1, 2), (1, 3), (1, 4), (1, 5),
(2, 2),
(3, 3),
(4, 4),
(5, 5);

-- ------------------------------------------------------------
-- 权限（菜单 MENU / 按钮 BUTTON）
-- ------------------------------------------------------------
INSERT INTO sys_permission (id, parent_id, permission_code, permission_name, permission_type, route_path, sort_no, status) VALUES
(1,  NULL, 'dashboard',             '统计看板',     'MENU', '/dashboard', 1, 1),
(10, NULL, 'masterdata',            '基础资料',     'MENU', '/masterdata', 2, 1),
(11, 10,   'masterdata:category',   '商品分类',     'MENU', '/masterdata/category', 1, 1),
(12, 10,   'masterdata:product',    '商品管理',     'MENU', '/masterdata/product', 2, 1),
(13, 10,   'masterdata:supplier',   '供应商管理',   'MENU', '/masterdata/supplier', 3, 1),
(14, 10,   'masterdata:customer',   '客户管理',     'MENU', '/masterdata/customer', 4, 1),
(15, 10,   'masterdata:warehouse',  '仓库管理',     'MENU', '/masterdata/warehouse', 5, 1),
(20, NULL, 'purchase',              '采购管理',     'MENU', '/purchase', 3, 1),
(21, 20,   'purchase:confirm',      '采购确认',     'BUTTON', NULL, 1, 1),
(22, 20,   'purchase:complete',     '采购入库',     'BUTTON', NULL, 2, 1),
(23, 20,   'purchase:cancel',       '采购取消',     'BUTTON', NULL, 3, 1),
(30, NULL, 'sales',                 '销售管理',     'MENU', '/sales', 4, 1),
(31, 30,   'sales:confirm',         '销售确认',     'BUTTON', NULL, 1, 1),
(32, 30,   'sales:complete',        '销售出库',     'BUTTON', NULL, 2, 1),
(33, 30,   'sales:cancel',          '销售取消',     'BUTTON', NULL, 3, 1),
(40, NULL, 'inventory',             '库存管理',     'MENU', '/inventory', 5, 1),
(50, NULL, 'stocktake',             '盘点管理',     'MENU', '/stocktake', 6, 1),
(51, 50,   'stocktake:start',       '开始盘点',     'BUTTON', NULL, 1, 1),
(52, 50,   'stocktake:complete',    '完成盘点',     'BUTTON', NULL, 2, 1),
(53, 50,   'stocktake:cancel',      '取消盘点',     'BUTTON', NULL, 3, 1),
(60, NULL, 'system',                '系统管理',     'MENU', '/system', 7, 1),
(61, 60,   'system:user',           '用户管理',     'MENU', '/system/user', 1, 1),
(62, 60,   'system:role',           '角色管理',     'MENU', '/system/role', 2, 1);

-- AI 助手（阶段五）：入口权限码 ai:assistant，只授 ADMIN（全量）与 MANAGER
INSERT INTO sys_permission (id, parent_id, permission_code, permission_name, permission_type, route_path, sort_no, status) VALUES
(63, NULL, 'ai:assistant', 'AI 助手', 'MENU', '/ai', 8, 1);

-- AI 大模型配置（系统设置 → 大模型配置）：仅 ADMIN 可管理模型连接参数
INSERT INTO sys_permission (id, parent_id, permission_code, permission_name, permission_type, route_path, sort_no, status) VALUES
(64, 60, 'ai:config', '大模型配置', 'MENU', '/system/ai-config', 3, 1);

-- AI 调用日志（AI 助手 → 调用日志抽屉）：只授 ADMIN，用于审计追溯与答辩演示
INSERT INTO sys_permission (id, parent_id, permission_code, permission_name, permission_type, route_path, sort_no, status) VALUES
(65, 60, 'ai:audit', 'AI 调用日志', 'BUTTON', NULL, 4, 1);

-- ------------------------------------------------------------
-- 角色-权限关联
-- ------------------------------------------------------------
-- 系统管理员：全部
INSERT INTO sys_role_permission (role_id, permission_id)
SELECT 1, id FROM sys_permission;

-- 采购员：看板 + 基础资料 + 供应商 + 采购
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(2, 1), (2, 10), (2, 13), (2, 20), (2, 21), (2, 22), (2, 23);

-- 销售员：看板 + 基础资料 + 客户 + 销售
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(3, 1), (3, 10), (3, 14), (3, 30), (3, 31), (3, 32), (3, 33);

-- 仓库管理员：商品/分类/仓库 + 库存 + 盘点
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(4, 11), (4, 12), (4, 15), (4, 40), (4, 50), (4, 51), (4, 52), (4, 53);

-- 经营管理者：看板 + 库存 + 采购 + 销售（只读查看）+ AI 助手
INSERT INTO sys_role_permission (role_id, permission_id) VALUES
(5, 1), (5, 40), (5, 20), (5, 30), (5, 63);

-- ------------------------------------------------------------
-- 默认仓库
-- ------------------------------------------------------------
INSERT INTO warehouse (id, warehouse_code, warehouse_name, address, manager_id, status) VALUES
(1, 'WH001', '智慧工厂中心仓', '广东省深圳市宝安区智慧工厂产业园 1 号', 4, 1);

-- ------------------------------------------------------------
-- 商品分类（两级）
-- ------------------------------------------------------------
INSERT INTO product_category (id, parent_id, category_code, category_name, sort_no, status) VALUES
(1, NULL, 'SMART',    '智能终端', 1, 1),
(2, NULL, 'OFFICE',   '电脑办公', 2, 1),
(11, 1,    'SMART01', '智能手机', 1, 1),
(12, 1,    'SMART02', '平板电脑', 2, 1),
(13, 1,    'SMART03', '智能穿戴', 3, 1),
(14, 1,    'SMART04', '智能家居', 4, 1),
(21, 2,    'OFFICE01', '笔记本电脑', 1, 1),
(22, 2,    'OFFICE02', '显示器',     2, 1),
(23, 2,    'OFFICE03', '电脑外设',   3, 1),
(24, 2,    'OFFICE04', '网络设备',   4, 1);

-- ------------------------------------------------------------
-- 商品
-- ------------------------------------------------------------
INSERT INTO product (id, product_code, barcode, product_name, category_id, specification, unit_name, purchase_price, sale_price, status) VALUES
(1, 'P001', '6941234500018', '华为 Mate 60 Pro 智能手机',        11, '12GB+512GB 雅川青',   '台', 5200.00, 5999.00, 1),
(2, 'P002', '6941234500025', '小米平板 6 Pro',                  12, '11英寸 8GB+256GB',    '台', 2100.00, 2499.00, 1),
(3, 'P003', '6941234500032', 'Apple Watch Series 9 智能手表',   13, '45mm GPS版',          '块', 2600.00, 2999.00, 1),
(4, 'P004', '6941234500049', '小米智能音箱 Pro',                14, '12V 30W',             '台', 280.00,  349.00,  1),
(5, 'P005', '6941234500056', '联想 ThinkPad X1 Carbon 2024',    21, '14英寸 i7 32GB 1TB',  '台', 9800.00, 10999.00, 1),
(6, 'P006', '6941234500063', '戴尔 UltraSharp 27英寸 4K 显示器', 22, 'U2723QE',            '台', 2600.00, 3099.00, 1),
(7, 'P007', '6941234500070', '罗技 MX Master 3S 无线鼠标',      23, '蓝牙 2.4G 双模',      '个', 520.00,  649.00,  1),
(8, 'P008', '6941234500087', '华三 H3C NX54 千兆路由器',        24, 'Wi-Fi 6 5400M',       '台', 320.00,  399.00,  1);

-- ------------------------------------------------------------
-- 供应商
-- ------------------------------------------------------------
INSERT INTO supplier (id, supplier_code, supplier_name, contact_name, phone, address, status) VALUES
(1, 'SUP001', '深圳华强北电子供应链有限公司', '王经理', '13900000001', '广东省深圳市福田区华强北路', 1),
(2, 'SUP002', '南京中电数码贸易有限公司',     '李经理', '13900000002', '江苏省南京市玄武区珠江路',   1),
(3, 'SUP003', '苏州精工电子科技有限公司',     '赵经理', '13900000003', '江苏省苏州市工业园区',       1);

-- ------------------------------------------------------------
-- 客户
-- ------------------------------------------------------------
INSERT INTO customer (id, customer_code, customer_name, contact_name, phone, address, status) VALUES
(1, 'CUS001', '南京华强电子城旗舰店',   '陈店长', '13700000001', '江苏省南京市玄武区珠江路', 1),
(2, 'CUS002', '江苏苏宁易购（河西店）', '刘店长', '13700000002', '江苏省南京市建邺区江东中路', 1),
(3, 'CUS003', '华东数码批发商行',       '周经理', '13700000003', '江苏省南京市秦淮区中山东路', 1);

-- ------------------------------------------------------------
-- 实时库存（与下方流水保持自洽）
-- ------------------------------------------------------------
INSERT INTO inventory (id, warehouse_id, product_id, quantity, minimum_quantity, version, updated_at) VALUES
(1, 1, 1, 120.000, 20.000, 3, '2026-10-20 15:00:00'),
(2, 1, 2, 300.000, 50.000, 2, '2026-10-20 15:00:00'),
(3, 1, 3, 60.000,  15.000, 2, '2026-09-15 11:00:00'),
(4, 1, 4, 60.000,  10.000, 1, '2026-08-01 10:00:00'),
(5, 1, 5, 80.000,  30.000, 2, '2026-09-15 11:00:00'),
(6, 1, 6, 40.000,  45.000, 1, '2026-08-01 10:00:00'),
(7, 1, 7, 90.000,  100.000, 1, '2026-08-01 10:00:00'),
(8, 1, 8, 50.000,  10.000, 1, '2026-08-01 10:00:00');

-- ------------------------------------------------------------
-- 采购单
-- ------------------------------------------------------------
-- PO1：期初采购（已完成，形成初始库存）
INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(1, 'PO20260801001', 'cr-po-0000000001', 1, 1, '2026-08-01', '2026-08-03', 'COMPLETED', 2507600.00, 2, 2, 2, '2026-08-01 09:00:00', 4, '2026-08-03 10:00:00', '电子产品期初备货采购');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(1, 1, 1, 100.000, 5200.00, 520000.00),
(2, 1, 2, 200.000, 2100.00, 420000.00),
(3, 1, 3, 80.000,  2600.00, 208000.00),
(4, 1, 4, 60.000,  280.00,  16800.00),
(5, 1, 5, 120.000, 9800.00, 1176000.00),
(6, 1, 6, 40.000,  2600.00, 104000.00),
(7, 1, 7, 90.000,  520.00,  46800.00),
(8, 1, 8, 50.000,  320.00,  16000.00);

-- PO2：补货采购（已完成）
INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(2, 'PO20261020002', 'cr-po-0000000002', 1, 1, '2026-10-20', '2026-10-22', 'COMPLETED', 470000.00, 2, 2, 2, '2026-10-20 14:00:00', 4, '2026-10-22 15:00:00', '华为手机与小米平板补货');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(9,  2, 1, 50.000, 5200.00, 260000.00),
(10, 2, 2, 100.000, 2100.00, 210000.00);

-- PO3：在途采购（已确认，未入库）
INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, remark) VALUES
(3, 'PO20261110003', 'cr-po-0000000003', 3, 1, '2026-11-10', '2026-11-16', 'CONFIRMED', 15600.00, 1, 2, 2, '2026-11-10 10:00:00', '罗技无线鼠标补货');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(11, 3, 7, 30.000, 520.00, 15600.00);

-- PO4：采购草稿
INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, status, total_amount, version, created_by, remark) VALUES
(4, 'PO20261113004', 'cr-po-0000000004', 2, 1, '2026-11-13', 'DRAFT', 32600.00, 0, 2, '笔记本与显示器补货草稿');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(12, 4, 5, 2.000,  9800.00, 19600.00),
(13, 4, 6, 5.000,  2600.00, 13000.00);

-- ------------------------------------------------------------
-- 销售单
-- ------------------------------------------------------------
-- SO1：已完成的销售出库
INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(1, 'SO20260915001', 'cr-so-0000000001', 1, 1, '2026-09-15', 'COMPLETED', 679910.00, 2, 3, 3, '2026-09-15 09:00:00', 4, '2026-09-15 11:00:00', '数码门店常规补货');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(1, 1, 1, 30.000, 5999.00,  179970.00),
(2, 1, 3, 20.000, 2999.00,  59980.00),
(3, 1, 5, 40.000, 10999.00, 439960.00);

-- SO2：已确认、待出库的销售单
INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, remark) VALUES
(2, 'SO20261112002', 'cr-so-0000000002', 2, 1, '2026-11-12', 'CONFIRMED', 59990.00, 1, 3, 3, '2026-11-12 09:00:00', '华为手机追加订单');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(4, 2, 1, 10.000, 5999.00, 59990.00);

-- SO3：销售草稿
INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, remark) VALUES
(3, 'SO20261113003', 'cr-so-0000000003', 3, 1, '2026-11-13', 'DRAFT', 6490.00, 0, 3, '无线鼠标批发草稿');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(5, 3, 7, 10.000, 649.00, 6490.00);

-- ------------------------------------------------------------
-- 库存流水（before + change = after，与最终库存自洽）
-- ------------------------------------------------------------
-- 期初采购入库（PO1）
INSERT INTO inventory_record (id, record_no, biz_type, biz_order_id, biz_order_no, biz_item_id, warehouse_id, product_id, change_quantity, before_quantity, after_quantity, operator_id, occurred_at, remark) VALUES
(1,  'IR20260803001', 'PURCHASE_IN', 1, 'PO20260801001', 1, 1, 1, 100.000, 0.000, 100.000, 4, '2026-08-03 10:00:00', '期初采购入库'),
(2,  'IR20260803002', 'PURCHASE_IN', 1, 'PO20260801001', 2, 1, 2, 200.000, 0.000, 200.000, 4, '2026-08-03 10:00:00', '期初采购入库'),
(3,  'IR20260803003', 'PURCHASE_IN', 1, 'PO20260801001', 3, 1, 3, 80.000,  0.000, 80.000,  4, '2026-08-03 10:00:00', '期初采购入库'),
(4,  'IR20260803004', 'PURCHASE_IN', 1, 'PO20260801001', 4, 1, 4, 60.000,  0.000, 60.000,  4, '2026-08-03 10:00:00', '期初采购入库'),
(5,  'IR20260803005', 'PURCHASE_IN', 1, 'PO20260801001', 5, 1, 5, 120.000, 0.000, 120.000, 4, '2026-08-03 10:00:00', '期初采购入库'),
(6,  'IR20260803006', 'PURCHASE_IN', 1, 'PO20260801001', 6, 1, 6, 40.000,  0.000, 40.000,  4, '2026-08-03 10:00:00', '期初采购入库'),
(7,  'IR20260803007', 'PURCHASE_IN', 1, 'PO20260801001', 7, 1, 7, 90.000,  0.000, 90.000,  4, '2026-08-03 10:00:00', '期初采购入库'),
(8,  'IR20260803008', 'PURCHASE_IN', 1, 'PO20260801001', 8, 1, 8, 50.000,  0.000, 50.000,  4, '2026-08-03 10:00:00', '期初采购入库'),
-- 销售出库（SO1）
(9,  'IR20260915009', 'SALES_OUT', 1, 'SO20260915001', 1, 1, 1, -30.000, 100.000, 70.000, 4, '2026-09-15 11:00:00', '销售出库'),
(10, 'IR20260915010', 'SALES_OUT', 1, 'SO20260915001', 2, 1, 3, -20.000, 80.000,  60.000, 4, '2026-09-15 11:00:00', '销售出库'),
(11, 'IR20260915011', 'SALES_OUT', 1, 'SO20260915001', 3, 1, 5, -40.000, 120.000, 80.000, 4, '2026-09-15 11:00:00', '销售出库'),
-- 补货采购入库（PO2）
(12, 'IR20261022012', 'PURCHASE_IN', 2, 'PO20261020002', 9,  1, 1, 50.000, 70.000, 120.000, 4, '2026-10-22 15:00:00', '补货采购入库'),
(13, 'IR20261022013', 'PURCHASE_IN', 2, 'PO20261020002', 10, 1, 2, 100.000, 200.000, 300.000, 4, '2026-10-22 15:00:00', '补货采购入库');
