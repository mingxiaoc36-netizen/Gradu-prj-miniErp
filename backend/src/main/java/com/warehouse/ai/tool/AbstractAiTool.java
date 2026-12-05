package com.warehouse.ai.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 工具公共基类：注入 Spring 统一配置的 ObjectMapper（含 Asia/Shanghai 日期格式），
 * 提供 JSON 序列化与参数 Schema 构造的公共方法，避免五个工具重复样板代码。
 */
public abstract class AbstractAiTool implements AiTool {

    @Autowired
    protected ObjectMapper objectMapper;

    /** 把对象序列化成回传模型的 JSON 字符串，失败抛异常由编排层捕获 */
    protected String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("工具结果序列化失败：" + e.getMessage(), e);
        }
    }

    /** 构造 JSON Schema 对象：type=object + properties，required 默认空（全部可选） */
    protected Map<String, Object> schema(Map<String, Object> properties) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        return schema;
    }

    /** 构造单个属性描述，供 schema 的 properties 使用 */
    protected Map<String, Object> prop(String type, String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", type);
        p.put("description", description);
        return p;
    }

    /** 从模型传入的 args 中取字符串参数（null 或空串视为缺失） */
    protected String str(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        return v == null ? null : String.valueOf(v).trim();
    }

    /** 从模型传入的 args 中取布尔参数 */
    protected Boolean bool(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        return Boolean.valueOf(String.valueOf(v));
    }

    /** 从模型传入的 args 中取整数参数，解析失败返回 null */
    protected Integer intOf(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.valueOf(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 从模型传入的 args 中取长整数参数，解析失败返回 null */
    protected Long longOf(Map<String, Object> args, String key) {
        Object v = args == null ? null : args.get(key);
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
