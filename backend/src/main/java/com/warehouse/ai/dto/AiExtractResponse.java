package com.warehouse.ai.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 字段识别结果：只包含通过白名单与校验的字段，前端据此回填表单。
 *
 * <p>fields 的键与前端表单字段一一对应（如 supplierCode、categoryId）；
 * warnings 用于提示"未识别到必填项 / 分类未匹配 / 数值无法解析"等需要人工确认的情况。</p>
 */
@Data
public class AiExtractResponse {

    /** 本次识别的数据类型，回显用 */
    private String entityType;

    /** 识别出的字段，未识别到的键不会出现 */
    private Map<String, Object> fields = new LinkedHashMap<>();

    /** 需要用户注意的提示，前端展示在识别面板下方 */
    private List<String> warnings = new ArrayList<>();

    /** 本次调用使用的模型名，便于页面展示与排查 */
    private String modelName;
}
