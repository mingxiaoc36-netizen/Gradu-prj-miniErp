import json
import os
import urllib.request
import urllib.error

BASE = os.environ.get("API_BASE", "http://localhost:8090/api")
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
    res = call("POST", "/auth/login", body={"username": user, "password": "123456"})
    return res["data"]["token"], res["data"]["userId"]


admin, admin_id = login("admin")
buyer, buyer_id = login("buyer")
keeper, keeper_id = login("keeper")

print("== T1 金额口径：两行 0.335 x 3.00 ==")
body = {
    "supplierId": 1, "orderDate": "2026-12-04", "expectedArrivalDate": "2026-12-20",
    "remark": "金额口径验证", "clientRequestId": "cr-money-1",
    "items": [
        {"productId": 4, "quantity": 0.335, "unitPrice": 3.00},
        {"productId": 8, "quantity": 0.335, "unitPrice": 3.00},
    ],
}
r1 = call("POST", "/purchase", admin, body)
po_id = r1["data"]["id"]
detail = call("GET", "/purchase/%s" % po_id, admin)["data"]
lines = [float(i["lineAmount"]) for i in detail["items"]]
total = float(detail["totalAmount"])
check("明细逐行 HALF_UP = 1.01/1.01", lines == [1.01, 1.01], lines)
check("总额 = 明细之和 = 2.02", abs(total - 2.02) < 1e-9 and abs(sum(lines) - total) < 1e-9, total)

print("== T2 创建幂等：同 clientRequestId 重试 ==")
r2 = call("POST", "/purchase", admin, body)
check("重试返回同一单据", r2["data"]["id"] == po_id, r2["data"])
check("重试带回当前状态", r2["data"]["status"] == "DRAFT", r2["data"])
page = call("GET", "/purchase/page?pageNum=1&pageSize=10&keyword=" + r1["data"]["orderNo"], admin)["data"]
check("库中只有 1 张该单号", page["total"] == 1, page["total"])

print("== T3 越权：他人复用同一 clientRequestId ==")
r3 = call("POST", "/purchase", buyer, body)
check("返回 403", r3.get("code") == 403, r3)
check("提示不泄露原单内容", "cr-money-1" not in json.dumps(r3, ensure_ascii=False), r3.get("message"))

print("== T4 盘点实盘版本校验 ==")
st = call("POST", "/stocktake", keeper, {"remark": "版本校验验证", "clientRequestId": "cr-st-1"})
st_id = st["data"]["id"]
started = call("POST", "/stocktake/%s/start" % st_id, keeper, {"version": 0})
check("开始盘点成功", started.get("code") == 200, started)
st_detail = call("GET", "/stocktake/%s" % st_id, keeper)["data"]
v_after_start = st_detail["version"]
check("开始后版本 = 1", v_after_start == 1, v_after_start)
first_two = st_detail["items"][:2]
payload = {"version": v_after_start,
           "items": [{"itemId": first_two[0]["id"], "actualQuantity": first_two[0]["bookQuantity"]},
                     {"itemId": first_two[1]["id"], "actualQuantity": first_two[1]["bookQuantity"]}]}
saved = call("POST", "/stocktake/%s/input" % st_id, keeper, payload)
check("首次保存实盘成功", saved.get("code") == 200, saved)
again = call("POST", "/stocktake/%s/input" % st_id, keeper, payload)
check("同版本再次保存返回 409", again.get("code") == 409, again)
st_after = call("GET", "/stocktake/%s" % st_id, keeper)["data"]
check("保存后版本自增为 2", st_after["version"] == 2, st_after["version"])

print("== T4b 冻结期间的入口校验 ==")
conf_frozen = call("POST", "/purchase/%s/confirm" % po_id, admin, {"version": 0})
check("冻结期间仍可确认单据", conf_frozen.get("code") == 200, conf_frozen.get("message"))
frozen = call("POST", "/purchase/%s/complete" % po_id, admin, {"version": 1})
check("冻结中入库被拒", frozen.get("code") == 400 and "盘点" in str(frozen.get("message")), frozen.get("message"))
cancelled = call("POST", "/stocktake/%s/cancel" % st_id, keeper,
                 {"version": st_after["version"], "reason": "验证脚本收尾"})
check("取消盘点并解冻", cancelled.get("code") == 200, cancelled)
inv_after = call("GET", "/inventory/page?pageNum=1&pageSize=100", admin)["data"]["records"]

print("== T5 完成回执与重复完成 ==")
p2 = call("POST", "/purchase", admin, {
    "supplierId": 2, "orderDate": "2026-12-04", "expectedArrivalDate": "2026-12-20",
    "remark": "回执验证", "clientRequestId": "cr-receipt-1",
    "items": [{"productId": 7, "quantity": 3, "unitPrice": 520.00}],
})["data"]
conf = call("POST", "/purchase/%s/confirm" % p2["id"], admin, {"version": 0})
check("确认成功", conf.get("code") == 200, conf)
rc = call("POST", "/purchase/%s/complete" % p2["id"], admin, {"version": 1})
receipt = rc.get("data") or {}
check("入库返回回执", rc.get("code") == 200 and receipt.get("status") == "COMPLETED", rc.get("code"))
check("回执含操作人与时间", bool(receipt.get("operatorName")) and bool(receipt.get("completedAt")),
      (receipt.get("operatorName"), receipt.get("completedAt")))
