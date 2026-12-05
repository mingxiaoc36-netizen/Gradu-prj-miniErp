package com.warehouse.ai.controller;

import com.warehouse.ai.dto.AiModelConfigUpdate;
import com.warehouse.ai.dto.AiModelConfigView;
import com.warehouse.ai.dto.AiTestResult;
import com.warehouse.ai.model.AiEndpoint;
import com.warehouse.ai.model.OpenAiChatClient;
import com.warehouse.ai.service.AiModelConfigService;
import com.warehouse.common.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 大模型配置接口（阶段五扩展）。URL 前缀 /api/ai/config。
 *
 * <p>供"系统设置 → 大模型配置"页读写 AI 助手的连接参数，仅 ADMIN 可访问
 * （权限码 {@code ai:config}）。GET 回读脱敏配置，PUT 保存，POST /test 用未保存的
 * 候选端点做连通性测试——三者共同支撑"手动添加或更换模型"的运行期操作。</p>
 */
@RestController
@RequestMapping("/api/ai/config")
@RequiredArgsConstructor
public class AiConfigController {

    private final AiModelConfigService configService;
    private final OpenAiChatClient chatClient;

    /** 读取当前生效配置（密钥脱敏） */
    @GetMapping
    @PreAuthorize("hasAuthority('ai:config')")
    public Result<AiModelConfigView> get() {
        return Result.ok(configService.getConfig());
    }

    /** 保存配置：仅写入非空字段，密钥留空表示不修改；返回保存后的生效配置 */
    @PutMapping
    @PreAuthorize("hasAuthority('ai:config')")
    public Result<AiModelConfigView> update(@RequestBody AiModelConfigUpdate request) {
        return Result.ok(configService.update(request));
    }

    /** 连通性测试：合并"未保存表单值 + 当前生效值"发最小补全，返回是否连通与样例回复 */
    @PostMapping("/test")
    @PreAuthorize("hasAuthority('ai:config')")
    public Result<AiTestResult> test(@RequestBody AiModelConfigUpdate request) {
        AiEndpoint endpoint = configService.resolveEndpoint(request);
        if (!StringUtils.hasText(endpoint.apiKey())) {
            return Result.ok(AiTestResult.fail("未配置 API 密钥，请先填写密钥"));
        }
        long start = System.currentTimeMillis();
        try {
            String reply = chatClient.ping(endpoint);
            AiTestResult result = new AiTestResult();
            result.setOk(true);
            result.setLatencyMs(System.currentTimeMillis() - start);
            result.setMessage("连接成功");
            result.setSampleReply(reply);
            return Result.ok(result);
        } catch (Exception e) {
            AiTestResult result = new AiTestResult();
            result.setOk(false);
            result.setLatencyMs(System.currentTimeMillis() - start);
            result.setMessage(e.getMessage());
            return Result.ok(result);
        }
    }
}
