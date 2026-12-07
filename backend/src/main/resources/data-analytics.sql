-- ============================================================
-- 统计分析演示数据（方案 §11 补造规格）
-- 由 backend/tools/gen_analytics_data.py 生成，请勿手工修改
--
-- 衔接关系：本脚本接在 data.sql 之后加载，流水时间从 2026-10-28 起，
-- 与 data.sql 中截至 2026-10-22 的历史互不重叠。
-- 演示日 D=2026-12-07，30 天窗口 [2026-11-07, 2026-12-07)。
-- ============================================================

-- ------------------------------------------------------------
-- 新增商品：新品场景（观测仅 14 天，触发 DATA_INSUFFICIENT）
-- ------------------------------------------------------------
INSERT INTO product (id, product_code, barcode, product_name, category_id, specification, unit_name, purchase_price, sale_price, status, created_at) VALUES
(9, 'P009', '6941234500094', '华为 Sound Joy 便携蓝牙音箱', 14, '蓝牙 5.2 20W 户外', '台', 303.48, 349.00, 1, '2026-11-23 10:00:00');

-- ------------------------------------------------------------
-- 销售单（同一天的多商品销售合并为一张单）
-- ------------------------------------------------------------
INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(4, 'SO20261028001', 'cr-so-a0004', 2, 1, '2026-10-28', 'COMPLETED', 144967.00, 2, 3, 3, '2026-10-28 09:00:00', 4, '2026-10-28 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(6, 4, 2, 20.000, 2499.00, 49980.00),
(7, 4, 3, 6.000, 2999.00, 17994.00),
(8, 4, 5, 7.000, 10999.00, 76993.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(5, 'SO20261029002', 'cr-so-a0005', 3, 1, '2026-10-29', 'COMPLETED', 101980.00, 2, 3, 3, '2026-10-29 09:00:00', 4, '2026-10-29 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(9, 5, 1, 14.000, 5999.00, 83986.00),
(10, 5, 3, 6.000, 2999.00, 17994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(6, 'SO20261030003', 'cr-so-a0006', 1, 1, '2026-10-30', 'COMPLETED', 126973.00, 2, 3, 3, '2026-10-30 09:00:00', 4, '2026-10-30 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(11, 6, 2, 20.000, 2499.00, 49980.00),
(12, 6, 5, 7.000, 10999.00, 76993.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(7, 'SO20261031004', 'cr-so-a0007', 2, 1, '2026-10-31', 'COMPLETED', 71988.00, 2, 3, 3, '2026-10-31 09:00:00', 4, '2026-10-31 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(13, 7, 1, 12.000, 5999.00, 71988.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(8, 'SO20261101005', 'cr-so-a0008', 3, 1, '2026-11-01', 'COMPLETED', 144967.00, 2, 3, 3, '2026-11-01 09:00:00', 4, '2026-11-01 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(14, 8, 2, 20.000, 2499.00, 49980.00),
(15, 8, 3, 6.000, 2999.00, 17994.00),
(16, 8, 5, 7.000, 10999.00, 76993.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(9, 'SO20261102006', 'cr-so-a0009', 1, 1, '2026-11-02', 'COMPLETED', 71988.00, 2, 3, 3, '2026-11-02 09:00:00', 4, '2026-11-02 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(17, 9, 1, 12.000, 5999.00, 71988.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(10, 'SO20261103007', 'cr-so-a0010', 2, 1, '2026-11-03', 'COMPLETED', 126973.00, 2, 3, 3, '2026-11-03 09:00:00', 4, '2026-11-03 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(18, 10, 2, 20.000, 2499.00, 49980.00),
(19, 10, 5, 7.000, 10999.00, 76993.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(11, 'SO20261104008', 'cr-so-a0011', 3, 1, '2026-11-04', 'COMPLETED', 216955.00, 2, 3, 3, '2026-11-04 09:00:00', 4, '2026-11-04 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(20, 11, 1, 12.000, 5999.00, 71988.00),
(21, 11, 2, 20.000, 2499.00, 49980.00),
(22, 11, 3, 6.000, 2999.00, 17994.00),
(23, 11, 5, 7.000, 10999.00, 76993.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(12, 'SO20261105009', 'cr-so-a0012', 1, 1, '2026-11-05', 'COMPLETED', 144967.00, 2, 3, 3, '2026-11-05 09:00:00', 4, '2026-11-05 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(24, 12, 2, 20.000, 2499.00, 49980.00),
(25, 12, 3, 6.000, 2999.00, 17994.00),
(26, 12, 5, 7.000, 10999.00, 76993.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(13, 'SO20261106010', 'cr-so-a0013', 2, 1, '2026-11-06', 'COMPLETED', 139962.00, 2, 3, 3, '2026-11-06 09:00:00', 4, '2026-11-06 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(27, 13, 1, 12.000, 5999.00, 71988.00),
(28, 13, 2, 20.000, 2499.00, 49980.00),
(29, 13, 3, 6.000, 2999.00, 17994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(14, 'SO20261107011', 'cr-so-a0014', 3, 1, '2026-11-07', 'COMPLETED', 37485.00, 2, 3, 3, '2026-11-07 09:00:00', 4, '2026-11-07 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(30, 14, 2, 15.000, 2499.00, 37485.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(15, 'SO20261108012', 'cr-so-a0015', 1, 1, '2026-11-08', 'COMPLETED', 106776.00, 2, 3, 3, '2026-11-08 09:00:00', 4, '2026-11-08 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(31, 15, 1, 6.000, 5999.00, 35994.00),
(32, 15, 5, 6.000, 10999.00, 65994.00),
(33, 15, 8, 12.000, 399.00, 4788.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(16, 'SO20261109013', 'cr-so-a0016', 2, 1, '2026-11-09', 'COMPLETED', 50173.00, 2, 3, 3, '2026-11-09 09:00:00', 4, '2026-11-09 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(34, 16, 2, 15.000, 2499.00, 37485.00),
(35, 16, 6, 2.000, 3099.00, 6198.00),
(36, 16, 7, 10.000, 649.00, 6490.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(17, 'SO20261110014', 'cr-so-a0017', 3, 1, '2026-11-10', 'COMPLETED', 8997.00, 2, 3, 3, '2026-11-10 09:00:00', 4, '2026-11-10 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(37, 17, 3, 3.000, 2999.00, 8997.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(18, 'SO20261111015', 'cr-so-a0018', 1, 1, '2026-11-11', 'COMPLETED', 37485.00, 2, 3, 3, '2026-11-11 09:00:00', 4, '2026-11-11 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(38, 18, 2, 15.000, 2499.00, 37485.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(19, 'SO20261112016', 'cr-so-a0019', 2, 1, '2026-11-12', 'COMPLETED', 35994.00, 2, 3, 3, '2026-11-12 09:00:00', 4, '2026-11-12 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(39, 19, 1, 6.000, 5999.00, 35994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(20, 'SO20261113017', 'cr-so-a0020', 3, 1, '2026-11-13', 'COMPLETED', 42273.00, 2, 3, 3, '2026-11-13 09:00:00', 4, '2026-11-13 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(40, 20, 2, 15.000, 2499.00, 37485.00),
(41, 20, 8, 12.000, 399.00, 4788.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(21, 'SO20261114018', 'cr-so-a0021', 1, 1, '2026-11-14', 'COMPLETED', 72484.00, 2, 3, 3, '2026-11-14 09:00:00', 4, '2026-11-14 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(42, 21, 5, 6.000, 10999.00, 65994.00),
(43, 21, 7, 10.000, 649.00, 6490.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(22, 'SO20261115019', 'cr-so-a0022', 2, 1, '2026-11-15', 'COMPLETED', 37485.00, 2, 3, 3, '2026-11-15 09:00:00', 4, '2026-11-15 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(44, 22, 2, 15.000, 2499.00, 37485.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(23, 'SO20261116020', 'cr-so-a0023', 3, 1, '2026-11-16', 'COMPLETED', 35994.00, 2, 3, 3, '2026-11-16 09:00:00', 4, '2026-11-16 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(45, 23, 1, 6.000, 5999.00, 35994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(24, 'SO20261117021', 'cr-so-a0024', 1, 1, '2026-11-17', 'COMPLETED', 6198.00, 2, 3, 3, '2026-11-17 09:00:00', 4, '2026-11-17 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(46, 24, 6, 2.000, 3099.00, 6198.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(25, 'SO20261118022', 'cr-so-a0025', 2, 1, '2026-11-18', 'COMPLETED', 42273.00, 2, 3, 3, '2026-11-18 09:00:00', 4, '2026-11-18 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(47, 25, 2, 15.000, 2499.00, 37485.00),
(48, 25, 8, 12.000, 399.00, 4788.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(26, 'SO20261119023', 'cr-so-a0026', 3, 1, '2026-11-19', 'COMPLETED', 15487.00, 2, 3, 3, '2026-11-19 09:00:00', 4, '2026-11-19 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(49, 26, 3, 3.000, 2999.00, 8997.00),
(50, 26, 7, 10.000, 649.00, 6490.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(27, 'SO20261120024', 'cr-so-a0027', 1, 1, '2026-11-20', 'COMPLETED', 65994.00, 2, 3, 3, '2026-11-20 09:00:00', 4, '2026-11-20 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(51, 27, 5, 6.000, 10999.00, 65994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(28, 'SO20261121025', 'cr-so-a0028', 2, 1, '2026-11-21', 'COMPLETED', 73479.00, 2, 3, 3, '2026-11-21 09:00:00', 4, '2026-11-21 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(52, 28, 1, 6.000, 5999.00, 35994.00),
(53, 28, 2, 15.000, 2499.00, 37485.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(29, 'SO20261124026', 'cr-so-a0029', 3, 1, '2026-11-24', 'COMPLETED', 11278.00, 2, 3, 3, '2026-11-24 09:00:00', 4, '2026-11-24 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(54, 29, 7, 10.000, 649.00, 6490.00),
(55, 29, 8, 12.000, 399.00, 4788.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(30, 'SO20261125027', 'cr-so-a0030', 1, 1, '2026-11-25', 'COMPLETED', 73479.00, 2, 3, 3, '2026-11-25 09:00:00', 4, '2026-11-25 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(56, 30, 1, 6.000, 5999.00, 35994.00),
(57, 30, 2, 15.000, 2499.00, 37485.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(31, 'SO20261126028', 'cr-so-a0031', 2, 1, '2026-11-26', 'COMPLETED', 65994.00, 2, 3, 3, '2026-11-26 09:00:00', 4, '2026-11-26 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(58, 31, 5, 6.000, 10999.00, 65994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(32, 'SO20261127029', 'cr-so-a0032', 3, 1, '2026-11-27', 'COMPLETED', 6198.00, 2, 3, 3, '2026-11-27 09:00:00', 4, '2026-11-27 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(59, 32, 6, 2.000, 3099.00, 6198.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(33, 'SO20261128030', 'cr-so-a0033', 1, 1, '2026-11-28', 'COMPLETED', 9695.00, 2, 3, 3, '2026-11-28 09:00:00', 4, '2026-11-28 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(60, 33, 3, 3.000, 2999.00, 8997.00),
(61, 33, 9, 2.000, 349.00, 698.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(34, 'SO20261129031', 'cr-so-a0034', 2, 1, '2026-11-29', 'COMPLETED', 79969.00, 2, 3, 3, '2026-11-29 09:00:00', 4, '2026-11-29 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(62, 34, 1, 6.000, 5999.00, 35994.00),
(63, 34, 2, 15.000, 2499.00, 37485.00),
(64, 34, 7, 10.000, 649.00, 6490.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(35, 'SO20261130032', 'cr-so-a0035', 3, 1, '2026-11-30', 'COMPLETED', 4788.00, 2, 3, 3, '2026-11-30 09:00:00', 4, '2026-11-30 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(65, 35, 8, 12.000, 399.00, 4788.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(36, 'SO20261201033', 'cr-so-a0036', 1, 1, '2026-12-01', 'COMPLETED', 698.00, 2, 3, 3, '2026-12-01 09:00:00', 4, '2026-12-01 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(66, 36, 9, 2.000, 349.00, 698.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(37, 'SO20261202034', 'cr-so-a0037', 2, 1, '2026-12-02', 'COMPLETED', 65994.00, 2, 3, 3, '2026-12-02 09:00:00', 4, '2026-12-02 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(67, 37, 5, 6.000, 10999.00, 65994.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(38, 'SO20261203035', 'cr-so-a0038', 3, 1, '2026-12-03', 'COMPLETED', 73479.00, 2, 3, 3, '2026-12-03 09:00:00', 4, '2026-12-03 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(68, 38, 1, 6.000, 5999.00, 35994.00),
(69, 38, 2, 15.000, 2499.00, 37485.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(39, 'SO20261204036', 'cr-so-a0039', 1, 1, '2026-12-04', 'COMPLETED', 7188.00, 2, 3, 3, '2026-12-04 09:00:00', 4, '2026-12-04 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(70, 39, 7, 10.000, 649.00, 6490.00),
(71, 39, 9, 2.000, 349.00, 698.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(40, 'SO20261205037', 'cr-so-a0040', 2, 1, '2026-12-05', 'COMPLETED', 8997.00, 2, 3, 3, '2026-12-05 09:00:00', 4, '2026-12-05 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(72, 40, 3, 3.000, 2999.00, 8997.00);

INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(41, 'SO20261206038', 'cr-so-a0041', 3, 1, '2026-12-06', 'COMPLETED', 35994.00, 2, 3, 3, '2026-12-06 09:00:00', 4, '2026-12-06 15:00:00', '统计分析演示数据');

INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES
(73, 41, 1, 6.000, 5999.00, 35994.00);

-- ------------------------------------------------------------
-- 采购单：已完成（提供提前期 L 的样本）与在途（CONFIRMED）
-- ------------------------------------------------------------
INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(5, 'PO20261029001', 'cr-po-a0005', 1, 1, '2026-10-29', '2026-10-31', 'COMPLETED', 104330.40, 2, 2, 2, '2026-10-29 09:00:00', 4, '2026-10-31 09:00:00', '统计分析演示数据');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(14, 5, 1, 20.000, 5216.52, 104330.40);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(6, 'PO20261030002', 'cr-po-a0006', 3, 1, '2026-10-30', '2026-11-01', 'COMPLETED', 29642.58, 2, 2, 2, '2026-10-30 09:00:00', 4, '2026-11-01 09:00:00', '统计分析演示数据');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(15, 6, 6, 11.000, 2694.78, 29642.58);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(7, 'PO20261031003', 'cr-po-a0007', 2, 1, '2026-10-31', '2026-11-02', 'COMPLETED', 6245.28, 2, 2, 2, '2026-10-31 09:00:00', 4, '2026-11-02 09:00:00', '统计分析演示数据');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(16, 7, 8, 18.000, 346.96, 6245.28);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(8, 'PO20261101004', 'cr-po-a0008', 1, 1, '2026-11-01', '2026-11-04', 'COMPLETED', 78247.80, 2, 2, 2, '2026-11-01 09:00:00', 4, '2026-11-04 09:00:00', '统计分析演示数据');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(17, 8, 1, 15.000, 5216.52, 78247.80);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(9, 'PO20261105005', 'cr-po-a0009', 1, 1, '2026-11-05', '2026-11-09', 'COMPLETED', 78247.80, 2, 2, 2, '2026-11-05 09:00:00', 4, '2026-11-09 09:00:00', '统计分析演示数据');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(18, 9, 1, 15.000, 5216.52, 78247.80);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES
(10, 'PO20261125006', 'cr-po-a0010', 1, 1, '2026-11-25', '2026-11-27', 'COMPLETED', 3641.76, 2, 2, 2, '2026-11-25 09:00:00', 4, '2026-11-27 09:00:00', '统计分析演示数据');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(19, 10, 9, 12.000, 303.48, 3641.76);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, remark) VALUES
(11, 'PO20261118007', 'cr-po-a0011', 2, 1, '2026-11-18', '2026-12-11', 'CONFIRMED', 191287.00, 1, 2, 2, '2026-11-18 09:00:00', '统计分析演示数据（在途）');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(20, 11, 5, 20.000, 9564.35, 191287.00);

INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, remark) VALUES
(12, 'PO20261123008', 'cr-po-a0012', 2, 1, '2026-11-23', '2027-01-02', 'CONFIRMED', 17348.00, 1, 2, 2, '2026-11-23 09:00:00', '统计分析演示数据（在途）');

INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES
(21, 12, 8, 50.000, 346.96, 17348.00);

-- ------------------------------------------------------------
-- 库存流水（before + change = after，最终与 inventory 自洽）
-- ------------------------------------------------------------
INSERT INTO inventory_record (id, record_no, biz_type, biz_order_id, biz_order_no, biz_item_id, warehouse_id, product_id, change_quantity, before_quantity, after_quantity, operator_id, occurred_at, remark) VALUES
(15, 'IR20261028015', 'SALES_OUT', 4, 'SO20261028001', 6, 1, 2, -20.000, 300.000, 280.000, 4, '2026-10-28 15:00:00', '统计分析演示数据'),
(16, 'IR20261028016', 'SALES_OUT', 4, 'SO20261028001', 7, 1, 3, -6.000, 60.000, 54.000, 4, '2026-10-28 15:00:00', '统计分析演示数据'),
(17, 'IR20261028017', 'SALES_OUT', 4, 'SO20261028001', 8, 1, 5, -7.000, 80.000, 73.000, 4, '2026-10-28 15:00:00', '统计分析演示数据'),
(18, 'IR20261029018', 'SALES_OUT', 5, 'SO20261029002', 9, 1, 1, -14.000, 120.000, 106.000, 4, '2026-10-29 15:00:00', '统计分析演示数据'),
(19, 'IR20261029019', 'SALES_OUT', 5, 'SO20261029002', 10, 1, 3, -6.000, 54.000, 48.000, 4, '2026-10-29 15:00:00', '统计分析演示数据'),
(20, 'IR20261030020', 'SALES_OUT', 6, 'SO20261030003', 11, 1, 2, -20.000, 280.000, 260.000, 4, '2026-10-30 15:00:00', '统计分析演示数据'),
(21, 'IR20261030021', 'SALES_OUT', 6, 'SO20261030003', 12, 1, 5, -7.000, 73.000, 66.000, 4, '2026-10-30 15:00:00', '统计分析演示数据'),
(22, 'IR20261031022', 'PURCHASE_IN', 5, 'PO20261029001', 14, 1, 1, 20.000, 106.000, 126.000, 4, '2026-10-31 09:00:00', '统计分析演示数据'),
(23, 'IR20261031023', 'SALES_OUT', 7, 'SO20261031004', 13, 1, 1, -12.000, 126.000, 114.000, 4, '2026-10-31 15:00:00', '统计分析演示数据'),
(24, 'IR20261101024', 'PURCHASE_IN', 6, 'PO20261030002', 15, 1, 6, 11.000, 40.000, 51.000, 4, '2026-11-01 09:00:00', '统计分析演示数据'),
(25, 'IR20261101025', 'SALES_OUT', 8, 'SO20261101005', 14, 1, 2, -20.000, 260.000, 240.000, 4, '2026-11-01 15:00:00', '统计分析演示数据'),
(26, 'IR20261101026', 'SALES_OUT', 8, 'SO20261101005', 15, 1, 3, -6.000, 48.000, 42.000, 4, '2026-11-01 15:00:00', '统计分析演示数据'),
(27, 'IR20261101027', 'SALES_OUT', 8, 'SO20261101005', 16, 1, 5, -7.000, 66.000, 59.000, 4, '2026-11-01 15:00:00', '统计分析演示数据'),
(28, 'IR20261102028', 'PURCHASE_IN', 7, 'PO20261031003', 16, 1, 8, 18.000, 50.000, 68.000, 4, '2026-11-02 09:00:00', '统计分析演示数据'),
(29, 'IR20261102029', 'SALES_OUT', 9, 'SO20261102006', 17, 1, 1, -12.000, 114.000, 102.000, 4, '2026-11-02 15:00:00', '统计分析演示数据'),
(30, 'IR20261103030', 'SALES_OUT', 10, 'SO20261103007', 18, 1, 2, -20.000, 240.000, 220.000, 4, '2026-11-03 15:00:00', '统计分析演示数据'),
(31, 'IR20261103031', 'SALES_OUT', 10, 'SO20261103007', 19, 1, 5, -7.000, 59.000, 52.000, 4, '2026-11-03 15:00:00', '统计分析演示数据'),
(32, 'IR20261104032', 'PURCHASE_IN', 8, 'PO20261101004', 17, 1, 1, 15.000, 102.000, 117.000, 4, '2026-11-04 09:00:00', '统计分析演示数据'),
(33, 'IR20261104033', 'SALES_OUT', 11, 'SO20261104008', 20, 1, 1, -12.000, 117.000, 105.000, 4, '2026-11-04 15:00:00', '统计分析演示数据'),
(34, 'IR20261104034', 'SALES_OUT', 11, 'SO20261104008', 21, 1, 2, -20.000, 220.000, 200.000, 4, '2026-11-04 15:00:00', '统计分析演示数据'),
(35, 'IR20261104035', 'SALES_OUT', 11, 'SO20261104008', 22, 1, 3, -6.000, 42.000, 36.000, 4, '2026-11-04 15:00:00', '统计分析演示数据'),
(36, 'IR20261104036', 'SALES_OUT', 11, 'SO20261104008', 23, 1, 5, -7.000, 52.000, 45.000, 4, '2026-11-04 15:00:00', '统计分析演示数据'),
(37, 'IR20261105037', 'SALES_OUT', 12, 'SO20261105009', 24, 1, 2, -20.000, 200.000, 180.000, 4, '2026-11-05 15:00:00', '统计分析演示数据'),
(38, 'IR20261105038', 'SALES_OUT', 12, 'SO20261105009', 25, 1, 3, -6.000, 36.000, 30.000, 4, '2026-11-05 15:00:00', '统计分析演示数据'),
(39, 'IR20261105039', 'SALES_OUT', 12, 'SO20261105009', 26, 1, 5, -7.000, 45.000, 38.000, 4, '2026-11-05 15:00:00', '统计分析演示数据'),
(40, 'IR20261106040', 'SALES_OUT', 13, 'SO20261106010', 27, 1, 1, -12.000, 105.000, 93.000, 4, '2026-11-06 15:00:00', '统计分析演示数据'),
(41, 'IR20261106041', 'SALES_OUT', 13, 'SO20261106010', 28, 1, 2, -20.000, 180.000, 160.000, 4, '2026-11-06 15:00:00', '统计分析演示数据'),
(42, 'IR20261106042', 'SALES_OUT', 13, 'SO20261106010', 29, 1, 3, -6.000, 30.000, 24.000, 4, '2026-11-06 15:00:00', '统计分析演示数据'),
(43, 'IR20261107043', 'SALES_OUT', 14, 'SO20261107011', 30, 1, 2, -15.000, 160.000, 145.000, 4, '2026-11-07 15:00:00', '统计分析演示数据'),
(44, 'IR20261108044', 'SALES_OUT', 15, 'SO20261108012', 31, 1, 1, -6.000, 93.000, 87.000, 4, '2026-11-08 15:00:00', '统计分析演示数据'),
(45, 'IR20261108045', 'SALES_OUT', 15, 'SO20261108012', 32, 1, 5, -6.000, 38.000, 32.000, 4, '2026-11-08 15:00:00', '统计分析演示数据'),
(46, 'IR20261108046', 'SALES_OUT', 15, 'SO20261108012', 33, 1, 8, -12.000, 68.000, 56.000, 4, '2026-11-08 15:00:00', '统计分析演示数据'),
(47, 'IR20261109047', 'PURCHASE_IN', 9, 'PO20261105005', 18, 1, 1, 15.000, 87.000, 102.000, 4, '2026-11-09 09:00:00', '统计分析演示数据'),
(48, 'IR20261109048', 'SALES_OUT', 16, 'SO20261109013', 34, 1, 2, -15.000, 145.000, 130.000, 4, '2026-11-09 15:00:00', '统计分析演示数据'),
(49, 'IR20261109049', 'SALES_OUT', 16, 'SO20261109013', 35, 1, 6, -2.000, 51.000, 49.000, 4, '2026-11-09 15:00:00', '统计分析演示数据'),
(50, 'IR20261109050', 'SALES_OUT', 16, 'SO20261109013', 36, 1, 7, -10.000, 90.000, 80.000, 4, '2026-11-09 15:00:00', '统计分析演示数据'),
(51, 'IR20261110051', 'SALES_OUT', 17, 'SO20261110014', 37, 1, 3, -3.000, 24.000, 21.000, 4, '2026-11-10 15:00:00', '统计分析演示数据'),
(52, 'IR20261111052', 'SALES_OUT', 18, 'SO20261111015', 38, 1, 2, -15.000, 130.000, 115.000, 4, '2026-11-11 15:00:00', '统计分析演示数据'),
(53, 'IR20261112053', 'SALES_OUT', 19, 'SO20261112016', 39, 1, 1, -6.000, 102.000, 96.000, 4, '2026-11-12 15:00:00', '统计分析演示数据'),
(54, 'IR20261113054', 'SALES_OUT', 20, 'SO20261113017', 40, 1, 2, -15.000, 115.000, 100.000, 4, '2026-11-13 15:00:00', '统计分析演示数据'),
(55, 'IR20261113055', 'SALES_OUT', 20, 'SO20261113017', 41, 1, 8, -12.000, 56.000, 44.000, 4, '2026-11-13 15:00:00', '统计分析演示数据'),
(56, 'IR20261114056', 'SALES_OUT', 21, 'SO20261114018', 42, 1, 5, -6.000, 32.000, 26.000, 4, '2026-11-14 15:00:00', '统计分析演示数据'),
(57, 'IR20261114057', 'SALES_OUT', 21, 'SO20261114018', 43, 1, 7, -10.000, 80.000, 70.000, 4, '2026-11-14 15:00:00', '统计分析演示数据'),
(58, 'IR20261115058', 'SALES_OUT', 22, 'SO20261115019', 44, 1, 2, -15.000, 100.000, 85.000, 4, '2026-11-15 15:00:00', '统计分析演示数据'),
(59, 'IR20261116059', 'SALES_OUT', 23, 'SO20261116020', 45, 1, 1, -6.000, 96.000, 90.000, 4, '2026-11-16 15:00:00', '统计分析演示数据'),
(60, 'IR20261117060', 'SALES_OUT', 24, 'SO20261117021', 46, 1, 6, -2.000, 49.000, 47.000, 4, '2026-11-17 15:00:00', '统计分析演示数据'),
(61, 'IR20261118061', 'SALES_OUT', 25, 'SO20261118022', 47, 1, 2, -15.000, 85.000, 70.000, 4, '2026-11-18 15:00:00', '统计分析演示数据'),
(62, 'IR20261118062', 'SALES_OUT', 25, 'SO20261118022', 48, 1, 8, -12.000, 44.000, 32.000, 4, '2026-11-18 15:00:00', '统计分析演示数据'),
(63, 'IR20261119063', 'SALES_OUT', 26, 'SO20261119023', 49, 1, 3, -3.000, 21.000, 18.000, 4, '2026-11-19 15:00:00', '统计分析演示数据'),
(64, 'IR20261119064', 'SALES_OUT', 26, 'SO20261119023', 50, 1, 7, -10.000, 70.000, 60.000, 4, '2026-11-19 15:00:00', '统计分析演示数据'),
(65, 'IR20261120065', 'SALES_OUT', 27, 'SO20261120024', 51, 1, 5, -6.000, 26.000, 20.000, 4, '2026-11-20 15:00:00', '统计分析演示数据'),
(66, 'IR20261121066', 'SALES_OUT', 28, 'SO20261121025', 52, 1, 1, -6.000, 90.000, 84.000, 4, '2026-11-21 15:00:00', '统计分析演示数据'),
(67, 'IR20261121067', 'SALES_OUT', 28, 'SO20261121025', 53, 1, 2, -15.000, 70.000, 55.000, 4, '2026-11-21 15:00:00', '统计分析演示数据'),
(68, 'IR20261124068', 'SALES_OUT', 29, 'SO20261124026', 54, 1, 7, -10.000, 60.000, 50.000, 4, '2026-11-24 15:00:00', '统计分析演示数据'),
(69, 'IR20261124069', 'SALES_OUT', 29, 'SO20261124026', 55, 1, 8, -12.000, 32.000, 20.000, 4, '2026-11-24 15:00:00', '统计分析演示数据'),
(70, 'IR20261125070', 'SALES_OUT', 30, 'SO20261125027', 56, 1, 1, -6.000, 84.000, 78.000, 4, '2026-11-25 15:00:00', '统计分析演示数据'),
(71, 'IR20261125071', 'SALES_OUT', 30, 'SO20261125027', 57, 1, 2, -15.000, 55.000, 40.000, 4, '2026-11-25 15:00:00', '统计分析演示数据'),
(72, 'IR20261126072', 'SALES_OUT', 31, 'SO20261126028', 58, 1, 5, -6.000, 20.000, 14.000, 4, '2026-11-26 15:00:00', '统计分析演示数据'),
(73, 'IR20261127073', 'PURCHASE_IN', 10, 'PO20261125006', 19, 1, 9, 12.000, 0.000, 12.000, 4, '2026-11-27 09:00:00', '统计分析演示数据'),
(74, 'IR20261127074', 'SALES_OUT', 32, 'SO20261127029', 59, 1, 6, -2.000, 47.000, 45.000, 4, '2026-11-27 15:00:00', '统计分析演示数据'),
(75, 'IR20261128075', 'SALES_OUT', 33, 'SO20261128030', 60, 1, 3, -3.000, 18.000, 15.000, 4, '2026-11-28 15:00:00', '统计分析演示数据'),
(76, 'IR20261128076', 'SALES_OUT', 33, 'SO20261128030', 61, 1, 9, -2.000, 12.000, 10.000, 4, '2026-11-28 15:00:00', '统计分析演示数据'),
(77, 'IR20261129077', 'SALES_OUT', 34, 'SO20261129031', 62, 1, 1, -6.000, 78.000, 72.000, 4, '2026-11-29 15:00:00', '统计分析演示数据'),
(78, 'IR20261129078', 'SALES_OUT', 34, 'SO20261129031', 63, 1, 2, -15.000, 40.000, 25.000, 4, '2026-11-29 15:00:00', '统计分析演示数据'),
(79, 'IR20261129079', 'SALES_OUT', 34, 'SO20261129031', 64, 1, 7, -10.000, 50.000, 40.000, 4, '2026-11-29 15:00:00', '统计分析演示数据'),
(80, 'IR20261130080', 'SALES_OUT', 35, 'SO20261130032', 65, 1, 8, -12.000, 20.000, 8.000, 4, '2026-11-30 15:00:00', '统计分析演示数据'),
(81, 'IR20261201081', 'SALES_OUT', 36, 'SO20261201033', 66, 1, 9, -2.000, 10.000, 8.000, 4, '2026-12-01 15:00:00', '统计分析演示数据'),
(82, 'IR20261202082', 'SALES_OUT', 37, 'SO20261202034', 67, 1, 5, -6.000, 14.000, 8.000, 4, '2026-12-02 15:00:00', '统计分析演示数据'),
(83, 'IR20261203083', 'SALES_OUT', 38, 'SO20261203035', 68, 1, 1, -6.000, 72.000, 66.000, 4, '2026-12-03 15:00:00', '统计分析演示数据'),
(84, 'IR20261203084', 'SALES_OUT', 38, 'SO20261203035', 69, 1, 2, -15.000, 25.000, 10.000, 4, '2026-12-03 15:00:00', '统计分析演示数据'),
(85, 'IR20261204085', 'SALES_OUT', 39, 'SO20261204036', 70, 1, 7, -10.000, 40.000, 30.000, 4, '2026-12-04 15:00:00', '统计分析演示数据'),
(86, 'IR20261204086', 'SALES_OUT', 39, 'SO20261204036', 71, 1, 9, -2.000, 8.000, 6.000, 4, '2026-12-04 15:00:00', '统计分析演示数据'),
(87, 'IR20261205087', 'SALES_OUT', 40, 'SO20261205037', 72, 1, 3, -3.000, 15.000, 12.000, 4, '2026-12-05 15:00:00', '统计分析演示数据'),
(88, 'IR20261206088', 'SALES_OUT', 41, 'SO20261206038', 73, 1, 1, -6.000, 66.000, 60.000, 4, '2026-12-06 15:00:00', '统计分析演示数据');

-- ------------------------------------------------------------
-- 库存终值（12-03 时点，等于全部流水累计；data.sql 中的值是 10-22 时点）
-- ------------------------------------------------------------
UPDATE inventory SET quantity = 60.000, minimum_quantity = 20.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 1;
UPDATE inventory SET quantity = 10.000, minimum_quantity = 50.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 2;
UPDATE inventory SET quantity = 12.000, minimum_quantity = 15.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 3;
UPDATE inventory SET quantity = 60.000, minimum_quantity = 10.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 4;
UPDATE inventory SET quantity = 8.000, minimum_quantity = 30.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 5;
UPDATE inventory SET quantity = 45.000, minimum_quantity = 45.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 6;
UPDATE inventory SET quantity = 30.000, minimum_quantity = 100.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 7;
UPDATE inventory SET quantity = 8.000, minimum_quantity = 10.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 8;
UPDATE inventory SET quantity = 6.000, minimum_quantity = 2.000, version = version + 1, updated_at = '2026-12-06 15:00:00' WHERE warehouse_id = 1 AND product_id = 9;

-- 库存更新的兜底：商品 9 原不存在库存行，需要插入
INSERT INTO inventory (id, warehouse_id, product_id, quantity, minimum_quantity, version, updated_at) VALUES
(9, 1, 9, 6.000, 2.000, 1, '2026-12-06 15:00:00');

-- ------------------------------------------------------------
-- 商品建立时间：data.sql 未指定 created_at，默认取建表时刻（每次启动都是“今天”），这会让观测天数恒为 0、所有商品被判成数据不足。这里回填真实上架时间。
-- 注意：只回填已有商品的上架日，不能为了让新品通过校验而向前伪造。
-- ------------------------------------------------------------
UPDATE product SET created_at = '2026-08-04 09:00:00' WHERE id BETWEEN 1 AND 8;
UPDATE product SET created_at = '2026-11-23 10:00:00' WHERE id = 9;

-- ------------------------------------------------------------
-- 统计配置（S1 口径基座的可靠起点与规则版本）
-- ------------------------------------------------------------
DELETE FROM sys_config WHERE config_key IN ('analytics.reliable_data_start', 'analytics.rule_version');
INSERT INTO sys_config (config_key, config_value, value_type, remark) VALUES
('analytics.reliable_data_start', '2026-09-04', 'DATE', '统计分析可靠数据起点，早于此日期的流水不参与需求推断'),
('analytics.rule_version', 'v1', 'STRING', '统计规则版本号，随分析结果返回');
