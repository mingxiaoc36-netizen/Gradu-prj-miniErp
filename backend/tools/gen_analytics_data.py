#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
生成 data-analytics.sql —— 统计分析模块的演示数据（方案 §11）。

设计目标：让 S3 的六类场景在演示日（默认 2026-12-07）同时可见
  1. 正常动销   商品 1 华为手机    Q=60  S=20  U=48  d=1.6   L=3（3 个样本）
  2. 突增需求   商品 2 小米平板    Q=10  S=50  U=150 高风险
  3. 间歇需求   商品 3 Apple Watch Q=12  S=15  U=12  中风险
  4. 零销量     商品 4 小米音箱    Q=60  S=10  U=0   静态分支
  5. 低库存在途 商品 5 ThinkPad    Q=8   S=30  U=30  有效在途 20（12-08 到）
  6. 安全线等值 商品 6 戴尔显示器  Q=45  S=45  U=6   验证 Q<=S 边界
  7. 逾期在途   商品 7 罗技鼠标    Q=30  S=100 U=60  沿用现有 PO3（预计 11-16，已逾期）
  8. 覆盖期外   商品 8 H3C 路由器  Q=8   S=10  U=60  高风险 + 在途 50（12-30 到）
  9. 新品       商品 9 蓝牙音箱    created_at=11-20，观测 14 天，DATA_INSUFFICIENT

三条硬约束：
  a. 独立脚本，不覆盖 data.sql（现有 31 项契约验证依赖其种子数据）
  b. 时间全部写死绝对值，不用 NOW()，保证每次启动结果一致
  c. 主键续号，不与 data.sql 冲突

用法：
    python backend/tools/gen_analytics_data.py                 # 默认演示日 2026-12-07
    DEMO_DATE=2026-12-20 python backend/tools/gen_analytics_data.py   # 答辩前平移演示日

