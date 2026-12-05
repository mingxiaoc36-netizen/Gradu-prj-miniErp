"""
校验 AI 助手接口（阶段五）的权限、降级与参数边界（无需大模型密钥即可运行）。

运行前启动后端：
    java -jar target/warehouse-backend-1.0.0.jar
    python backend/verify_ai.py
"""
import json
import os
import urllib.error
import urllib.request

BASE = os.environ.get("API_BASE", "http://localhost:8080/api")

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


# 1. 登录与权限矩阵
admin = login("admin")
manager = login("manager")
buyer = login("buyer")

info = call("GET", "/auth/info", admin)
check("admin 拥有 ai:assistant 权限", "ai:assistant" in info["data"]["permissions"])
info = call("GET", "/auth/info", manager)
check("manager 拥有 ai:assistant 权限", "ai:assistant" in info["data"]["permissions"])
info = call("GET", "/auth/info", buyer)
check("buyer 不拥有 ai:assistant 权限", "ai:assistant" not in info["data"]["permissions"])

# 2. 无 key 时降级：有权限用户得到"未启用"提示而非 5xx
resp = call("POST", "/ai/chat", admin, body={"message": "which products are at risk"})
check("无 key 时 admin 调用返回 200 且降级提示",
      resp["code"] == 200 and "未启用" in resp["data"]["answer"],
      resp["data"]["answer"][:40])

# 3. 入口权限：buyer 无 ai:assistant 应被拒
resp = call("POST", "/ai/chat", buyer, body={"message": "hello"})
check("buyer 调用 /ai/chat 被拒（403）", resp["code"] == 403, resp)

# 4. 参数校验：空消息返回 400
resp = call("POST", "/ai/chat", admin, body={"message": "   "})
check("空消息返回 400 校验失败", resp["code"] == 400, resp)

# 5. 未登录返回 401
resp = call("POST", "/ai/chat", body={"message": "hello"})
check("未登录返回 401", resp["code"] == 401, resp)

passed = sum(1 for _, ok, _ in results if ok)
print(f"\n结果：{passed}/{len(results)} 通过")
raise SystemExit(0 if passed == len(results) else 1)
