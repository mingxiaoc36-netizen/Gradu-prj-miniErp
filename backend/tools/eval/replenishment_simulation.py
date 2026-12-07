#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
补货策略对照模拟（毕设方案 §14.2）。

对照两种策略：
  baseline  固定最低库存：P = Q + I；P < S 时 R = max(0, 2S - P)，否则 0
  dynamic   第 7.4 节动态规则：R = max(0, ceil_0.001((U*(L+T) + 30*(S-Q-I)) / 30))

共同条件（保证公平对照）：
  - 相同初始库存、相同需求序列、相同供应提前期序列、相同每日检查时点；
  - 每日先补货检查、再处理到货、最后发生当日需求；
  - 需求事件为一张单商品销售单：库存足够才整单满足，不足整单记为未满足；
  - 真实库存始终非负；在途只抵扣"覆盖期内到货"的有效部分（T=7）；
  - 需求生成器独立于两种策略，使用固定随机种子，不读取未来需求。

评价口径（§14.2）：
  - 90 天序列，前 30 天预热/校准，后 60 天报告指标；
  - 商品维度报告：缺货天数、需求满足率（需求为 0 时 N/A）、平均日末库存、采购次数。

用法：
  python backend/tools/eval/replenishment_simulation.py
  python backend/tools/eval/replenishment_simulation.py --seeds 1 7 42 --out results
