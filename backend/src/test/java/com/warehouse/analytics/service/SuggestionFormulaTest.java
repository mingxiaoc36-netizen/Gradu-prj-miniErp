package com.warehouse.analytics.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 采购建议公式的单元测试，直接对应毕设方案 §7.4 的三个手算样例。
 *
 * <p>这三个样例是方案里唯一给出了完整数字的算例（T 固定 7 天），
 * 把它们固化为测试后，任何改动公式的行为都会立刻暴露，
 * 答辩时也能直接证明"实现与方案一致"。</p>
 */
class SuggestionFormulaTest {

    private static BigDecimal dec(String v) {
        return new BigDecimal(v);
    }

    private static int span(int leadTime) {
        return leadTime + 7;
    }

    @Test
    @DisplayName("样例 A：Q=120 U=540 L=5 S=30 → 目标 246，R=126")
    void sampleA() {
        BigDecimal q = dec("120"), u = dec("540"), s = dec("30"), i = dec("0");
        assertEquals(0, dec("246").compareTo(
                PurchaseSuggestionService.targetStock(u, s, span(5))));
        assertEquals(0, dec("126").compareTo(
                PurchaseSuggestionService.suggestionQuantity(u, q, s, i, span(5))));
    }

    @Test
    @DisplayName("样例 B：Q=240 U=150 L=3 S=20 → 目标 70，R=0")
    void sampleB() {
        BigDecimal q = dec("240"), u = dec("150"), s = dec("20"), i = dec("0");
        assertEquals(0, dec("70").compareTo(
                PurchaseSuggestionService.targetStock(u, s, span(3))));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                PurchaseSuggestionService.suggestionQuantity(u, q, s, i, span(3))));
    }

    @Test
    @DisplayName("样例 C：Q=6 U=120 L=2 S=5 在途 40 → 目标 41，R=0，但第 2 桶缺 2")
    void sampleC() {
        BigDecimal q = dec("6"), u = dec("120"), s = dec("5"), i = dec("40");
        assertEquals(0, dec("41").compareTo(
                PurchaseSuggestionService.targetStock(u, s, span(2))));
        // 目标库存 41 < Q+I = 46，因此不需要新增总量；但这不代表不会先缺货
        assertEquals(0, BigDecimal.ZERO.compareTo(
                PurchaseSuggestionService.suggestionQuantity(u, q, s, i, span(2))));
    }

    @Test
    @DisplayName("建议量向上取整到 0.001，不向下取整")
    void roundUp() {
        // U=1、L+T=1、S=Q=I → N = 1，R 应为 0.034 而不是 0.033
        BigDecimal r = PurchaseSuggestionService.suggestionQuantity(
                dec("1"), dec("0"), dec("0"), dec("0"), 1);
        assertEquals(0, dec("0.034").compareTo(r));
    }

    @Test
    @DisplayName("U=0 时退化为 max(0, S−Q−I)，仍扣有效在途")
    void noSalesBranch() {
        assertEquals(0, dec("15").compareTo(
                PurchaseSuggestionService.suggestionQuantity(
                        dec("0"), dec("5"), dec("20"), dec("0"), 12)));
        assertEquals(0, dec("0").compareTo(
                PurchaseSuggestionService.suggestionQuantity(
                        dec("0"), dec("5"), dec("20"), dec("15"), 12)));
    }

    @Test
    @DisplayName("库存与在途充足时建议量为 0，不出现负数")
    void neverNegative() {
        assertEquals(0, BigDecimal.ZERO.compareTo(
                PurchaseSuggestionService.suggestionQuantity(
                        dec("10"), dec("500"), dec("20"), dec("0"), 12)));
    }

    @Test
    @DisplayName("循环小数场景：U 除不尽时仍按分子式取整")
    void repeatingDecimal() {
        // U=100, L+T=12, S=10, Q=0, I=0 → N = 1200 + 300 = 1500 → R = 50
        assertEquals(0, dec("50").compareTo(
                PurchaseSuggestionService.suggestionQuantity(
                        dec("100"), dec("0"), dec("10"), dec("0"), 12)));
        // U=50, L+T=7, S=0, Q=0, I=0 → N = 350 → R = 11.667（向上取整的最后一位是 7）
        assertEquals(0, dec("11.667").compareTo(
                PurchaseSuggestionService.suggestionQuantity(
                        dec("50"), dec("0"), dec("0"), dec("0"), 7)));
    }
}
