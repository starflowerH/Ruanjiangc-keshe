import { BASE_URL } from '../config/env.js'

/**
 * 格式化时间为相对时间（如：5分钟前、2小时前、3天前）
 * 兼容 iOS Safari / 微信小程序（将 YYYY-MM-DD HH:mm:ss 转为标准格式避免 NaN）
 * @param {string|Date} time - 时间字符串或Date对象
 * @returns {string} 相对时间
 */
export function formatTime(time) {
  if (!time) return ''
  let date
  if (time instanceof Date) {
    date = time
  } else {
    const str = String(time).trim()
    // 兼容 "2026-10-27 07:27:44" 和 "2026-10-27T07:27:44"
    const normalized = str.includes('T') ? str : str.replace(/-/g, '/')
    date = new Date(normalized)
    if (isNaN(date.getTime())) {
      date = new Date(str.replace(' ', 'T'))
    }
  }
  if (isNaN(date.getTime())) return String(time).replace('T', ' ').slice(0, 16)

  const now = new Date()
  const diff = now - date

  if (diff < 0) return '刚刚'
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return Math.floor(diff / 60000) + '分钟前'
  if (diff < 86400000) return Math.floor(diff / 3600000) + '小时前'
  if (diff < 604800000) return Math.floor(diff / 86400000) + '天前'
  if (diff < 2592000000) return Math.floor(diff / 604800000) + '周前'

  const month = date.getMonth() + 1
  const day = date.getDate()
  return `${month}月${day}日`
}

/**
 * 解析资源路径：/uploads/... 或 /logo/... 相对路径拼接 BASE_URL，绝对 URL 与 wxfile 原样返回
 */
export function resolveAssetUrl(url) {
  if (!url) return ''
  const str = String(url).trim()
  if (!str) return ''
  if (/^(https?|wxfile|data):/.test(str)) return str
  if (str.startsWith('/static/')) return str
  if (str.startsWith('/')) return BASE_URL + str
  return str
}

/**
 * 格式化论坛分类标识为中文标签
 */
export function formatCategoryLabel(category) {
  const map = {
    admission: '报考咨询',
    major: '专业选择',
    campus: '校园生活',
    study: '学习指导',
    other: '综合讨论'
  }
  return map[category] || '校园讨论'
}

/**
 * 在昵称后追加身份标签：student → -高中生，其余（volunteer 等）→ -大学生
 * @param {string} name 昵称/姓名
 * @param {string} type 身份类型（student/volunteer 等）
 * @returns {string} 带标签的名称
 */
export function formatIdentityName(name, type) {
  const suffix = type === 'student' ? '-高中生' : '-大学生'
  return (name || '匿名用户') + suffix
}
