package com.warehouse.ai.model;

/**
 * 一次模型调用所需的连接端点（值对象）。
 *
 * <p>用于"测试连接"场景：把表单里尚未保存的值与已保存/默认值合并后，
 * 作为一个明确的端点传给客户端发最小补全，避免客户端内部再读全局配置。</p>
 */
public record AiEndpoint(String baseUrl, String model, String apiKey, long timeoutMs) {
}
