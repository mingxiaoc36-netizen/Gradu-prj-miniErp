"""
校验 S2 统计聚合接口的口径（方案 §2.4 的 7 条 + 参数与权限边界）。

运行前启动后端（默认 8091）：
    java -jar target/warehouse-backend-1.0.0.jar --server.port=8091
    python backend/verify_analytics_api.py
"""

import json
import os
import urllib.error
import urllib.request
from datetime import date, timedelta

BASE = os.environ.get("API_BASE", "http://localhost:8091/api")
START = date(2026, 11, 4)
END = date(2026, 12, 4)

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


def login(user):
    return call("POST", "/auth/login", body={"username": user, "password": "123456"})["data"]["token"]


token = login("admin")
resp = call("GET", f"/analytics/overview?startDate={START}&endDate={END}&limit=10", token)
if resp["code"] != 200:
    print("接口调用失败：", resp)
    raise SystemExit(1)
body = resp["data"]
data = body["data"]

check("响应含 asOf / period / ruleVersion",
      bool(body["asOf"]) and body["period"]["days"] == 30 and bool(body["ruleVersion"]),
      f"asOf={body['asOf'][:19]} days={body['period']['days']} rule={body['ruleVersion']}")

# 1. 日序列闭合：Σ日销售金额 = 销售总额；Σ日采购金额 = 采购总额
daily_sales = round(sum(p["salesAmount"] for p in data["daily"]), 2)
daily_purchase = round(sum(p["purchaseAmount"] for p in data["daily"]), 2)
check("日序列销售金额合计 = 销售总额",
      abs(daily_sales - round(data["sales"]["amount"], 2)) < 0.01,
      f"{daily_sales} vs {data['sales']['amount']}")
check("日序列采购金额合计 = 采购总额",
      abs(daily_purchase - round(data["purchase"]["amount"], 2)) < 0.01,
      f"{daily_purchase} vs {data['purchase']['amount']}")

# 2. 日序列不跳日
dates = [p["date"] for p in data["daily"]]
expected = [(START + timedelta(days=i)).isoformat() for i in range(30)]
check("日序列补齐 30 天且无跳日", dates == expected,
      f"{dates[0]} ~ {dates[-1]}，共 {len(dates)} 点")

# 3. 单量闭合：日单量之和 = 销售单量
daily_count = sum(p["salesOrderCount"] for p in data["daily"])
check("日序列单量合计 = 销售单量", daily_count == data["sales"]["orderCount"],
      f"{daily_count} vs {data['sales']['orderCount']}")

# 4. 单均金额
sales = data["sales"]
expect_avg = round(sales["amount"] / sales["orderCount"], 2) if sales["orderCount"] else None
check("单均金额 = 金额 / 单量",
      (expect_avg is None and sales["avgOrderAmount"] is None)
      or abs((sales["avgOrderAmount"] or 0) - expect_avg) < 0.01,
      f"{sales['avgOrderAmount']} vs {expect_avg}")

# 5. 排行闭合：TOP 金额合计 ≤ 总额
top_sum = round(sum(i["amount"] for i in data["topProductsByAmount"]), 2)
check("商品排行金额合计 ≤ 销售总额", top_sum <= round(sales["amount"], 2) + 0.01,
      f"{top_sum} <= {sales['amount']}")

# 6. 分类占比合计 = 100%
share_sum = round(sum(i["share"] for i in data["categoryShare"]), 2)
check("分类占比合计 ≈ 100%", abs(share_sum - 100) < 0.05, f"{share_sum}%")

# 7. 数量按单位分组，不跨单位相加
units = [q["unitName"] for q in sales["quantityByUnit"]]
check("数量按单位分组且单位名齐全",
      len(units) == len(set(units)) and all(units) and len(units) > 1,
      f"{[(q['unitName'], q['quantity']) for q in sales['quantityByUnit']]}")

# 8. 参数边界
bad = call("GET", f"/analytics/overview?startDate={END}&endDate={END}", token)
check("start = end 被拒绝", bad["code"] == 400, bad.get("message"))

wide_start = END - timedelta(days=400)
bad = call("GET", f"/analytics/overview?startDate={wide_start}&endDate={END}", token)
check("跨度超过 366 天被拒绝", bad["code"] == 400, bad.get("message"))

# 9. 权限：仓库管理员无 dashboard 权限
keeper = login("keeper")
denied = call("GET", f"/analytics/overview?startDate={START}&endDate={END}", keeper)
check("无 dashboard 权限被拒绝", denied.get("code") in (403, 400),
      f"code={denied.get('code')} {denied.get('message')}")

# 10. 空区间返回空态而非报错
empty = call("GET", "/analytics/overview?startDate=2026-01-01&endDate=2026-01-31", token)
check("无数据区间返回空态",
      empty["code"] == 200 and empty["data"]["data"]["sales"]["orderCount"] == 0
      and empty["data"]["data"]["sales"]["avgOrderAmount"] is None,
      f"warnings={empty['data']['warnings']}")

print()
ok = sum(1 for _, k, _ in results if k)
print(f"共 {len(results)} 项，通过 {ok} 项，失败 {len(results) - ok} 项")
raise SystemExit(0 if ok == len(results) else 1)
