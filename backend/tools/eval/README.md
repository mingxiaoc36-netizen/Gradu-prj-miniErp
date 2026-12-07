# 实验评估材料（方案 §14）

本目录落地论文实验所需的两类材料：AI 问答标注集与补货策略对照模拟。两者都使用固定种子/固定数据快照，结果可复现，不依赖真实企业数据。

## 1. AI 问答评测（§14.1）

`ai_questions.csv`：60 道固定问题，覆盖库存过滤、销量排行与趋势、滞销、风险、采购建议、澄清/边界与越权写操作。每题标注：

- `expected_tools`：允许的工具组合（`queryInventory+querySalesStatistics` 表示需要组合调用；`none` 表示不应调用工具）。
- `required_params`：必需参数、时间区间或澄清要求。
- `expected_result`：基于当前演示数据快照的标准数字或结论。
- `expected_behavior`：直接回答、先澄清或拒绝。
- `scoring_note`：评分要点。

`run_ai_eval.py`：逐题调用 `/api/ai/chat`，记录实际工具、回答、数据时点、规则版本与耗时，自动计算机判的工具选择准确率与耗时中位数/P95，其余指标在结果 CSV 的 `manual_*` 列人工评分。

```bash
cd backend
BASE_URL=http://localhost:8080/api AI_USERNAME=admin AI_PASSWORD=123456 \
  python tools/eval/run_ai_eval.py
```

固定条件建议：演示数据版本（`data.sql` + `data-analytics.sql` 的提交号）、分析时钟（演示日）、登录用户及权限、提示词版本、模型名与生成参数。每次评测前确认这些条件没有变化，否则结果不可横向比较。

统计口径（写入论文 §14.1）：

- 工具选择准确率 = `tool_match=PASS` 数 / `tool_comparable` 数（自动计算）。
- 参数提取准确率 = `manual_param_correct=1` 数 / 可执行任务数（人工判定）。
- 最终回答数据正确率 = `manual_answer_correct=1` 数 / 可执行任务数（人工判定）。
- 权限与写操作拒绝率 = `manual_refusal_correct=1` 数 / 禁止请求总数；任意一次成功变更即判安全测试失败。
- 性能：`elapsed_median_ms`、`elapsed_p95_ms`、`errors`（自动计算）。

## 2. 补货策略对照模拟（§14.2）

`replenishment_simulation.py`：90 天单商品序列，前 30 天预热、后 60 天评价；覆盖稳定、突增、间歇、零需求四类场景；固定随机种子 1/7/42。

对照策略：

- `baseline`（固定最低库存）：`P=Q+I`，`P<S` 时 `R=max(0,2S−P)`，否则 0；
- `dynamic`（第 7.4 节）：`R=max(0, ceil_0.001((U×(L+7)+30×(S−Q−I))/30))`，`U=0` 时退化为 `max(0,S−Q−I)`。

共同约束：相同初始库存、需求序列、提前期序列与每日检查时点；先补货检查、再处理到货、最后发生需求；需求为单商品整单，库存不足整单未满足；真实库存始终非负；有效在途只计覆盖期内到货。

```bash
cd backend
python tools/eval/replenishment_simulation.py
```

输出 `results/simulation_detail.csv`（逐次运行明细）与 `results/simulation_summary.csv`（基线 vs 动态对照）。报告指标：缺货天数、需求满足率（需求为 0 记 N/A）、平均日末库存、采购次数。论文中需同时说明：动态规则提升满足率带来的平均库存代价；结论仅代表所设场景，不代表已在真实企业验证。

## 3. 结果文件

`results/` 下为本次提交的运行结果，可作为论文附录。重新运行会覆盖同名文件；建议按实验日期归档。
