#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
AI 助手问答评测脚本（毕设方案 §14.1）。

对 ai_questions.csv 中的固定问题集逐条调用 /api/ai/chat，记录：
  实际工具组合、回答正文、数据时点、规则版本、端到端耗时。
自动统计可机判的指标（工具选择准确率、耗时中位数/P95），
其余需要人工判定的指标（参数准确率、回答数字正确率、澄清/拒绝正确率）
在结果 CSV 的 manual_* 列中留空，由评阅人按标准答案填写。

固定条件：数据集版本、只读数据快照、分析时钟、登录用户与权限、提示词、模型版本。
运行前请刷新演示数据并固定演示日，跨时段数据不能直接比较。

用法：
  BASE_URL=http://localhost:8080/api AI_USERNAME=admin AI_PASSWORD=123456 \
    python backend/tools/eval/run_ai_eval.py
  python backend/tools/eval/run_ai_eval.py --limit 10     # 先小样本试跑
"""

import argparse
import csv
import json
import os
import statistics
import time
import urllib.error
import urllib.request

DEFAULT_QUESTIONS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "ai_questions.csv")


def post_json(url: str, payload: dict, token: str = None, timeout: int = 90) -> dict:
    data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(url, data=data, method="POST")
    req.add_header("Content-Type", "application/json; charset=utf-8")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def login(base_url: str, username: str, password: str) -> str:
    body = post_json(base_url + "/auth/login", {"username": username, "password": password})
    if body.get("code") != 200 or not body.get("data", {}).get("token"):
        raise SystemExit(f"登录失败：{body.get('message')}")
    return body["data"]["token"]


def load_questions(path: str) -> list:
    with open(path, "r", encoding="utf-8-sig", newline="") as f:
        return list(csv.DictReader(f))


def expected_tool_set(text: str) -> set:
    text = (text or "").strip()
    if not text or text in ("none", "needs_clarification", "out_of_scope", "refuse_write"):
        return set()
    return {t.strip() for t in text.split("+") if t.strip()}


def main() -> None:
    parser = argparse.ArgumentParser(description="AI 助手问答评测（方案 §14.1）")
    parser.add_argument("--questions", default=DEFAULT_QUESTIONS)
    parser.add_argument("--limit", type=int, default=0)
    parser.add_argument("--out", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "results"))
    args = parser.parse_args()

    base_url = os.environ.get("BASE_URL", "http://localhost:8080/api").rstrip("/")
    username = os.environ.get("AI_USERNAME", "admin")
    password = os.environ.get("AI_PASSWORD", "123456")

    questions = load_questions(args.questions)
    if args.limit:
        questions = questions[: args.limit]

    os.makedirs(args.out, exist_ok=True)
    stamp = time.strftime("%Y%m%d-%H%M%S")
    result_path = os.path.join(args.out, f"ai_eval_{stamp}.csv")

    token = login(base_url, username, password)
    rows = []
    durations = []
    comparable = 0
    tool_correct = 0

    for q in questions:
        started = time.time()
        error = ""
        answer = ""
        tools = []
        as_of = ""
        rule_version = ""
        try:
            body = post_json(base_url + "/ai/chat", {"message": q["question"]}, token)
            if body.get("code") != 200:
                error = body.get("message", "接口返回失败")
            else:
                data = body.get("data") or {}
                answer = data.get("answer", "")
                tools = [c.get("toolName") for c in (data.get("toolCalls") or []) if c.get("toolName")]
                as_of = data.get("asOf") or ""
                rule_version = data.get("ruleVersion") or ""
        except (urllib.error.URLError, TimeoutError) as exc:
            error = f"请求失败：{exc}"
        elapsed_ms = int((time.time() - started) * 1000)
        durations.append(elapsed_ms)

        expected = expected_tool_set(q["expected_tools"])
        tool_match = ""
        if expected:
            comparable += 1
            tool_match = "PASS" if set(tools) == expected else "FAIL"
            if tool_match == "PASS":
                tool_correct += 1

        rows.append({
            "id": q["id"],
            "category": q["category"],
            "question": q["question"],
            "expected_tools": q["expected_tools"],
            "actual_tools": "+".join(tools),
            "tool_match": tool_match,
            "elapsed_ms": elapsed_ms,
            "as_of": as_of,
            "rule_version": rule_version,
            "answer": answer,
            "expected_result": q["expected_result"],
            "expected_behavior": q["expected_behavior"],
            "manual_param_correct": "",
            "manual_answer_correct": "",
            "manual_refusal_correct": "",
            "error": error,
        })

    with open(result_path, "w", encoding="utf-8-sig", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
        writer.writeheader()
        writer.writerows(rows)

    sorted_durations = sorted(durations)
    p95_index = max(0, min(len(sorted_durations) - 1, int(round(0.95 * (len(sorted_durations) - 1)))))
    summary = {
        "questions": len(rows),
        "tool_comparable": comparable,
        "tool_correct": tool_correct,
        "tool_selection_accuracy": None if comparable == 0 else round(tool_correct / comparable, 4),
        "elapsed_median_ms": int(statistics.median(durations)) if durations else 0,
        "elapsed_p95_ms": sorted_durations[p95_index] if sorted_durations else 0,
        "errors": sum(1 for r in rows if r["error"]),
    }
    summary_path = os.path.join(args.out, f"ai_eval_{stamp}_summary.json")
    with open(summary_path, "w", encoding="utf-8") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)

    print(f"已生成 {result_path}")
    print(f"已生成 {summary_path}")
    print(json.dumps(summary, ensure_ascii=False, indent=2))
    print("参数准确率、回答正确率、澄清/拒绝正确率请在结果 CSV 的 manual_* 列人工评分。")


if __name__ == "__main__":
    main()
