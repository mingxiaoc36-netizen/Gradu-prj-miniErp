package com.warehouse.ai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.ai.config.AiProperties;
import com.warehouse.ai.dto.ChatRequest;
import com.warehouse.ai.dto.ChatResponse;
import com.warehouse.ai.dto.ChatResult;
import com.warehouse.ai.dto.HistoryMessage;
import com.warehouse.ai.dto.ToolCall;
import com.warehouse.ai.dto.ToolCallTrace;
import com.warehouse.ai.dto.ToolResult;
import com.warehouse.ai.entity.AiOperationLog;
import com.warehouse.ai.model.OpenAiChatClient;
import com.warehouse.ai.tool.AiTool;
import com.warehouse.auth.LoginUser;
import com.warehouse.auth.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AI 助手编排服务（方案 §7.4、§8）。
 *
 * <p>职责：装配 system prompt 与历史 → 驱动 Function Calling 多轮循环 →
 * 对每个工具调用做权限与参数校验 → 执行工具 → 回填结果 → 写审计。
 * 全程不进入任何业务事务，模型网络调用失败一律降级，不影响进销存业务。</p>
 */
@Service
@RequiredArgsConstructor
public class AiAssistantService {

    /** 首版固定默认仓库，工具查询范围由服务端锁定，不信任模型传参 */
    private static final long WAREHOUSE_ID = 1L;

    /** 工具结果/参数摘要的截断长度，避免把大段数据堆进审计与页面 */
    private static final int MAX_SUMMARY = 500;

    /** System prompt：约束模型只查数据、如实转述、不越权（方案 §5.4） */
    private static final String SYSTEM_PROMPT = """
            你是"智慧工厂中心仓"进销存系统的数据分析助手，只能调用系统提供的工具查询真实数据。

            必须遵守：
            1. 所有数字必须来自工具返回结果，绝不自行估算、猜测或编造库存、销量与金额。
            2. 回答时标注统计周期、计量单位与数据时点；工具返回的 ruleVersion、warnings 要如实说明。
            3. 工具返回 riskLevel=DATA_INSUFFICIENT、basis=INSUFFICIENT 或 warnings 时，必须如实转述"数据不足"，不得当作正常数据解读。
            4. 遇到商品名称重复、日期含糊、或需要写操作（下单、改库存、改价格、删数据）时，明确拒绝或要求用户澄清，绝不代为执行。
            5. 采购建议只是参考，不能替用户下单；提醒用户最终需在采购管理中自行确认保存。
            6. 只回答与仓库数据有关的问题，越界问题礼貌拒绝。
            """;

    private final AiProperties properties;
    private final AiModelConfigService config;
    private final OpenAiChatClient chatClient;
    private final AiAuditService auditService;
    private final ObjectMapper objectMapper;
    private final List<AiTool> tools;

    /**
     * 处理一次对话。
     *
     * @param request 用户输入与可选历史
     * @return 最终回答 + 工具调用痕迹
     */
    public ChatResponse chat(ChatRequest request) {
        String requestId = UUID.randomUUID().toString().replace("-", "");
        LoginUser user = SecurityUtils.getLoginUser();

        if (!config.isUsable()) {
            return unavailable(requestId);
        }

        List<Map<String, Object>> messages = buildMessages(request);
        List<Map<String, Object>> toolDefs = tools.stream().map(this::toolDef).toList();
        List<ToolCallTrace> traces = new ArrayList<>();
        LocalDateTime lastAsOf = null;
        String lastRuleVersion = null;

        try {
            for (int round = 1; round <= config.getMaxRounds(); round++) {
                ChatResult result = chatClient.complete(messages, toolDefs);

                if (result.getToolCalls().isEmpty()) {
                    return response(requestId, result.getContent(), traces, lastAsOf, lastRuleVersion);
                }

                // 先回填 assistant 的工具调用消息，再逐条执行工具并回填 tool 结果
                messages.add(assistantToolCallsMessage(result.getToolCalls()));
                for (ToolCall call : result.getToolCalls()) {
                    ExecOutcome outcome = executeTool(user, requestId, call, messages);
                    traces.add(outcome.trace());
                    if (outcome.dataAsOf() != null) {
                        lastAsOf = outcome.dataAsOf();
                    }
                    if (outcome.ruleVersion() != null) {
                        lastRuleVersion = outcome.ruleVersion();
                    }
                }
            }
            return response(requestId, "这个问题涉及多步分析，请拆分成更具体的小问题再问我。",
                    traces, lastAsOf, lastRuleVersion);
        } catch (Exception e) {
            return degraded(requestId, e, traces, lastAsOf, lastRuleVersion);
        }
    }

