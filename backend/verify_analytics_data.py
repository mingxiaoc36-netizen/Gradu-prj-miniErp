"""
校验补造的统计分析演示数据是否满足方案 §11.4 的断言。

只依赖现有接口（库存、流水、单据），在统计服务尚未实现前先把数据底座锁死。
运行前需启动后端（默认 8091 端口）：
    java -jar target/warehouse-backend-1.0.0.jar --server.port=8091
    python backend/verify_analytics_data.py
"""

import json
import os
import urllib.error
import urllib.request
from datetime import date, datetime

BASE = os.environ.get("API_BASE", "http://localhost:8091/api")
D = date(2026, 12, 4)
WINDOW_START = date(2026, 11, 4)

results = []


def call(method, path, token=None, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(BASE + path, method=method, data=data)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req) as r:
            return json.loads(r.read().decode())
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return json.loads(raw)
        except Exception:
            return {"code": e.code, "message": raw}


def check(name, ok, detail=""):
    results.append((name, ok, detail))
    print(("PASS  " if ok else "FAIL  ") + name + ("   -> " + str(detail) if detail else ""))


login = call("POST", "/auth/login", body={"username": "admin", "password": "123456"})
token = login["data"]["token"]

# ---------------------------------------------------------------- 取数

inv = call("GET", "/inventory/page?pageNum=1&pageSize=50", token)["data"]["records"]
stock = {r["productId"]: float(r["quantity"]) for r in inv}
minimum = {r["productId"]: float(r["minimumQuantity"]) for r in inv}
name = {r["productId"]: r.get("productName", "") for r in inv}

rec = call("GET", "/inventory/record/page?pageNum=1&pageSize=500", token)["data"]["records"]
print(f"库存行 {len(stock)} 个，流水 {len(rec)} 条\n")

# ---------------------------------------------------------------- 断言 9：库存 = 流水累计

sum_change = {}
for r in rec:
    pid = r["productId"]
    sum_change[pid] = sum_change.get(pid, 0.0) + float(r["changeQuantity"])

bad = [(pid, round(stock.get(pid, 0), 3), round(sum_change.get(pid, 0), 3))
       for pid in sorted(set(stock) | set(sum_change))
       if abs(stock.get(pid, 0) - sum_change.get(pid, 0)) > 1e-6]
check("库存 = Σ流水变动（全部商品）", not bad, bad if bad else f"{len(stock)} 个商品全部一致")

# ---------------------------------------------------------------- 断言：before + change = after

broken = [r["recordNo"] for r in rec
          if abs(float(r["beforeQuantity"]) + float(r["changeQuantity"]) - float(r["afterQuantity"])) > 1e-6]
check("每条流水 before + change = after", not broken, broken[:5] if broken else f"{len(rec)} 条全部成立")

# ---------------------------------------------------------------- 计算 30 天窗口 U

u = {}
for r in rec:
    if r["bizType"] != "SALES_OUT":
        continue
    ts = date.fromisoformat(r["occurredAt"][:10])
    if WINDOW_START <= ts < D:
        u[r["productId"]] = u.get(r["productId"], 0.0) + abs(float(r["changeQuantity"]))

EXPECT_U = {1: 48, 2: 150, 3: 12, 4: 0, 5: 30, 6: 6, 7: 60, 8: 60, 9: 6}
mismatch = [(pid, EXPECT_U[pid], u.get(pid, 0)) for pid in EXPECT_U if abs(EXPECT_U[pid] - u.get(pid, 0)) > 1e-6]
check("30 天窗口销量 U 与设计值一致", not mismatch, mismatch if mismatch else "9 个商品全部吻合")

print()
print(f"{'ID':<4}{'商品':<32}{'Q':>7}{'S':>7}{'U':>6}{'d':>7}  场景")
SCENES = {
    1: "正常动销 / 低风险",
    2: "突增需求 / 高风险",
    3: "间歇需求 / 中风险",
    4: "零销量 / 静态分支",
    5: "低库存 + 有效在途",
    6: "Q=S 边界",
    7: "逾期在途",
    8: "覆盖期外 + 高风险",
    9: "新品 / 数据不足",
}
for pid in sorted(stock):
    print(f"{pid:<4}{name.get(pid, '')[:28]:<32}{stock[pid]:>7.1f}{minimum[pid]:>7.1f}"
          f"{u.get(pid, 0):>6.0f}{u.get(pid, 0) / 30:>7.2f}  {SCENES.get(pid, '')}")

print()

# ---------------------------------------------------------------- 断言 1~4、6

active = [pid for pid in u if u[pid] > 0]
check("断言1：窗口内至少 4 个商品 U > 0", len(active) >= 4, f"{len(active)} 个：{sorted(active)}")

zero = [pid for pid in stock if u.get(pid, 0) == 0 and stock[pid] > minimum[pid]]
check("断言2：至少 1 个 U=0 且 Q>S（商品 4）", 4 in zero, zero)

eq = [pid for pid in stock if abs(stock[pid] - minimum[pid]) < 1e-6]
check("断言3：至少 1 个 Q=S（验证 ≤ 边界，商品 6）", 6 in eq, eq)

low = sorted(pid for pid in stock if stock[pid] <= minimum[pid])
check("低库存列表按 Q ≤ S 口径", low == [2, 3, 5, 6, 7, 8], f"命中 {low}")

# ---------------------------------------------------------------- 断言 6：在途三类

po = call("GET", "/purchase/page?pageNum=1&pageSize=100", token)["data"]["records"]
confirmed = [p for p in po if p["status"] == "CONFIRMED"]
arrivals = sorted(p["expectedArrivalDate"] for p in confirmed)
check("断言6：在途三类齐全（逾期 / 有效 / 覆盖期外）",
      len(confirmed) >= 3 and arrivals[0] < "2026-12-04" and arrivals[-1] > "2026-12-20",
      f"{len(confirmed)} 张，到货日 {arrivals}")

# ---------------------------------------------------------------- 断言 10：表头金额 = 明细之和

checked = 0
bad_amount = []
for order in call("GET", "/sales/page?pageNum=1&pageSize=100", token)["data"]["records"]:
    detail = call("GET", f"/sales/{order['id']}", token)["data"]
    items = detail.get("items") or []
    if not items:
        continue
    total = round(sum(float(i["lineAmount"]) for i in items), 2)
    if abs(total - float(order["totalAmount"])) > 0.005:
        bad_amount.append((order["orderNo"], float(order["totalAmount"]), total))
    checked += 1
check("断言10：销售单表头金额 = Σ明细", not bad_amount,
      bad_amount[:3] if bad_amount else f"{checked} 张单全部一致")

checked = 0
bad_amount = []
for order in call("GET", "/purchase/page?pageNum=1&pageSize=100", token)["data"]["records"]:
    detail = call("GET", f"/purchase/{order['id']}", token)["data"]
    items = detail.get("items") or []
    if not items:
        continue
    total = round(sum(float(i["lineAmount"]) for i in items), 2)
    if abs(total - float(order["totalAmount"])) > 0.005:
        bad_amount.append((order["orderNo"], float(order["totalAmount"]), total))
    checked += 1
check("断言10：采购单表头金额 = Σ明细", not bad_amount,
      bad_amount[:3] if bad_amount else f"{checked} 张单全部一致")

# ---------------------------------------------------------------- 汇总

print()
ok = sum(1 for _, k, _ in results if k)
print(f"共 {len(results)} 项，通过 {ok} 项，失败 {len(results) - ok} 项")
raise SystemExit(0 if ok == len(results) else 1)
