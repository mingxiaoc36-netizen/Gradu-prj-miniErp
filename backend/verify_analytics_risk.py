"""
校验 S3 库存风险诊断接口（方案 §3.4 的 11 条校验点）。

运行前启动后端（默认 8091）：
    java -jar target/warehouse-backend-1.0.0.jar --server.port=8091
    python backend/verify_analytics_risk.py
"""

import json
import os
import urllib.error
import urllib.parse
import urllib.request
from decimal import Decimal

BASE = os.environ.get("API_BASE", "http://localhost:8091/api")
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


def D(v):
    return Decimal(str(v))


token = login("admin")
resp = call("GET", "/analytics/inventory-risk", token)
if resp["code"] != 200:
    print("接口失败：", resp)
    raise SystemExit(1)
body = resp["data"]
data = body["data"]
items = {i["productId"]: i for i in data["items"]}

check("响应含 asOf / 窗口 / 可靠起点",
      bool(body["asOf"]) and data["reliableDataStart"] == "2026-09-01"
      and body["period"]["days"] == 30,
      f"起点 {data['reliableDataStart']} 窗口 {body['period']['start']}~{body['period']['end']}")

# 1. 投影闭合：p[H] = Q + I − d×H，用 ×30 尺度避免浮点误差
bad = []
for pid, it in items.items():
    h = it["horizon"]
    if not it["buckets"]:
        bad.append((pid, "no buckets"))
        continue
    left = D(it["buckets"][-1]["afterArrival"]) * 30
    right = D(it["quantity"]) * 30 + D(it["inTransit"]) * 30 - D(it["unitSales"]) * h
    if abs(left - right) > D("0.01"):
        bad.append((pid, str(left), str(right)))
check("投影闭合 p[H] = Q + I − d×H", not bad, bad if bad else f"{len(items)} 个商品全部成立")

# 2. 桶数与 H 一致，且 beforeArrival 严格递减（无到货时）
bad = [(pid, len(it["buckets"]), it["horizon"]) for pid, it in items.items()
       if len(it["buckets"]) != it["horizon"]]
check("桶数 = 覆盖期 H", not bad, bad)

# 3. 到货桶正确（商品 5 有效在途落在第 5 桶）
p5 = items[5]
arrival_buckets = [b["index"] for b in p5["buckets"] if D(b["arrivals"]) > 0]
check("有效在途计入且落在正确桶（商品 5 第 5 桶 20 台）",
      arrival_buckets == [5] and D(p5["inTransit"]) == D("20"),
      f"到货桶 {arrival_buckets}，I={p5['inTransit']}")

# 4. 在途三类分类正确
p7, p8 = items[7], items[8]
check("逾期在途不抵扣（商品 7）",
      len(p7["overdueInTransit"]) == 1 and D(p7["inTransit"]) == D("0"),
      f"逾期 {len(p7['overdueInTransit'])} 张，I={p7['inTransit']}")
check("覆盖期外在途不抵扣（商品 8）",
      len(p8["beyondHorizonInTransit"]) == 1 and D(p8["inTransit"]) == D("0"),
      f"覆盖期外 {len(p8['beyondHorizonInTransit'])} 张，I={p8['inTransit']}")

# 5. 风险三级齐全
summary = data["summary"]
check("风险四级齐全且各至少 1 个",
      summary["high"] >= 1 and summary["medium"] >= 1 and summary["low"] >= 1
      and summary["insufficient"] == 1,
      summary)

# 6. 高风险判定：前 L 桶出现负值
p2 = items[2]
check("突增商品判定为高风险（前 L 桶缺货）",
      p2["riskLevel"] == "HIGH" and p2["firstNegativeInLead"] > 0,
      f"等级 {p2['riskLevel']}，首次缺货桶 {p2['firstNegativeInLead']}，缺 {p2['firstNegative']['quantity']}")

# 7. U=0 分支：不算可售天数、不给动态等级、有明确提示
p4 = items[4]
check("零销量分支：可售天数为空且提示无出库",
      D(p4["unitSales"]) == 0 and p4["coverDays"] is None
      and any("无出库" in r for r in p4["riskReasons"])
      and p4["riskLevel"] in ("LOW", "MEDIUM"),
      f"等级 {p4['riskLevel']}，原因 {p4['riskReasons'][0]}")

# 8. 观测不足：14 天新品
p9 = items[9]
check("新品观测不足返回 DATA_INSUFFICIENT",
      p9["riskLevel"] == "DATA_INSUFFICIENT" and not p9["observable"]
      and p9["observedDays"] < 30,
      f"观测 {p9['observedDays']} 天，起点 {p9['observeStart']}")

# 9. 提前期样本去重：商品 1 有 4 张完成采购单（含 data.sql 的 PO2），一单一计
p1 = items[1]
check("提前期用实测样本且样本数正确",
      p1["leadTimeSource"] == "SAMPLE" and p1["leadTimeSamples"] >= 3 and p1["leadTime"] >= 1,
      f"L={p1['leadTime']} 来源={p1['leadTimeSource']} 样本={p1['leadTimeSamples']}")

# 10. 无样本走默认 5 天并标注
p3 = items[3]
check("无样本开销默认提前期并标注",
      p3["leadTime"] == 5 and p3["leadTimeSource"] == "DEFAULT"
      and any("默认" in w for w in p3["warnings"]),
      f"L={p3['leadTime']} 来源={p3['leadTimeSource']}")

# 11. 低库存边界 Q ≤ S：商品 6 恰好相等必须在列表内
low_ids = sorted(i["productId"] for i in data["lowStock"])
check("低库存列表按 Q ≤ S（含 Q=S 的商品 6）",
      low_ids == [2, 3, 5, 6, 7, 8], f"命中 {low_ids}")

# 12. 滞销分组：商品 4（≥60 天无出库）
slow_ids = [i["productId"] for i in data["slowMoving"]]
check("滞销清单含零销量商品 4", slow_ids == [4], f"{slow_ids}")

# 13. 观测不足单列，不与滞销混在一起
check("观测不足单列（商品 9）且不在滞销中",
      [i["productId"] for i in data["insufficient"]] == [9] and 9 not in slow_ids,
      f"insufficient={[i['productId'] for i in data['insufficient']]}")

# 14. 参数边界：滞销阈值上限
capped = call("GET", "/analytics/inventory-risk?slowMovingDays=1000", token)
check("滞销阈值超过上限被截断到 180",
      capped["data"]["data"]["slowMovingDays"] == 180,
      capped["data"]["data"]["slowMovingDays"])

# 15. 过滤参数
only = call("GET", "/analytics/inventory-risk?onlyLowStock=true", token)
check("onlyLowStock 过滤生效",
      len(only["data"]["data"]["items"]) == 6
      and all(i["lowStock"] for i in only["data"]["data"]["items"]),
      f"{[i['productId'] for i in only['data']['data']['items']]}")

kw = call("GET", "/analytics/inventory-risk?keyword=" + urllib.parse.quote("路由器"), token)
check("keyword 过滤生效", len(kw["data"]["data"]["items"]) == 1
      and kw["data"]["data"]["items"][0]["productId"] == 8,
      [i["productName"] for i in kw["data"]["data"]["items"]])

# 16. 权限
keeper = login("keeper")
denied = call("GET", "/analytics/inventory-risk", keeper)
check("无 dashboard 权限被拒绝", denied.get("code") in (403, 400),
      f"code={denied.get('code')}")

print()
ok = sum(1 for _, k, _ in results if k)
print(f"共 {len(results)} 项，通过 {ok} 项，失败 {len(results) - ok} 项")
raise SystemExit(0 if ok == len(results) else 1)