    // ---------------------------------------------------------------- 工具执行

    /** 执行单个工具调用：未知工具 / 无权限 / 参数非法 / 执行异常都回填对应结果给模型并审计 */
    private ExecOutcome executeTool(LoginUser user, String requestId, ToolCall call,
                                    List<Map<String, Object>> messages) {
        long start = System.currentTimeMillis();
        AiTool tool = findTool(call.getName());
        ToolCallTrace trace = new ToolCallTrace();
        trace.setToolName(call.getName());
        trace.setArgumentsSummary(truncate(call.getArguments(), MAX_SUMMARY));

        // 未知工具
        if (tool == null) {
            trace.setStatus("ERROR");
            trace.setResultSummary("未知工具");
            messages.add(toolMessage(call.getId(),
                    toJson(Map.of("error", "unknown_tool", "message", "系统未提供该工具"))));
            long duration = System.currentTimeMillis() - start;
            trace.setDurationMs(duration);
            recordAudit(user, requestId, call, "ERROR", "unknown_tool", null, null, null, duration);
            return new ExecOutcome(trace, null, null);
        }

        // 工具级权限校验（方案 §3：工具使用与对应普通页面同一权限）
        if (!user.getPermissions().contains(tool.requiredPermission())) {
            trace.setStatus("PERMISSION_DENIED");
            trace.setResultSummary("缺少权限 " + tool.requiredPermission());
            messages.add(toolMessage(call.getId(), toJson(Map.of(
                    "error", "permission_denied",
                    "message", "当前账号没有查询该数据的权限"))));
            long duration = System.currentTimeMillis() - start;
            trace.setDurationMs(duration);
            recordAudit(user, requestId, call, "PERMISSION_DENIED", tool.requiredPermission(),
                    null, null, null, duration);
            return new ExecOutcome(trace, null, null);
        }

        // 参数解析：模型传的 arguments 是 JSON 文本，解析失败按空参数处理，交由工具校验
        Map<String, Object> args;
        try {
            args = objectMapper.readValue(call.getArguments(), new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            args = new LinkedHashMap<>();
        }

        // 执行工具
        ToolResult toolResult;
        try {
            toolResult = tool.execute(args);
        } catch (Exception e) {
            trace.setStatus("ERROR");
            trace.setResultSummary("工具执行失败");
            messages.add(toolMessage(call.getId(),
                    toJson(Map.of("error", "tool_error", "message", e.getMessage()))));
            long duration = System.currentTimeMillis() - start;
            trace.setDurationMs(duration);
            recordAudit(user, requestId, call, "ERROR", e.getClass().getSimpleName(),
                    null, null, null, duration);
            return new ExecOutcome(trace, null, null);
        }

        long duration = System.currentTimeMillis() - start;
        trace.setDurationMs(duration);
        trace.setDataAsOf(toolResult.getDataAsOf());
        trace.setRuleVersion(toolResult.getRuleVersion());

        if (toolResult.isOk()) {
            trace.setStatus("SUCCESS");
            trace.setResultSummary(truncate(toolResult.getContent(), MAX_SUMMARY));
            trace.setData(toolResult.getData());
            messages.add(toolMessage(call.getId(), toolResult.getContent()));
            recordAudit(user, requestId, call, "SUCCESS", null, toolResult.getContent(),
                    toolResult.getDataAsOf(), toolResult.getRuleVersion(), duration);
            return new ExecOutcome(trace, toolResult.getDataAsOf(), toolResult.getRuleVersion());
        }

        String status = "invalid_param".equals(toolResult.getErrorCode()) ? "PARAM_ERROR" : "ERROR";
        trace.setStatus(status);
        trace.setResultSummary(toolResult.getErrorMessage());
        messages.add(toolMessage(call.getId(), toJson(Map.of(
                "error", toolResult.getErrorCode(), "message", toolResult.getErrorMessage()))));
        recordAudit(user, requestId, call, status, toolResult.getErrorCode(),
                toolResult.getErrorMessage(), null, null, duration);
        return new ExecOutcome(trace, null, null);
    }

    // ---------------------------------------------------------------- 审计

    private void recordAudit(LoginUser user, String requestId, ToolCall call, String status,
                             String errorCode, String responseSummary, LocalDateTime dataAsOf,
                             String ruleVersion, long duration) {
        AiOperationLog log = new AiOperationLog();
        log.setRequestId(requestId);
        log.setToolCallId(call.getId());
        log.setUserId(user.getUserId());
        log.setWarehouseId(WAREHOUSE_ID);
        log.setModelName(config.getModel());
        log.setPromptVersion(properties.getPromptVersion());
        log.setToolName(call.getName());
        log.setRequestParamsSummary(truncate(call.getArguments(), MAX_SUMMARY));
        log.setResponseSummary(truncate(responseSummary, 1000));
        log.setDataAsOf(dataAsOf);
        log.setRuleVersion(ruleVersion);
        log.setExecutionStatus(status);
        log.setErrorCode(errorCode);
        log.setDurationMs(duration);
        auditService.record(log);
    }

    // ---------------------------------------------------------------- 消息构造

    private List<Map<String, Object>> buildMessages(ChatRequest request) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", SYSTEM_PROMPT));
        if (request.getHistory() != null) {
            for (HistoryMessage h : request.getHistory()) {
                if ("user".equals(h.getRole()) || "assistant".equals(h.getRole())) {
                    messages.add(Map.of("role", h.getRole(), "content", h.getContent()));
                }
            }
        }
        messages.add(Map.of("role", "user", "content", request.getMessage()));
        return messages;
    }

