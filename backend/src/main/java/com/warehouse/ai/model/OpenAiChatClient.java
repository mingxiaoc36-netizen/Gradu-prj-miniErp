package com.warehouse.ai.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.ai.dto.ChatResult;
import com.warehouse.ai.dto.ToolCall;
import com.warehouse.ai.service.AiModelConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DeepSeek 的 OpenAI 兼容补全客户端（阶段五 §5.2）。
 *
 * <p>刻意不用 Spring AI：用 Spring 6 自带的 {@link RestClient} 直连
 * {@code /chat/completions}，配合手写的 Function Calling 循环，
 * 避免为匹配框架而升级 Spring Boot 带来的全链路回归风险。</p>
 *
 * <p>连接参数（地址/模型/密钥/超时）改由 {@link AiModelConfigService} 动态提供，
 * 使运行期更换模型无需重启；{@link #ping(AiEndpoint)} 额外支持用"未保存的候选端点"
 * 做连通性测试。网络/超时/非 2xx 一律抛出异常，由调用方统一捕获并降级，本类不吞异常、不写审计。</p>
 */
@Component
@RequiredArgsConstructor
public class OpenAiChatClient {

    /** 工具调用时固定 temperature=0，保证工具选择与数字稳定、可复算 */
    private static final double TEMPERATURE = 0.0;

    /** 连接测试用最小补全的 max_tokens，只求"能通"不求"会答" */
    private static final int PING_MAX_TOKENS = 16;

    private final AiModelConfigService config;
    private final ObjectMapper objectMapper;

    /**
     * 调用模型补全。
     *
     * @param messages OpenAI 兼容消息列表（含 system/user/assistant/tool 各角色）
     * @param tools    工具 JSON Schema 列表，供模型选择调用
     * @return 补全结果，可能是最终回答或一组工具调用
     */
    public ChatResult complete(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.getModel());
        body.put("messages", messages);
        body.put("tools", tools);
        body.put("temperature", TEMPERATURE);
        body.put("stream", false);

        try {
            String responseBody = post(config.getBaseUrl(), config.getApiKey(), config.getTimeout(), body);
            return parse(responseBody);
        } catch (Exception e) {
            throw new IllegalStateException("模型调用失败：" + e.getMessage(), e);
        }
    }

    /**
     * 结构化抽取专用：不带工具，要求模型只输出一段 JSON 文本。
     *
     * <p>用于"AI 智能识别"把一段自然语言/报价单文字抽取成表单字段。这里刻意不传
     * {@code response_format}：不同 OpenAI 兼容服务对该参数的支持不一致，改为在提示词中
     * 约束"只输出 JSON"，由调用方做容错解析（去代码块、截取首尾花括号）。</p>
     *
     * @param messages 系统提示词 + 用户文本
     * @return 模型输出的原始文本（预期为 JSON 字符串）
     */
    public String completeJson(List<Map<String, Object>> messages) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.getModel());
        body.put("messages", messages);
        body.put("temperature", TEMPERATURE);
        body.put("stream", false);
        // 抽取结果通常只有几十个字段，限制输出长度以控制成本
        body.put("max_tokens", 800);

        try {
            String responseBody = post(config.getBaseUrl(), config.getApiKey(), config.getTimeout(), body);
            ChatResult result = parse(responseBody);
            if (result.getContent() == null || result.getContent().isBlank()) {
                throw new IllegalStateException("模型未返回内容");
            }
            return result.getContent();
        } catch (Exception e) {
            throw new IllegalStateException("模型调用失败：" + e.getMessage(), e);
        }
    }

    /**
     * 连通性测试：用指定端点发一条最小补全，返回模型样例回复。
     * 用于"大模型配置"页在保存前验证地址/密钥/模型是否可用。
     */
    public String ping(AiEndpoint endpoint) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", endpoint.model());
        body.put("messages", List.of(Map.of("role", "user", "content", "请只回复“连接成功”四个字")));
        body.put("max_tokens", PING_MAX_TOKENS);
        body.put("temperature", TEMPERATURE);
        body.put("stream", false);

        try {
            String responseBody = post(endpoint.baseUrl(), endpoint.apiKey(), endpoint.timeoutMs(), body);
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            return (content.isMissingNode() || content.isNull()) ? null : content.asText();
        } catch (Exception e) {
            throw new IllegalStateException("连接失败：" + e.getMessage(), e);
        }
    }

    /** 解析 OpenAI 兼容响应：取 choices[0].message 的 content 与 tool_calls */
    private ChatResult parse(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        JsonNode message = root.path("choices").path(0).path("message");

        ChatResult result = new ChatResult();
        JsonNode contentNode = message.get("content");
        result.setContent(contentNode == null || contentNode.isNull() ? null : contentNode.asText());

        JsonNode toolCallsNode = message.get("tool_calls");
        if (toolCallsNode != null && toolCallsNode.isArray()) {
            for (JsonNode node : toolCallsNode) {
                ToolCall call = new ToolCall();
                call.setId(node.path("id").asText());
                call.setName(node.path("function").path("name").asText());
                call.setArguments(node.path("function").path("arguments").asText());
                result.getToolCalls().add(call);
            }
        }
        return result;
    }

    /** 用给定连接参数发 POST，返回原始响应体 */
    private String post(String baseUrl, String apiKey, long timeoutMs, Map<String, Object> body) throws Exception {
        String requestJson = objectMapper.writeValueAsString(body);
        return restClient(baseUrl, apiKey, timeoutMs).post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestJson)
                .retrieve()
                .body(String.class);
    }

    /** 构造带超时的 RestClient；读写超时取传入的 timeoutMs */
    private RestClient restClient(String baseUrl, String apiKey, long timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeout = (int) timeoutMs;
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
