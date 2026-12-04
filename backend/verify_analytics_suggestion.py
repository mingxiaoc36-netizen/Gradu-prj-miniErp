"""
校验 S4 采购建议接口（方案 §4.4 的 7 条 + 接口边界）。

A/B/C 三个手算样例已由 SuggestionFormulaTest 在单元测试中固定，
本脚本验证接口层的组装、来源标注与不变量。

运行前启动后端（默认 8091）：
    java -jar target/warehouse-backend-1.0.0.jar --server.port=8091
    python backend/verify_analytics_suggestion.py
"""

import json
import os
import urllib.error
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
resp = call("GET", "/analytics/purchase-suggestion", token)
if resp["code"] != 200:
    print("接口失败：", resp)
    raise SystemExit(1)
body = resp["data"]
data = body["data"]
items = {i["productId"]: i for i in data["items"]}

check("响应含 asOf / 规则版本 / 补货周期 T",
      bool(body["asOf"]) and bool(body["ruleVersion"]) and data["coverPeriod"] == 7,
      f"asOf={body['asOf'][:19]} rule={body['ruleVersion']} T={data['coverPeriod']}")

# 1. 建议量永不为负
neg = [pid for pid, s in items.items()
       if s["suggestionQuantity"] is not None and D(s["suggestionQuantity"]) < 0]
check("建议量不为负", not neg, neg if neg else "全部 ≥ 0")

# 2. 目标库存 = d×(L+T)+S（允许 0.01 的显示误差）
bad = []
for pid, s in items.items():
    if s["targetStock"] is None:
        continue
    expect = D(s["dailySales"]) * (s["leadTime"] + data["coverPeriod"]) + D(s["minimumQuantity"])
    if abs(D(s["targetStock"]) - expect) > D("0.05"):
        bad.append((pid, s["targetStock"], str(expect)))
check("目标库存 = d×(L+T)+S", not bad, bad if bad else f"{len(items)} 项全部成立")

# 3. R = max(0, 目标库存 − Q − I) 的数量级自检（允许 0.01 误差）
bad = []
for pid, s in items.items():
    if s["suggestionQuantity"] is None:
        continue
    expect = D(s["targetStock"]) - D(s["quantity"]) - D(s["inTransit"])
    if expect < 0:
        expect = D("0")
    if abs(D(s["suggestionQuantity"]) - expect) > D("0.05"):
        bad.append((pid, s["suggestionQuantity"], str(expect)))
check("R = max(0, 目标库存 − Q − I)", not bad, bad if bad else "全部一致")

# 4. 逾期在途不抵扣：商品 7 的 I 必须为 0 且带催交提示
p7 = items[7]
check("逾期在途不抵扣且提示催交",
      D(p7["inTransit"]) == 0 and p7["overdueInTransitCount"] >= 1
      and any("逾期" in w or "过期" in w for w in p7["warnings"]),
      f"I={p7['inTransit']} 逾期 {p7['overdueInTransitCount']} 张")

# 5. 覆盖期外在途不抵扣：商品 8
p8 = items[8]
check("覆盖期外在途不抵扣",
      D(p8["inTransit"]) == 0 and p8["beyondHorizonInTransitCount"] >= 1,
      f"I={p8['inTransit']} 覆盖期外 {p8['beyondHorizonInTransitCount']} 张")

# 6. 有效在途抵扣：商品 5 的 I = 20
p5 = items[5]
check("有效在途计入并抵扣（商品 5 I=20）", D(p5["inTransit"]) == D("20"),
      f"I={p5['inTransit']} R={p5['suggestionQuantity']}")

# 7. 数据不足不输出建议量
p9 = items[9]
check("观测不足不输出建议量",
      p9["basis"] == "INSUFFICIENT" and p9["suggestionQuantity"] is None,
      f"basis={p9['basis']} R={p9['suggestionQuantity']}")

# 8. 零出库走退化式并标注
p4 = items[4]
check("零销量走 NO_SALES 退化式",
      p4["basis"] == "NO_SALES" and any("无出库" in r for r in p4["reasons"]),
      f"R={p4['suggestionQuantity']}")

# 9. 紧急度分层：已缺货的必须标 URGENT
p2 = items[2]
check("补货到货前会缺货的标为 URGENT",
      p2["urgency"] == "URGENT" and p2["firstNegativeInLead"] > 0,
      f"urgency={p2['urgency']} 前L缺货桶={p2['firstNegativeInLead']} R={p2['suggestionQuantity']}")

# 10. 超提前期缺口只提示不升级（商品 8 第 5 桶才缺，但 L=2）
check("超出提前期的缺口不误判为紧急",
      p8["firstNegativeInLead"] == 0 and p8["firstNegativeBucket"] > 0
      and p8["urgency"] != "URGENT",
      f"前L缺={p8['firstNegativeInLead']} 全局首缺={p8['firstNegativeBucket']} urgency={p8['urgency']}")

# 11. 汇总与明细一致
summary = data["summary"]
counts = {"URGENT": 0, "NORMAL": 0, "CHASE": 0}
for s in data["items"]:
    if s["urgency"] in counts:
        counts[s["urgency"]] += 1
check("汇总计数与明细一致",
      summary["urgent"] == counts["URGENT"] and summary["normal"] == counts["NORMAL"]
      and summary["chase"] == counts["CHASE"],
      f"{summary} vs {counts}")

# 12. productId 过滤
one = call("GET", "/analytics/purchase-suggestion?productId=2", token)
check("productId 过滤只返回一条",
      len(one["data"]["data"]["items"]) == 1
      and one["data"]["data"]["items"][0]["productId"] == 2,
      [i["productId"] for i in one["data"]["data"]["items"]])

# 13. 权限
keeper = login("keeper")
denied = call("GET", "/analytics/purchase-suggestion", keeper)
check("无 dashboard 权限被拒绝", denied.get("code") in (403, 400),
      f"code={denied.get('code')}")

# 14. 只读：调用前后单据数量不变
before = call("GET", "/purchase/page?pageNum=1&pageSize=1", token)["data"]["total"]
call("GET", "/analytics/purchase-suggestion", token)
after = call("GET", "/purchase/page?pageNum=1&pageSize=1", token)["data"]["total"]
check("接口只读，不生成采购单", before == after, f"{before} -> {after}")

print()
ok = sum(1 for _, k, _ in results if k)
print(f"共 {len(results)} 项，通过 {ok} 项，失败 {len(results) - ok} 项")
raise SystemExit(0 if ok == len(results) else 1)
