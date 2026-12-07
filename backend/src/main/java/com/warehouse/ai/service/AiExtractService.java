package com.warehouse.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warehouse.ai.dto.AiExtractRequest;
import com.warehouse.ai.dto.AiExtractResponse;
import com.warehouse.ai.entity.AiOperationLog;
import com.warehouse.ai.model.OpenAiChatClient;
import com.warehouse.auth.LoginUser;
import com.warehouse.auth.SecurityUtils;
import com.warehouse.common.BusinessException;
import com.warehouse.masterdata.entity.ProductCategory;
import com.warehouse.masterdata.mapper.ProductCategoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * AI 字段识别服务：把用户粘贴的一段文字抽取成供应商/客户/商品表单字段。
 *
 * <p>与 AI 助手的区别：这里不调用任何业务工具、不让模型直接写库，只做一次
 * temperature=0 的 JSON 抽取；模型返回的每个字段都要经过白名单、长度、数值与
 * 字典（商品分类）校验，校验不通过的字段丢弃并给出 warning，最终由用户在表单里
 * 核对后再走原有保存接口。识别失败不影响手工录入，保证功能永远是非关键路径。</p>
 *
 * <p>每次调用同样写入 {@code ai_operation_log}，tool_name 形如 extract_supplier，
 * 与 AI 助手的工具调用审计保持同一套追溯口径。</p>
 */
@Service
@RequiredArgsConstructor
public class AiExtractService {

    /** 抽取提示词版本，写入审计表；提示词改动时递增 */
    private static final String PROMPT_VERSION = "extract-v1";

    /** 单次识别文本上限，与 DTO 的 @Size 保持一致 */
    private static final int MAX_TEXT_LENGTH = 2000;

    /** 审计摘要截断长度，与 AI 助手保持一致 */
    private static final int MAX_SUMMARY = 500;

    /** DECIMAL(12,2) 能存下的最大值，超出则视为识别错误 */
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999999.99");

    /** 首版固定默认仓库，与 AI 助手审计保持一致 */
    private static final long WAREHOUSE_ID = 1L;

    /** 数据类型 → 使用该功能所需的页面权限（与新增接口保持同一权限） */
    private static final Map<String, String> REQUIRED_PERMISSIONS = Map.of(
            "SUPPLIER", "masterdata:supplier",
            "CUSTOMER", "masterdata:customer",
            "PRODUCT", "masterdata:product");

    /** 模型偶尔会把"无/暂无"当成有效值，这类占位文本不写入表单 */
    private static final Set<String> PLACEHOLDERS = Set.of("无", "暂无", "未提供", "未知", "n/a", "na", "-", "—", "null");

    private final AiModelConfigService config;
    private final OpenAiChatClient chatClient;
    private final AiAuditService auditService;
    private final ObjectMapper objectMapper;
    private final ProductCategoryMapper categoryMapper;

    /**
     * 识别一段文本中的表单字段。
     *
     * @param request 数据类型与原始文本
     * @return 通过校验的字段、需要人工确认的提示与使用的模型
     */
    public AiExtractResponse extract(AiExtractRequest request) {
        long start = System.currentTimeMillis();
        String requestId = UUID.randomUUID().toString().replace("-", "");
        String toolCallId = "extract-" + UUID.randomUUID().toString().replace("-", "");
        LoginUser user = SecurityUtils.getLoginUser();

        String entityType = normalizeType(request.getEntityType());
        checkPermission(user, entityType);
        if (!config.isUsable()) {
            throw new BusinessException("AI 助手未启用或未配置密钥，请先在「大模型配置」中完成设置");
        }
        String text = request.getText() == null ? "" : request.getText().trim();
        if (!StringUtils.hasText(text)) {
            throw new BusinessException("请先粘贴要识别的文本");
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new BusinessException("文本过长，请控制在 " + MAX_TEXT_LENGTH + " 字以内");
        }

        List<String> warnings = new ArrayList<>();
        Map<String, Object> fields = new LinkedHashMap<>();
        try {
            String raw = chatClient.completeJson(buildMessages(entityType, text));
            JsonNode root = parseJson(raw);
            fields = parseFields(entityType, root, warnings);
            appendMissingWarnings(entityType, fields, warnings);
            if (fields.isEmpty()) {
                warnings.add("没有识别出任何字段，请检查文本内容或手动填写");
            }

            long duration = System.currentTimeMillis() - start;
            recordAudit(user, requestId, toolCallId, entityType, text, fields, warnings,
                    "SUCCESS", null, duration);

            AiExtractResponse response = new AiExtractResponse();
            response.setEntityType(entityType);
            response.setModelName(config.getModel());
            response.setFields(fields);
            response.setWarnings(warnings);
            return response;
        } catch (BusinessException e) {
            recordAudit(user, requestId, toolCallId, entityType, text, fields, warnings,
                    "PARAM_ERROR", "extract_failed", System.currentTimeMillis() - start);
            throw e;
        } catch (Exception e) {
            recordAudit(user, requestId, toolCallId, entityType, text, fields, warnings,
                    "ERROR", e.getClass().getSimpleName(), System.currentTimeMillis() - start);
            throw new BusinessException("AI 识别失败，请稍后重试或手动录入");
        }
    }

