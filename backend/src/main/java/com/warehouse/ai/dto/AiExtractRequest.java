package com.warehouse.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * AI 字段识别请求：用户在新增弹窗里粘贴一段文字，由后端抽取成表单字段。
 *
 * <p>entityType 决定字段白名单与权限：SUPPLIER / CUSTOMER / PRODUCT；
 * text 是用户粘贴的原始文本，长度限制同时用于控制模型成本与审计摘要体积。</p>
 */
@Data
public class AiExtractRequest {

    /** 数据类型：SUPPLIER（供应商）/ CUSTOMER（客户）/ PRODUCT（商品） */
    @NotBlank(message = "数据类型不能为空")
    private String entityType;

    /** 用户粘贴的待识别文本 */
    @NotBlank(message = "识别文本不能为空")
    @Size(max = 2000, message = "文本过长，请控制在 2000 字以内")
    private String text;
}
