package com.warehouse.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 金额计算工具：统一"逐行四舍五入后再求和"的口径（方案 §5.1、§6.7）。
 *
 * <p>为什么必须统一：明细金额与单据总额如果用不同口径计算，会出现"明细列相加 ≠ 合计"、
 * 以及库中 {@code SUM(line_amount) ≠ total_amount} 的情况。例如两行都是 0.335 × 3.00：
 * 逐行舍入得 1.01 + 1.01 = 2.02，而先求和再舍入得 2.010 → 2.01。方案明确规定前者，
 * 因此所有金额都必须经由本类计算，避免各处各写一套 setScale。</p>
 */
public final class MoneyUtils {

    /** 金额保留两位小数 */
    private static final int AMOUNT_SCALE = 2;

    private MoneyUtils() {
    }

    /**
     * 单行明细金额 = 数量 × 单价，按 HALF_UP 保留两位。
     *
     * @param quantity 数量，允许为空（按 0 处理）
     * @param unitPrice 单价，允许为空（按 0 处理）
     * @return 保留两位小数的明细金额
     */
    public static BigDecimal line(BigDecimal quantity, BigDecimal unitPrice) {
        if (quantity == null || unitPrice == null) {
            return BigDecimal.ZERO.setScale(AMOUNT_SCALE);
        }
        return quantity.multiply(unitPrice).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * 单据总额 = 各明细金额之和。明细已逐行舍入，此处只做加法，不再二次舍入，
     * 否则又会退化成"先求和再舍入"的错误口径。
     *
     * @param lines 已逐行舍入的明细金额
     * @return 单据总额
     */
    public static BigDecimal sum(List<BigDecimal> lines) {
        BigDecimal total = BigDecimal.ZERO.setScale(AMOUNT_SCALE);
        if (lines == null) {
            return total;
        }
        for (BigDecimal line : lines) {
            if (line != null) {
                total = total.add(line);
            }
        }
        return total;
    }
}