    // ---------------------------------------------------------------- 提示词

    /** 按数据类型装配 system prompt + 用户文本 */
    private List<Map<String, Object>> buildMessages(String entityType, String text) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt(entityType)));
        messages.add(Map.of("role", "user", "content", "请从下面的文本中抽取字段，只输出 JSON：\n" + text));
        return messages;
    }

    /** 字段白名单与约束直接写进提示词，减少模型输出无关键 */
    private String systemPrompt(String entityType) {
        String schema = switch (entityType) {
            case "SUPPLIER" -> """
                    字段说明（只允许这些键）：
                    - supplierCode：供应商编码，最多 30 个字符；文本中没有就省略，不要编造。
                    - supplierName：供应商名称，最多 150 个字符。
                    - contactName：联系人姓名，最多 50 个字符。
                    - phone：联系电话，最多 20 个字符，保留原文写法。
                    - address：联系地址，最多 255 个字符。
                    """;
            case "CUSTOMER" -> """
                    字段说明（只允许这些键）：
                    - customerCode：客户编码，最多 30 个字符；文本中没有就省略，不要编造。
                    - customerName：客户名称，最多 150 个字符。
                    - contactName：联系人姓名，最多 50 个字符。
                    - phone：联系电话，最多 20 个字符，保留原文写法。
                    - address：联系地址，最多 255 个字符。
                    """;
            case "PRODUCT" -> """
                    字段说明（只允许这些键）：
                    - productCode：商品编码，最多 50 个字符；文本中没有就省略，不要编造。
                    - productName：商品名称，最多 150 个字符。
                    - barcode：商品条码，最多 50 个字符。
                    - specification：规格型号，最多 100 个字符。
                    - unitName：计量单位，如 台 / 件 / 套 / 个，最多 20 个字符。
                    - purchasePrice：采购价，纯数字，最多两位小数，去掉货币符号与千分位。
                    - salePrice：销售价，纯数字，最多两位小数，去掉货币符号与千分位。
                    - categoryName：商品分类名称，只填名称，例如 智能手机、笔记本电脑；不要输出分类 ID。
                    """;
            default -> throw new BusinessException("不支持的数据类型");
        };

        return """
                你是进销存系统的数据录入助手。用户会粘贴一段关于%1$s的文字（可能来自报价单、聊天记录或名片），
                你要从中抽取字段，并只输出一个 JSON 对象。

                %2$s
                规则：
                1. 只输出 JSON 对象，不要输出 Markdown 代码块、解释或任何多余文字。
                2. 无法确定的字段直接省略或置为 null，禁止编造、推断不存在的编码、电话或价格。
                3. 名称、编码、电话、地址、规格保持原文，不要翻译、不要改写数字。
                4. 不要把公司名称拆成联系人；不要输出字段说明以外的键。
                """.formatted(entityType.equals("SUPPLIER") ? "供应商"
                        : entityType.equals("CUSTOMER") ? "客户" : "商品", schema);
    }

    // ---------------------------------------------------------------- 解析与校验

    /** 容错解析：兼容 ```json 代码块和模型在 JSON 前后附加说明文字的情况 */
    private JsonNode parseJson(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException("AI 未返回识别结果，请重试");
        }
        String content = raw.trim();
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new BusinessException("AI 返回格式异常，请重试");
        }
        try {
            return objectMapper.readTree(content.substring(start, end + 1));
        } catch (Exception e) {
            throw new BusinessException("AI 返回格式异常，请重试");
        }
    }

    /** 按类型抽取白名单字段；所有值都经过长度/数值校验后才写入结果 */
    private Map<String, Object> parseFields(String entityType, JsonNode root, List<String> warnings) {
        Map<String, Object> fields = new LinkedHashMap<>();
        switch (entityType) {
            case "SUPPLIER" -> {
                putText(root, fields, "supplierCode", 30, warnings);
                putText(root, fields, "supplierName", 150, warnings);
                putText(root, fields, "contactName", 50, warnings);
                putText(root, fields, "phone", 20, warnings);
                putText(root, fields, "address", 255, warnings);
            }
            case "CUSTOMER" -> {
                putText(root, fields, "customerCode", 30, warnings);
                putText(root, fields, "customerName", 150, warnings);
                putText(root, fields, "contactName", 50, warnings);
                putText(root, fields, "phone", 20, warnings);
                putText(root, fields, "address", 255, warnings);
            }
            case "PRODUCT" -> {
                putText(root, fields, "productCode", 50, warnings);
                putText(root, fields, "productName", 150, warnings);
                putText(root, fields, "barcode", 50, warnings);
                putText(root, fields, "specification", 100, warnings);
                putText(root, fields, "unitName", 20, warnings);
                putPrice(root, fields, "purchasePrice", "采购价", warnings);
                putPrice(root, fields, "salePrice", "销售价", warnings);
                matchCategory(root, fields, warnings);
            }
            default -> throw new BusinessException("不支持的数据类型");
        }
        return fields;
    }

    /** 读取一个文本字段：去空白、过滤占位词、超长截断并提示 */
    private void putText(JsonNode root, Map<String, Object> fields, String key, int maxLength,
                         List<String> warnings) {
        JsonNode node = root.get(key);
        if (node == null || node.isNull() || !node.isValueNode()) {
            return;
        }
        String value = node.asText().trim();
        if (!StringUtils.hasText(value) || PLACEHOLDERS.contains(value.toLowerCase(Locale.ROOT))) {
            return;
        }
        if (value.length() > maxLength) {
            value = value.substring(0, maxLength);
            warnings.add(fieldLabel(key) + "过长，已截断到 " + maxLength + " 个字符");
        }
        fields.put(key, value);
    }

    /** 读取价格字段：兼容数字与"¥1,299.00 元"这类文本，校验范围与精度 */
    private void putPrice(JsonNode root, Map<String, Object> fields, String key, String label,
                          List<String> warnings) {
        JsonNode node = root.get(key);
        if (node == null || node.isNull()) {
            return;
        }
        BigDecimal value = null;
        if (node.isNumber()) {
            value = node.decimalValue();
        } else if (node.isValueNode()) {
            String digits = node.asText().replaceAll("[^0-9.]", "");
            if (StringUtils.hasText(digits)) {
                try {
                    value = new BigDecimal(digits);
                } catch (NumberFormatException ignored) {
                    // 解析失败按"未能识别"处理，下面统一提示
                }
            }
        }
        if (value == null) {
            warnings.add("未能识别" + label + "，请手动填写");
            return;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(MAX_PRICE) > 0) {
            warnings.add(label + "数值超出合理范围，请手动填写");
            return;
        }
        fields.put(key, value.setScale(2, RoundingMode.HALF_UP));
    }

    /** 把模型返回的分类名称匹配成分类 ID；名称不存在或匹配不唯一时留空并提示 */
    private void matchCategory(JsonNode root, Map<String, Object> fields, List<String> warnings) {
        JsonNode node = root.get("categoryName");
        if (node == null || node.isNull() || !node.isValueNode()) {
            return;
        }
        String name = node.asText().trim();
        if (!StringUtils.hasText(name) || PLACEHOLDERS.contains(name.toLowerCase(Locale.ROOT))) {
            return;
        }

        List<ProductCategory> categories = categoryMapper.selectList(
                Wrappers.<ProductCategory>lambdaQuery().eq(ProductCategory::getStatus, 1));

        ProductCategory exact = categories.stream()
                .filter(c -> c.getCategoryName() != null
                        && c.getCategoryName().trim().equalsIgnoreCase(name))
                .findFirst().orElse(null);
        if (exact != null) {
            fields.put("categoryId", exact.getId());
            return;
        }

        List<ProductCategory> fuzzy = categories.stream()
                .filter(c -> {
                    String categoryName = c.getCategoryName();
                    if (categoryName == null) {
                        return false;
                    }
                    String trimmed = categoryName.trim();
                    return trimmed.contains(name) || name.contains(trimmed);
                })
                .toList();
        if (fuzzy.size() == 1) {
            fields.put("categoryId", fuzzy.get(0).getId());
            return;
        }
        warnings.add(fuzzy.isEmpty()
                ? "未找到商品分类「" + name + "」，请手动选择"
                : "商品分类「" + name + "」匹配到多个结果，请手动选择");
    }

    /** 对前端必填项补提示，避免用户以为所有字段都已识别 */
    private void appendMissingWarnings(String entityType, Map<String, Object> fields, List<String> warnings) {
        switch (entityType) {
            case "SUPPLIER" -> {
                if (!fields.containsKey("supplierCode")) {
                    warnings.add("未识别到供应商编码，请补充");
                }
                if (!fields.containsKey("supplierName")) {
                    warnings.add("未识别到供应商名称，请补充");
                }
            }
            case "CUSTOMER" -> {
                if (!fields.containsKey("customerCode")) {
                    warnings.add("未识别到客户编码，请补充");
                }
                if (!fields.containsKey("customerName")) {
                    warnings.add("未识别到客户名称，请补充");
                }
            }
            case "PRODUCT" -> {
                if (!fields.containsKey("productCode")) {
                    warnings.add("未识别到商品编码，请补充");
                }
                if (!fields.containsKey("productName")) {
                    warnings.add("未识别到商品名称，请补充");
                }
                // matchCategory 已提示"未找到/匹配到多个"时不再重复提示
                if (!fields.containsKey("categoryId") && warnings.stream().noneMatch(w -> w.contains("分类"))) {
                    warnings.add("未识别到商品分类，请手动选择");
                }
                if (!fields.containsKey("unitName")) {
                    warnings.add("未识别到计量单位，请补充");
                }
            }
            default -> {
                // 类型已在入口校验，这里无需处理
            }
        }
    }

    // ---------------------------------------------------------------- 权限与审计

    /** 归一化数据类型并校验是否受支持 */
    private String normalizeType(String rawType) {
        if (!StringUtils.hasText(rawType)) {
            throw new BusinessException("数据类型不能为空");
        }
        String type = rawType.trim().toUpperCase(Locale.ROOT);
        if (!REQUIRED_PERMISSIONS.containsKey(type)) {
            throw new BusinessException("不支持的数据类型：" + rawType);
        }
        return type;
    }

    /** 与新增接口同一权限：能录入该主数据的人才能使用识别 */
    private void checkPermission(LoginUser user, String entityType) {
        String required = REQUIRED_PERMISSIONS.get(entityType);
        if (user.getPermissions() == null || !user.getPermissions().contains(required)) {
            throw new BusinessException(403, "当前账号没有该模块的录入权限");
        }
    }

    /** 写审计：识别失败也记录，便于排查模型返回与解析问题 */
    private void recordAudit(LoginUser user, String requestId, String toolCallId, String entityType,
                             String text, Map<String, Object> fields, List<String> warnings,
                             String status, String errorCode, long duration) {
        AiOperationLog log = new AiOperationLog();
        log.setRequestId(requestId);
        log.setToolCallId(toolCallId);
        log.setUserId(user.getUserId());
        log.setWarehouseId(WAREHOUSE_ID);
        log.setModelName(config.getModel());
        log.setPromptVersion(PROMPT_VERSION);
        log.setToolName("extract_" + entityType.toLowerCase(Locale.ROOT));
        log.setRequestParamsSummary(truncate(entityType + ": " + text, MAX_SUMMARY));
        String summary = toJson(fields);
        if (!warnings.isEmpty()) {
            summary = summary + " | " + String.join("；", warnings);
        }
        log.setResponseSummary(truncate(summary, 1000));
        log.setExecutionStatus(status);
        log.setErrorCode(errorCode);
        log.setDurationMs(duration);
        auditService.record(log);
    }

    private String toJson(Map<String, Object> fields) {
        try {
            return objectMapper.writeValueAsString(fields);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    /** 审计与提示里使用的中文字段名 */
    private String fieldLabel(String key) {
        return switch (key) {
            case "supplierCode" -> "供应商编码";
            case "supplierName" -> "供应商名称";
            case "customerCode" -> "客户编码";
            case "customerName" -> "客户名称";
            case "contactName" -> "联系人";
            case "phone" -> "电话";
            case "address" -> "地址";
            case "productCode" -> "商品编码";
            case "productName" -> "商品名称";
            case "barcode" -> "条码";
            case "specification" -> "规格型号";
            case "unitName" -> "计量单位";
            default -> key;
        };
    }
}
