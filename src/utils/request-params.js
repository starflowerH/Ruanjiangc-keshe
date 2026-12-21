/**
 * 请求参数清洗工具
 *
 * 微信小程序 wx.request 会将 GET/DELETE 对象参数中的 undefined/null
 * 直接序列化为字面量字符串 "undefined"/"null"，触发后端 Spring 类型转换 400。
 * 统一在请求层剔除无效键值，避免业务页面遗漏。
 */
export function sanitizeRequestData(method, data) {
  if (!data || typeof data !== 'object' || Array.isArray(data)) {
    return data
  }
  const upperMethod = String(method || 'GET').toUpperCase()
  const isQueryStyle = upperMethod === 'GET' || upperMethod === 'DELETE'
  const cleaned = {}
  let hasKey = false

  for (const [key, value] of Object.entries(data)) {
    if (value === undefined) continue
    if (isQueryStyle && (value === null || value === 'undefined' || value === 'null')) continue
    cleaned[key] = value
    hasKey = true
  }

  if (isQueryStyle && !hasKey) {
    return undefined
  }
  return cleaned
}
