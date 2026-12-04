/**
 * 金额计算：与后端 MoneyUtils 完全同口径 —— 先逐行 HALF_UP 保留两位，再求和（方案 §5.1、§6.7）。
 *
 * 为什么要专门写一套：JS 浮点直接 `Math.round(1.005 * 100) / 100` 得到 1.00，
 * 因为 1.005 在二进制下是 1.00499999...，与 Java `BigDecimal.setScale(2, HALF_UP)` 的 1.01 不一致。
 * 这里把"数量（3 位小数）"换算成整数毫、"单价（2 位小数）"换算成分，
 * 用整数乘法得到 10^-5 元为单位的乘积，再对 /1000 做四舍五入，彻底绕开浮点误差。
 */

/** 数量保留 3 位小数的换算基数 */
const QTY_SCALE = 1000
/** 单价保留 2 位小数的换算基数 */
const PRICE_SCALE = 100

/**
 * 单行明细金额（元，两位小数），与后端 line_amount 一致。
 *
 * @param quantity 数量
 * @param unitPrice 单价
 */
export function lineAmount(quantity: unknown, unitPrice: unknown): number {
  const qtyMilli = Math.round((Number(quantity) || 0) * QTY_SCALE)
  const priceCent = Math.round((Number(unitPrice) || 0) * PRICE_SCALE)
  // 乘积单位是 10^-5 元；非负数下 (raw + 500) 整除 1000 即为 HALF_UP 到分
  const raw = qtyMilli * priceCent
  return Math.floor((raw + 500) / 1000) / 100
}

/**
 * 单据总额（元），等于各明细金额之和，与后端 total_amount 一致。
 * 注意不能写成"先算总和再舍入"，那样会与逐行舍入的结果产生 1 分钱差异。
 */
export function totalAmount(items: Array<{ quantity?: unknown; unitPrice?: unknown }>): number {
  const cents = items.reduce((sum, it) => sum + Math.round(lineAmount(it.quantity, it.unitPrice) * 100), 0)
  return cents / 100
}

/** 金额展示：固定两位小数 */
export function formatMoney(value: number): string {
  return value.toFixed(2)
}
