package com.warehouse.ai.dto;

import lombok.Data;

/**
 * 大模型连接测试结果（POST /api/ai/config/test 返回）。
 *
 * <p>测试用"当前表单里的未保存值 + 已保存/默认值"合并后的端点，发一条最小补全，
 * 返回是否连通、耗时与样例回复，便于用户更换模型后先验证再保存。</p>
 */
@Data
public class AiTestResult {

    /** 是否连通 */
    private boolean ok;

    /** 耗时（毫秒） */
    private long latencyMs;

    /** 结果说明：成功为"连接成功"，失败为可读错误 */
    private String message;

    /** 模型样例回复（成功时才有，可能为 null） */
    private String sampleReply;

    /** 失败结果快捷构造 */
    public static AiTestResult fail(String message) {
        AiTestResult r = new AiTestResult();
        r.ok = false;
        r.message = message;
        return r;
    }
}