演示日可配置：下面的销售/采购计划按“相对演示日的天数”保持不变，
脚本统一按 SHIFT 平移所有日期，因此刷新数据不会改变六类场景的相对结构。
"""

import datetime
import os

# ---------------------------------------------------------------- 基准参数

# 计划表中的日期原本锚定在这一天；SHIFT 是演示日相对它的偏移。
PLAN_D = datetime.date(2026, 12, 4)
D = datetime.date.fromisoformat(os.environ.get("DEMO_DATE", "2026-12-07"))  # 演示日
SHIFT = D - PLAN_D
WINDOW_START = D - datetime.timedelta(days=30)       # 30 天窗口起点
RESOURCES = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "src", "main", "resources", "data-analytics.sql",
)

# 商品：id -> (名称, 售价, data.sql 中的期初库存, 目标库存, 最低库存)
PRODUCTS = {
    1: ("华为 Mate 60 Pro 智能手机", 5999.00, 120, 60, 20),
    2: ("小米平板 6 Pro", 2499.00, 300, 10, 50),
    3: ("Apple Watch Series 9 智能手表", 2999.00, 60, 12, 15),
    4: ("小米智能音箱 Pro", 349.00, 60, 60, 10),
    5: ("联想 ThinkPad X1 Carbon 2024", 10999.00, 80, 8, 30),
    6: ("戴尔 UltraSharp 27英寸 4K 显示器", 3099.00, 40, 45, 45),
    7: ("罗技 MX Master 3S 无线鼠标", 649.00, 90, 30, 100),
    8: ("华三 H3C NX54 千兆路由器", 399.00, 50, 8, 10),
    9: ("华为 Sound Joy 便携蓝牙音箱", 349.00, 0, 6, 2),
}

# 销售计划：(商品, 日期, 数量)。窗口外用于把库存从期初消耗到目标值，
# 窗口内必须凑出目标 U —— 这是 S3 所有指标的输入，不能随手写。
SALES_PLAN = [
    # 商品 1：窗口外 62，窗口内 48 = 110；120 + 采购 50 - 110 = 60
    (1, "2026-10-26", 14), (1, "2026-10-28", 12), (1, "2026-10-30", 12),
    (1, "2026-11-01", 12), (1, "2026-11-03", 12),
    (1, "2026-11-05", 6), (1, "2026-11-09", 6), (1, "2026-11-13", 6),
    (1, "2026-11-18", 6), (1, "2026-11-22", 6), (1, "2026-11-26", 6),
    (1, "2026-11-30", 6), (1, "2026-12-03", 6),
    # 商品 2：窗口外 140 + 窗口内 150 = 290；300 - 290 = 10
    (2, "2026-10-25", 20), (2, "2026-10-27", 20), (2, "2026-10-29", 20),
    (2, "2026-10-31", 20), (2, "2026-11-01", 20), (2, "2026-11-02", 20),
    (2, "2026-11-03", 20),
    (2, "2026-11-04", 15), (2, "2026-11-06", 15), (2, "2026-11-08", 15),
    (2, "2026-11-10", 15), (2, "2026-11-12", 15), (2, "2026-11-15", 15),
    (2, "2026-11-18", 15), (2, "2026-11-22", 15), (2, "2026-11-26", 15),
    (2, "2026-11-30", 15),
    # 商品 3：窗口外 36 + 窗口内 12 = 48；60 - 48 = 12
    (3, "2026-10-26", 6), (3, "2026-10-29", 6), (3, "2026-11-01", 6),
    (3, "2026-11-02", 6), (3, "2026-11-03", 6), (3, "2026-10-25", 6),
    (3, "2026-11-07", 3), (3, "2026-11-16", 3), (3, "2026-11-25", 3),
    (3, "2026-12-02", 3),
    # 商品 5：窗口外 42 + 窗口内 30 = 72；80 - 72 = 8
    (5, "2026-10-25", 7), (5, "2026-10-27", 7), (5, "2026-10-29", 7),
    (5, "2026-10-31", 7), (5, "2026-11-01", 7), (5, "2026-11-02", 7),
    (5, "2026-11-05", 6), (5, "2026-11-11", 6), (5, "2026-11-17", 6),
    (5, "2026-11-23", 6), (5, "2026-11-29", 6),
    # 商品 6：窗口内 6；40 + 11 - 6 = 45（采购提供 L=2 的样本）
    (6, "2026-11-06", 2), (6, "2026-11-14", 2), (6, "2026-11-24", 2),
    # 商品 7：窗口内 60；90 - 60 = 30
    (7, "2026-11-06", 10), (7, "2026-11-11", 10), (7, "2026-11-16", 10),
    (7, "2026-11-21", 10), (7, "2026-11-26", 10), (7, "2026-12-01", 10),
    # 商品 8：窗口内 60；50 + 18 - 60 = 8
    (8, "2026-11-05", 12), (8, "2026-11-10", 12), (8, "2026-11-15", 12),
    (8, "2026-11-21", 12), (8, "2026-11-27", 12),
    # 商品 9：新品，观测仅 14 天，3 笔共 6 件
    (9, "2026-11-25", 2), (9, "2026-11-28", 2), (9, "2026-12-01", 2),
]

# 已完成采购：(商品, 下单日, 确认后第几天完成, 数量)。用于提前期 L 的样本。
PURCHASE_DONE = [
    (1, "2026-10-26", 2, 20),
    (1, "2026-10-29", 3, 15),
    (1, "2026-11-02", 4, 15),
    (6, "2026-10-27", 2, 11),
    (8, "2026-10-28", 2, 18),
    (9, "2026-11-22", 2, 12),
]

# 在途采购（CONFIRMED，未入库）：(商品, 确认日, 预计到货, 数量)
PURCHASE_OPEN = [
    (5, "2026-11-15", "2026-12-08", 20),   # 有效在途：r=5 <= H=12
    (8, "2026-11-20", "2026-12-30", 50),   # 覆盖期外：r=27 > H=9
]

# ---------------------------------------------------------------- 生成逻辑


def d(s):
    """计划表中的绝对日期 + 演示日偏移。"""
    return datetime.datetime.strptime(s, "%Y-%m-%d").date() + SHIFT


def ds(s):
    """把计划表中的日期字符串按演示日偏移后转回字符串，供 SQL 字面量使用。"""
    return d(s).isoformat()


# 每个商品的事件流：采购入库在前（09:00），销售出库在后（15:00）
events = {pid: [] for pid in PRODUCTS}
for pid, day, qty in SALES_PLAN:
    events[pid].append({"date": d(day), "type": "S", "qty": qty})

for pid, day, lead, qty in PURCHASE_DONE:
    done = d(day) + datetime.timedelta(days=lead)
    events[pid].append({"date": done, "type": "P", "qty": qty})

for pid in events:
    events[pid].sort(key=lambda e: (e["date"], 0 if e["type"] == "P" else 1))

# 按商品递推库存，生成流水；(before + change = after) 由构造保证
stock = {pid: PRODUCTS[pid][2] for pid in PRODUCTS}
records = []          # (商品, 类型, 日期, 变动, before, after)
for pid in sorted(PRODUCTS):
    for e in events[pid]:
        before = stock[pid]
        delta = e["qty"] if e["type"] == "P" else -e["qty"]
        after = before + delta
        if after < 0:
            raise SystemExit(f"商品 {pid} 在 {e['date']} 库存为负：{before}{delta}")
        stock[pid] = after
        records.append((pid, e["type"], e["date"], delta, before, after))

# 校验最终库存等于设计目标
for pid, (name, _, _, target, _) in PRODUCTS.items():
    if stock[pid] != target:
        raise SystemExit(f"商品 {pid} 最终库存 {stock[pid]} != 目标 {target}")

# ---------------------------------------------------------------- 组装单据

# 销售单：同一天的销售合并为一张单（更接近真实业务）
sales_by_day = {}
for pid, typ, day, delta, before, after in records:
    if typ == "S":
        sales_by_day.setdefault(day, []).append((pid, -delta))

rank = 0
sales_orders = []      # (id, no, day, amount, items[(item_id, pid, qty, price, line)])
sale_item_id = 6       # data.sql 已用到 5
record_rows = {}       # 流水按单据归集

for day in sorted(sales_by_day):
    rank += 1
    oid = 3 + rank
    ono = f"SO{day.strftime('%Y%m%d')}{rank:03d}"
    items = []
    amount = 0.0
    for pid, qty in sorted(sales_by_day[day]):
        price = PRODUCTS[pid][1]
        line = round(qty * price, 2)
        amount = round(amount + line, 2)
        items.append((sale_item_id, pid, qty, price, line))
        sale_item_id += 1
    sales_orders.append((oid, ono, day, amount, items))

# 采购单：完成单与在途单分开编号，续 data.sql 的 4 张
purchase_orders = []   # (id, no, supplier, day, expected, status, amount, items, confirmed_at, completed_at)
po_item_id = 14
SUPPLIERS = {1: 1, 2: 3, 3: 1, 4: 2, 5: 2, 6: 3, 7: 3, 8: 2, 9: 1}   # 商品 -> 供应商

purchase_done_sorted = sorted(PURCHASE_DONE, key=lambda x: x[1])
done_rank = 0
for pid, day, lead, qty in purchase_done_sorted:
    done_rank += 1
    oid = 4 + done_rank
    dayd = d(day)
    doned = dayd + datetime.timedelta(days=lead)
    ono = f"PO{dayd.strftime('%Y%m%d')}{done_rank:03d}"
    price = round(PRODUCTS[pid][1] / 1.15, 2)    # 采购价约为售价的 1/1.15，保留两位
    line = round(qty * price, 2)
    purchase_orders.append({
        "id": oid, "no": ono, "supplier": SUPPLIERS[pid], "day": dayd,
        "expected": doned, "status": "COMPLETED", "amount": line,
        "items": [(po_item_id, pid, qty, price, line)],
        "confirmed": f"{dayd} 09:00:00", "completed": f"{doned} 09:00:00",
    })
    po_item_id += 1

open_rank = 0
for pid, day, expected, qty in PURCHASE_OPEN:
    open_rank += 1
    oid = 4 + len(PURCHASE_DONE) + open_rank
    dayd = d(day)
    ono = f"PO{dayd.strftime('%Y%m%d')}{done_rank + open_rank:03d}"
    price = round(PRODUCTS[pid][1] / 1.15, 2)
    line = round(qty * price, 2)
    purchase_orders.append({
        "id": oid, "no": ono, "supplier": SUPPLIERS[pid], "day": dayd,
        "expected": d(expected), "status": "CONFIRMED", "amount": line,
        "items": [(po_item_id, pid, qty, price, line)],
        "confirmed": f"{dayd} 09:00:00", "completed": None,
    })
    po_item_id += 1

# ---------------------------------------------------------------- 输出 SQL

L = []
w = L.append
w("-- ============================================================")
w("-- 统计分析演示数据（方案 §11 补造规格）")
w("-- 由 backend/tools/gen_analytics_data.py 生成，请勿手工修改")
w("--")
w(f"-- 衔接关系：本脚本接在 data.sql 之后加载，流水时间从 {ds('2026-10-25')} 起，")
w("-- 与 data.sql 中截至 2026-10-22 的历史互不重叠。")
w(f"-- 演示日 D={D}，30 天窗口 [{WINDOW_START}, {D})。")
w("-- ============================================================")
w("")
w("-- ------------------------------------------------------------")
w("-- 新增商品：新品场景（观测仅 14 天，触发 DATA_INSUFFICIENT）")
w("-- ------------------------------------------------------------")
w("INSERT INTO product (id, product_code, barcode, product_name, category_id, specification, unit_name, purchase_price, sale_price, status, created_at) VALUES")
w(f"(9, 'P009', '6941234500094', '华为 Sound Joy 便携蓝牙音箱', 14, '蓝牙 5.2 20W 户外', '台', 303.48, 349.00, 1, '{ds('2026-11-20')} 10:00:00');")
w("")
w("-- ------------------------------------------------------------")
w("-- 销售单（同一天的多商品销售合并为一张单）")
w("-- ------------------------------------------------------------")
for oid, ono, day, amount, items in sales_orders:
    w("INSERT INTO sales_order (id, order_no, client_request_id, customer_id, warehouse_id, order_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES")
    w(f"({oid}, '{ono}', 'cr-so-a{oid:04d}', {1 + oid % 3}, 1, '{day}', 'COMPLETED', {amount:.2f}, 2, 3, 3, '{day} 09:00:00', 4, '{day} 15:00:00', '统计分析演示数据');")
    w("")
    w("INSERT INTO sales_order_item (id, sales_order_id, product_id, quantity, unit_price, line_amount) VALUES")
    rows = []
    for item_id, pid, qty, price, line in items:
        rows.append(f"({item_id}, {oid}, {pid}, {qty:.3f}, {price:.2f}, {line:.2f})")
    w(",\n".join(rows) + ";")
    w("")

w("-- ------------------------------------------------------------")
w("-- 采购单：已完成（提供提前期 L 的样本）与在途（CONFIRMED）")
w("-- ------------------------------------------------------------")
for po in purchase_orders:
    if po["status"] == "COMPLETED":
        w("INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, completed_by, completed_at, remark) VALUES")
        w(f"({po['id']}, '{po['no']}', 'cr-po-a{po['id']:04d}', {po['supplier']}, 1, '{po['day']}', '{po['expected']}', 'COMPLETED', {po['amount']:.2f}, 2, 2, 2, '{po['confirmed']}', 4, '{po['completed']}', '统计分析演示数据');")
    else:
        w("INSERT INTO purchase_order (id, order_no, client_request_id, supplier_id, warehouse_id, order_date, expected_arrival_date, status, total_amount, version, created_by, confirmed_by, confirmed_at, remark) VALUES")
        w(f"({po['id']}, '{po['no']}', 'cr-po-a{po['id']:04d}', {po['supplier']}, 1, '{po['day']}', '{po['expected']}', 'CONFIRMED', {po['amount']:.2f}, 1, 2, 2, '{po['confirmed']}', '统计分析演示数据（在途）');")
    w("")
    w("INSERT INTO purchase_order_item (id, purchase_order_id, product_id, quantity, unit_price, line_amount) VALUES")
    rows = [f"({i}, {po['id']}, {pid}, {qty:.3f}, {price:.2f}, {line:.2f})"
            for i, pid, qty, price, line in po["items"]]
    w(",\n".join(rows) + ";")
    w("")

w("-- ------------------------------------------------------------")
w("-- 库存流水（before + change = after，最终与 inventory 自洽）")
w("-- ------------------------------------------------------------")
w("INSERT INTO inventory_record (id, record_no, biz_type, biz_order_id, biz_order_no, biz_item_id, warehouse_id, product_id, change_quantity, before_quantity, after_quantity, operator_id, occurred_at, remark) VALUES")

# 把流水按单据顺序排列：先采购入库（09:00），后销售出库（15:00），同刻按 id
flow = []
for po in purchase_orders:
    if po["status"] != "COMPLETED":
        continue
    item_id, pid, qty, _, _ = po["items"][0]
    flow.append((po["completed"], "PURCHASE_IN", po["id"], po["no"], item_id, pid, qty))

for oid, ono, day, amount, items in sales_orders:
    for item_id, pid, qty, price, line in items:
        flow.append((f"{day} 15:00:00", "SALES_OUT", oid, ono, item_id, pid, -qty))

flow.sort(key=lambda x: (x[0], 0 if x[1] == "PURCHASE_IN" else 1, x[4]))

# 用流水时刻重算 before/after，保证同一天多笔的递推顺序正确
balance = {pid: PRODUCTS[pid][2] for pid in PRODUCTS}
# 先把设计期初调整为"补造开始时"的期初：即逆向扣除所有已排好的净变化
net = {}
for _, typ, _, _, _, pid, qty in flow:
    net[pid] = net.get(pid, 0) + qty
for pid in PRODUCTS:
    balance[pid] = PRODUCTS[pid][3] - net.get(pid, 0)   # 目标库存 - 净变化 = 起点

rid = 14
lines = []
for ts, typ, oid, ono, item_id, pid, qty in flow:
    before = balance[pid]
    after = before + qty
    balance[pid] = after
    rid += 1
    record_no = f"IR{ts[0:10].replace('-', '')}{rid:03d}"
    lines.append(
        f"({rid}, '{record_no}', '{typ}', {oid}, '{ono}', {item_id}, 1, {pid}, "
        f"{qty:.3f}, {before:.3f}, {after:.3f}, 4, '{ts}', '统计分析演示数据')"
    )
w(",\n".join(lines) + ";")
w("")

w("-- ------------------------------------------------------------")
w("-- 库存终值（12-03 时点，等于全部流水累计；data.sql 中的值是 10-22 时点）")
w("-- ------------------------------------------------------------")
updates = []
for pid in sorted(PRODUCTS):
    q = PRODUCTS[pid][3]
    s = PRODUCTS[pid][4]
    updates.append(f"UPDATE inventory SET quantity = {q:.3f}, minimum_quantity = {s:.3f}, "
                   f"version = version + 1, updated_at = '{ds('2026-12-03')} 15:00:00' "
                   f"WHERE warehouse_id = 1 AND product_id = {pid}")
w(";\n".join(updates) + ";")
w("")
w("-- 库存更新的兜底：商品 9 原不存在库存行，需要插入")
w("INSERT INTO inventory (id, warehouse_id, product_id, quantity, minimum_quantity, version, updated_at) VALUES")
w(f"(9, 1, 9, 6.000, 2.000, 1, '{ds('2026-12-03')} 15:00:00');")
w("")
w("-- ------------------------------------------------------------")
w("-- 商品建立时间：data.sql 未指定 created_at，默认取建表时刻（每次启动都是"
  "“今天”），这会让观测天数恒为 0、所有商品被判成数据不足。这里回填真实上架时间。")
w("-- 注意：只回填已有商品的上架日，不能为了让新品通过校验而向前伪造。")
w("-- ------------------------------------------------------------")
w(f"UPDATE product SET created_at = '{ds('2026-08-01')} 09:00:00' WHERE id BETWEEN 1 AND 8;")
w(f"UPDATE product SET created_at = '{ds('2026-11-20')} 10:00:00' WHERE id = 9;")
w("")
w("-- ------------------------------------------------------------")
w("-- 统计配置（S1 口径基座的可靠起点与规则版本）")
w("-- ------------------------------------------------------------")
w("DELETE FROM sys_config WHERE config_key IN ('analytics.reliable_data_start', 'analytics.rule_version');")
w("INSERT INTO sys_config (config_key, config_value, value_type, remark) VALUES")
w(f"('analytics.reliable_data_start', '{ds('2026-09-01')}', 'DATE', '统计分析可靠数据起点，早于此日期的流水不参与需求推断'),")
w("('analytics.rule_version', 'v1', 'STRING', '统计规则版本号，随分析结果返回');")
w("")

with open(RESOURCES, "w", encoding="utf-8", newline="\n") as f:
    f.write("\n".join(L))

# ---------------------------------------------------------------- 自检摘要

print(f"已生成 {RESOURCES}")
print(f"销售单 {len(sales_orders)} 张，采购单 {len(purchase_orders)} 张（其中在途 2 张）")
print(f"流水 {len(lines)} 条")
print()
print(f"{'商品':<4}{'名称':<34}{'Q':>6}{'S':>6}{'30天U':>8}{'d':>7}")
for pid in sorted(PRODUCTS):
    # 注意：flow 里已是平移后的实际日期，必须原样解析，不能再走 d() 二次平移
    u = sum(-(x[6]) for x in flow if x[5] == pid and x[1] == "SALES_OUT"
            and WINDOW_START <= datetime.date.fromisoformat(x[0][:10]) < D)
    name = PRODUCTS[pid][0][:30]
    print(f"{pid:<4}{name:<34}{PRODUCTS[pid][3]:>6}{PRODUCTS[pid][4]:>6}{u:>8}{u / 30:>7.2f}")
