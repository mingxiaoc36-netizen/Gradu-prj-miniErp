/**
 * AI 识别结果回填工具：把后端返回的字段合并进表单。
 *
 * 规则：
 * ① 只填空白字段（null / undefined / 空字符串），不覆盖用户已填内容；
 * ② 只接受表单里已存在的键，防止模型返回无关键污染表单；
 * ③ 价格等数字字段默认值为 0，可通过 zeroAsBlankKeys 指定"0 也视为空白"。
 *
 * @param form           目标表单对象（通常是 reactive）
 * @param fields         AI 识别出的字段
 * @param zeroAsBlankKeys 值为 0 时也允许回填的字段名
 * @returns 实际填入的字段数量
 */
export function applyExtractedFields(
  form: Record<string, any>,
  fields: Record<string, any>,
  zeroAsBlankKeys: string[] = [],
) {
  let applied = 0
  Object.entries(fields || {}).forEach(([key, value]) => {
    if (value === null || value === undefined || value === '') return
    // 表单不存在的键直接忽略，避免 AI 返回的多余字段进入提交体
    if (!(key in form)) return
    const current = form[key]
    const isBlank =
      current === null ||
      current === undefined ||
      current === '' ||
      (zeroAsBlankKeys.includes(key) && Number(current) === 0)
    if (isBlank) {
      form[key] = value
      applied += 1
    }
  })
  return applied
}