"""

import argparse
import csv
import math
import os
import random
import statistics
from dataclasses import dataclass, field
from decimal import Decimal, ROUND_CEILING

DAYS = 90
WARMUP = 30
T = 7  # 覆盖期固定 7 天（方案 §7.4）


@dataclass
class ProductScenario:
    code: str
    name: str
    kind: str          # stable / spike / intermittent / zero
    initial_qty: float
    safety_stock: float
    base_demand: float
    demand_sigma: float
    base_lead: int
    lead_jitter: int


SCENARIOS = [
    ProductScenario("S1", "稳定需求", "stable", 40, 20, 10.0, 2.0, 3, 2),
    ProductScenario("S2", "突增需求", "spike", 40, 30, 5.0, 1.0, 3, 2),
    ProductScenario("S3", "间歇需求", "intermittent", 30, 15, 8.0, 2.0, 4, 1),
    ProductScenario("S4", "零需求", "zero", 20, 10, 0.0, 0.0, 2, 1),
]


@dataclass
class PurchaseOrder:
    qty: float
    arrival_day: int
    order_day: int


@dataclass
class History:
    """按检查时点滚动维护的历史，只使用当时已经发生的数据。"""
    fulfilled_sales: list = field(default_factory=list)  # 每日已满足出库量
    lead_times: list = field(default_factory=list)       # 已完成采购的实际提前期


def code_hash(text: str) -> int:
    """确定性字符串散列：Python 内置 hash() 每进程加盐，不能用于可复现实验。"""
    return sum(ord(ch) * (i + 1) for i, ch in enumerate(text))


def generate_demand(scenario: ProductScenario, seed: int) -> list:
    """独立需求生成器：固定种子，返回 90 天的原始需求数量。"""
    rng = random.Random(seed * 1000 + code_hash(scenario.code) % 997)
    demand = []
    for day in range(DAYS):
        if scenario.kind == "zero":
            qty = 0.0
        elif scenario.kind == "stable":
            qty = max(0.0, rng.gauss(scenario.base_demand, scenario.demand_sigma))
        elif scenario.kind == "spike":
            # 每隔 18~22 天出现一次 4 倍需求突增，其余按基础需求波动
            spike = (day % rng.randint(18, 22) == 0) and day > 0
            qty = scenario.base_demand * (4.0 if spike else 1.0) + rng.uniform(-1, 1)
            qty = max(0.0, qty)
        else:  # intermittent
            qty = rng.choice([0.0, 0.0, 0.0, 8.0, 10.0, 12.0, 15.0])
        demand.append(round(qty, 3))
    return demand


def generate_lead_times(scenario: ProductScenario, seed: int) -> list:
    """每日下单对应的供应提前期序列（天），固定种子。"""
    rng = random.Random(seed * 7919 + code_hash(scenario.code) % 983)
    return [scenario.base_lead + rng.randint(0, scenario.lead_jitter) for _ in range(DAYS)]


def ceil_001(value: float) -> float:
    """向上取整到 0.001（与后端 BigDecimal 口径一致）。"""
    return float(Decimal(str(value)).quantize(Decimal("0.001"), rounding=ROUND_CEILING))


def effective_in_transit(open_orders: list, day: int, horizon: int) -> float:
    """有效在途：预计在覆盖期 H 内到货的未完成采购。"""
    return sum(o.qty for o in open_orders if o.arrival_day <= day + horizon)


def rolling_u(history: History) -> float:
    """最近 30 天已满足出库量（不足 30 天按已有天数，无历史返回 0）。"""
    return sum(history.fulfilled_sales[-30:])


def rolling_lead(history: History, fallback: int) -> int:
    """历史提前期均值；尚无完成样本时用场景配置的 fallback。"""
    if not history.lead_times:
        return fallback
    return int(round(statistics.mean(history.lead_times)))


def simulate(scenario: ProductScenario, seed: int, strategy: str) -> dict:
    demand_series = generate_demand(scenario, seed)
    lead_series = generate_lead_times(scenario, seed)
    on_hand = float(scenario.initial_qty)
    open_orders = []
    history = History()
    purchase_count = 0
    stockout_days = 0
    satisfied_qty = 0.0
    total_demand = 0.0
    end_inventory = []
    evaluation_rows = []

    for day in range(DAYS):
        # 1) 每日补货检查（先于到货与当日需求）
        I = effective_in_transit(open_orders, day, rolling_lead(history, scenario.base_lead) + T)
        Q = on_hand
        R = 0.0
        if strategy == "baseline":
            P = Q + I
            if P < scenario.safety_stock:
                R = max(0.0, 2 * scenario.safety_stock - P)
        else:
            U = rolling_u(history)
            L = rolling_lead(history, scenario.base_lead)
            if U <= 0:
                R = max(0.0, scenario.safety_stock - Q - I)
            else:
                numerator = U * (L + T) + 30 * (scenario.safety_stock - Q - I)
                R = max(0.0, numerator / 30.0)
        R = ceil_001(R)
        if R > 0:
            lead = lead_series[day % len(lead_series)]
            open_orders.append(PurchaseOrder(qty=R, arrival_day=day + lead, order_day=day))
            purchase_count += 1

        # 2) 到货处理：按到货日入账
        arrived = [o for o in open_orders if o.arrival_day <= day]
        for order in arrived:
            on_hand += order.qty
            history.lead_times.append(day - order.order_day)
            open_orders.remove(order)

        # 3) 当日需求：库存足够才整单满足，否则整单记为未满足
        demand = demand_series[day]
        total_demand += demand
        if demand <= 0:
            satisfied = 0.0
        elif on_hand + 1e-9 >= demand:
            on_hand -= demand
            satisfied = demand
            satisfied_qty += satisfied
        else:
            satisfied = 0.0
            if day >= WARMUP:
                stockout_days += 1
        history.fulfilled_sales.append(satisfied)
        end_inventory.append(on_hand)

        if day >= WARMUP:
            evaluation_rows.append({
                "day": day + 1,
                "demand": demand,
                "satisfied": satisfied,
                "end_inventory": on_hand,
            })

    eval_demand = sum(r["demand"] for r in evaluation_rows)
    eval_satisfied = sum(r["satisfied"] for r in evaluation_rows)
    fill_rate = None if eval_demand <= 0 else eval_satisfied / eval_demand
    avg_inventory = statistics.mean(r["end_inventory"] for r in evaluation_rows) if evaluation_rows else 0.0

    return {
        "scenario": scenario.code,
        "scenario_name": scenario.name,
        "seed": seed,
        "strategy": strategy,
        "eval_stockout_days": stockout_days,
        "eval_demand": round(eval_demand, 3),
        "eval_satisfied": round(eval_satisfied, 3),
        "fill_rate": None if fill_rate is None else round(fill_rate, 4),
        "avg_end_inventory": round(avg_inventory, 3),
        "purchase_count_total": purchase_count,
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="补货策略对照模拟（方案 §14.2）")
    parser.add_argument("--seeds", nargs="+", type=int, default=[1, 7, 42])
    parser.add_argument("--out", default=os.path.join(os.path.dirname(os.path.abspath(__file__)), "results"))
    args = parser.parse_args()

    os.makedirs(args.out, exist_ok=True)
    rows = []
    summary = []
    for scenario in SCENARIOS:
        for seed in args.seeds:
            base = simulate(scenario, seed, "baseline")
            dyn = simulate(scenario, seed, "dynamic")
            rows.extend([base, dyn])
            summary.append({
                "scenario": scenario.code,
                "scenario_name": scenario.name,
                "seed": seed,
                "baseline_stockout_days": base["eval_stockout_days"],
                "dynamic_stockout_days": dyn["eval_stockout_days"],
                "baseline_fill_rate": base["fill_rate"],
                "dynamic_fill_rate": dyn["fill_rate"],
                "baseline_avg_inventory": base["avg_end_inventory"],
                "dynamic_avg_inventory": dyn["avg_end_inventory"],
                "baseline_purchase_count": base["purchase_count_total"],
                "dynamic_purchase_count": dyn["purchase_count_total"],
            })

    detail_path = os.path.join(args.out, "simulation_detail.csv")
    summary_path = os.path.join(args.out, "simulation_summary.csv")
    with open(detail_path, "w", encoding="utf-8-sig", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=list(rows[0].keys()))
        writer.writeheader()
        writer.writerows(rows)
    with open(summary_path, "w", encoding="utf-8-sig", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=list(summary[0].keys()))
        writer.writeheader()
        writer.writerows(summary)

    print(f"已生成 {detail_path}")
    print(f"已生成 {summary_path}")
    print()
    print(f"{'场景':<10}{'种子':>5}{'基线缺货':>8}{'动态缺货':>8}{'基线满足率':>10}{'动态满足率':>10}{'基线库存':>9}{'动态库存':>9}")
    for s in summary:
        bf = "N/A" if s["baseline_fill_rate"] is None else f"{s['baseline_fill_rate']:.2%}"
        df = "N/A" if s["dynamic_fill_rate"] is None else f"{s['dynamic_fill_rate']:.2%}"
        print(f"{s['scenario']:<10}{s['seed']:>5}{s['baseline_stockout_days']:>8}{s['dynamic_stockout_days']:>8}"
              f"{bf:>10}{df:>10}{s['baseline_avg_inventory']:>9.2f}{s['dynamic_avg_inventory']:>9.2f}")


if __name__ == "__main__":
    main()
