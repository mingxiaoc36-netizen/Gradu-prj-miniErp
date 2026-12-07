package com.warehouse.ai.controller;

import com.warehouse.ai.dto.AiExtractRequest;
import com.warehouse.ai.dto.AiExtractResponse;
import com.warehouse.ai.dto.ChatRequest;
import com.warehouse.ai.dto.ChatResponse;
import com.warehouse.ai.service.AiAssistantService;
import com.warehouse.ai.service.AiExtractService;
import com.warehouse.common.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 助手接口（阶段五）。URL 前缀 /api/ai。
 *
 * <p>入口权限用新增的 ai:assistant（只授 ADMIN 与 MANAGER），工具级权限由编排服务
 * 二次校验。接口只做转发，所有编排、审计、降级都在 {@link AiAssistantService} 完成。</p>
 *
 * <p>另提供 /extract：把一段文字抽取成主数据表单字段（供应商/客户/商品），
 * 权限与对应新增接口一致，具体校验与审计在 {@link AiExtractService} 完成。</p>
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiAssistantService assistantService;
    private final AiExtractService extractService;

    /**
     * 对话：自然语言查数 / 风险解释 / 采购建议。
     *
     * @param request 用户输入与可选历史
     * @return 回答 + 工具调用痕迹
     */
    @PostMapping("/chat")
    @PreAuthorize("hasAuthority('ai:assistant')")
    public Result<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        return Result.ok(assistantService.chat(request));
    }

    /**
     * AI 字段识别：从一段文本中抽取供应商/客户/商品字段，供新增弹窗回填。
     * 入口只做粗粒度权限，具体类型权限在服务内按 entityType 二次校验。
     *
     * @param request 数据类型与原始文本
     * @return 识别出的字段与提示
     */
    @PostMapping("/extract")
    @PreAuthorize("hasAnyAuthority('masterdata:supplier','masterdata:customer','masterdata:product')")
    public Result<AiExtractResponse> extract(@Valid @RequestBody AiExtractRequest request) {
        return Result.ok(extractService.extract(request));
    }
}
