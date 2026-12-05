package com.warehouse.ai.controller;

import com.warehouse.ai.dto.ChatRequest;
import com.warehouse.ai.dto.ChatResponse;
import com.warehouse.ai.service.AiAssistantService;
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
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiAssistantService assistantService;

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
}