    private Map<String, Object> assistantToolCallsMessage(List<ToolCall> calls) {
        List<Map<String, Object>> toolCalls = new ArrayList<>();
        for (ToolCall c : calls) {
            Map<String, Object> tc = new LinkedHashMap<>();
            tc.put("id", c.getId());
            tc.put("type", "function");
            tc.put("function", Map.of("name", c.getName(), "arguments", c.getArguments()));
            toolCalls.add(tc);
        }
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        message.put("tool_calls", toolCalls);
        return message;
    }

    private Map<String, Object> toolMessage(String toolCallId, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("role", "tool");
        m.put("tool_call_id", toolCallId);
        m.put("content", content);
        return m;
    }

    private Map<String, Object> toolDef(AiTool tool) {
        return Map.of(
                "type", "function",
                "function", Map.of(
                        "name", tool.name(),
                        "description", tool.description(),
                        "parameters", tool.parametersSchema()));
    }

    private AiTool findTool(String name) {
        return tools.stream().filter(t -> t.name().equals(name)).findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- 响应与降级

    private ChatResponse response(String requestId, String answer, List<ToolCallTrace> traces,
                                  LocalDateTime asOf, String ruleVersion) {
        ChatResponse resp = new ChatResponse();
        resp.setRequestId(requestId);
        resp.setAnswer(answer == null || answer.isBlank() ? "（模型未给出回答）" : answer);
        resp.setToolCalls(traces);
        resp.setAsOf(asOf);
        resp.setRuleVersion(ruleVersion);
        return resp;
    }

    /** 未配置密钥时的降级：不影响基础业务 */
    private ChatResponse unavailable(String requestId) {
        ChatResponse resp = new ChatResponse();
        resp.setRequestId(requestId);
        resp.setAnswer("AI 助手未启用：未配置大模型密钥或已停用。"
                + "请到「系统设置 → 大模型配置」填写接口地址、模型与密钥，"
                + "或改用统计看板、风险分析页面查看数据。");
        return resp;
    }

    /** 模型调用失败降级：记录到日志并提示用户，不抛异常给前端 */
    private ChatResponse degraded(String requestId, Exception e, List<ToolCallTrace> traces,
                                  LocalDateTime asOf, String ruleVersion) {
        ChatResponse resp = new ChatResponse();
        resp.setRequestId(requestId);
        resp.setAnswer("AI 服务暂不可用（模型调用失败或超时），请稍后重试，"
                + "或使用统计看板、风险分析页面查看数据。");
        resp.setToolCalls(traces);
        resp.setAsOf(asOf);
        resp.setRuleVersion(ruleVersion);
        return resp;
    }

    // ---------------------------------------------------------------- 工具方法

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    /** 工具执行结果：痕迹 + 供上层记录的数据时点与规则版本 */
    private record ExecOutcome(ToolCallTrace trace, LocalDateTime dataAsOf, String ruleVersion) {
    }
}