rids = [i.get("recordId") for i in receipt.get("items", [])]
check("每条明细都有流水 ID", len(rids) == 1 and rids[0] is not None, rids)
check("回执带变动量", float(receipt["items"][0]["changeQuantity"]) == 3.0, receipt["items"][0])
rc2 = call("POST", "/purchase/%s/complete" % p2["id"], admin, {"version": 1})
receipt2 = rc2.get("data") or {}
rids2 = [i.get("recordId") for i in receipt2.get("items", [])]
check("重复完成返回同一份回执", rids2 == rids and receipt2.get("completedAt") == receipt.get("completedAt"),
      (rids, rids2))
recs = call("GET", "/inventory/record/page?pageNum=1&pageSize=200&bizType=PURCHASE_IN&productId=7",
            admin)["data"]["records"]
same = [r for r in recs if r["bizOrderNo"] == p2["orderNo"]]
check("只产生 1 条入库流水", len(same) == 1, [(r["bizOrderNo"], r["changeQuantity"]) for r in recs])

print("== T6 库存与流水对账 ==")
inv = call("GET", "/inventory/page?pageNum=1&pageSize=100", admin)["data"]["records"]
allrec = call("GET", "/inventory/record/page?pageNum=1&pageSize=500", admin)["data"]["records"]
sums = {}
broken = []
for r in allrec:
    sums[r["productId"]] = sums.get(r["productId"], 0) + float(r["changeQuantity"])
    b, c, a = float(r["beforeQuantity"]), float(r["changeQuantity"]), float(r["afterQuantity"])
    if abs(b + c - a) > 1e-9:
        broken.append(r["recordNo"])
mismatch = [(i["productId"], float(i["quantity"]), round(sums.get(i["productId"], 0), 6))
            for i in inv if abs(float(i["quantity"]) - sums.get(i["productId"], 0)) > 1e-9]
check("每条流水满足 before + change = after", not broken, broken[:3])
check("每个商品库存 = 流水变动之和", not mismatch, mismatch[:3])
check("流水起点 before 全为 0", all(float(r["beforeQuantity"]) >= 0 for r in allrec) and
      all(any(float(r["beforeQuantity"]) == 0 for r in allrec if r["productId"] == pid) for pid in sums),
      "checked")

print("== T7 库存不足提示与整单回滚 ==")
s1 = call("POST", "/sales", admin, {
    "customerId": 1, "orderDate": "2026-12-04", "remark": "库存不足验证",
    "clientRequestId": "cr-sales-1",
    "items": [{"productId": 6, "quantity": 999999, "unitPrice": 3099.00}],
})["data"]
call("POST", "/sales/%s/confirm" % s1["id"], admin, {"version": 0})
bad = call("POST", "/sales/%s/complete" % s1["id"], admin, {"version": 1})
check("出库失败并提示库存不足", bad.get("code") == 400 and "库存不足" in str(bad.get("message")), bad.get("message"))
check("提示包含商品名", "显示器" in str(bad.get("message")), bad.get("message"))
so = call("GET", "/sales/%s" % s1["id"], admin)["data"]
check("单据仍为已确认（未部分出库）", so["status"] == "CONFIRMED", so["status"])
recs6 = call("GET", "/inventory/record/page?pageNum=1&pageSize=200&productId=6", admin)["data"]["records"]
check("未产生失败出库的流水", all(r["bizOrderNo"] != s1["orderNo"] for r in recs6), len(recs6))

print("== T8 盘点快照范围：启用 ∪ 已有库存 ==")
call("POST", "/masterdata/product", admin, {
    "productCode": "P900", "barcode": "6941234509001", "productName": "停用且无库存测试机",
    "categoryId": 11, "specification": "测试用", "unitName": "台",
    "purchasePrice": 1.00, "salePrice": 2.00, "status": 0,
})
# /list 只返回启用商品，停用商品要用分页接口查
pg900 = call("GET", "/masterdata/product/page?pageNum=1&pageSize=10&keyword=P900", admin)["data"]
disabled_new = [p["id"] for p in pg900["records"]]
call("DELETE", "/masterdata/product/8", admin)
st2 = call("POST", "/stocktake", keeper, {"remark": "范围验证", "clientRequestId": "cr-st-2"})["data"]
call("POST", "/stocktake/%s/start" % st2["id"], keeper, {"version": 0})
items = call("GET", "/stocktake/%s" % st2["id"], keeper)["data"]["items"]
pids = [i["productId"] for i in items]
check("停用且无库存的商品不入盘点范围",
      bool(disabled_new) and disabled_new[0] not in pids, (disabled_new, pids))
check("停用但有库存的商品仍在盘点范围", 8 in pids, pids)
call("POST", "/stocktake/%s/cancel" % st2["id"], keeper, {"version": 1, "reason": "验证脚本收尾"})

print("")
passed = sum(1 for _, ok, _ in results if ok)
print("总计 %d 项，通过 %d 项，失败 %d 项" % (len(results), passed, len(results) - passed))
