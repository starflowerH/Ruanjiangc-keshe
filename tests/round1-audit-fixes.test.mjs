import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { formatTime, resolveAssetUrl, formatCategoryLabel, formatIdentityName } from '../src/utils/format.js'
import { sanitizeRequestData } from '../src/utils/request-params.js'

const read = (path) => readFileSync(new URL(`../${path}`, import.meta.url), 'utf8')

// ============ 运行时工具函数单测 ============

test('formatTime handles space-separated datetime safely without NaN', () => {
  const result = formatTime('2025-03-15 08:30:00')
  assert.equal(result, '3月15日')
  assert.doesNotMatch(result, /NaN/)

  const isoResult = formatTime('2025-11-02T14:20:00')
  assert.equal(isoResult, '11月2日')
  assert.equal(formatTime(''), '')
  assert.equal(formatTime(null), '')
})

test('resolveAssetUrl prefixes backend relative paths and preserves absolute/static paths', () => {
  assert.equal(resolveAssetUrl('/logo/181.png'), 'https://hynu.site/logo/181.png')
  assert.equal(resolveAssetUrl('/uploads/avatar.jpg'), 'https://hynu.site/uploads/avatar.jpg')
  assert.equal(resolveAssetUrl('/static/images/default-avatar.png'), '/static/images/default-avatar.png')
  assert.equal(resolveAssetUrl('https://cdn.example.com/a.png'), 'https://cdn.example.com/a.png')
  assert.equal(resolveAssetUrl('wxfile://tmp_123.png'), 'wxfile://tmp_123.png')
  assert.equal(resolveAssetUrl(''), '')
})

test('formatCategoryLabel and formatIdentityName return readable labels', () => {
  assert.equal(formatCategoryLabel('major'), '专业选择')
  assert.equal(formatCategoryLabel('admission'), '报考咨询')
  assert.equal(formatCategoryLabel('unknown'), '校园讨论')
  assert.equal(formatIdentityName('张三', 'student'), '张三-高中生')
  assert.equal(formatIdentityName('李四', 'volunteer'), '李四-大学生')
})

// ============ 第一轮前端关键 Bug 修复回归契约 ============

test('StudentForumPrototype defaults to all tab and campus tab filters by universityName', () => {
  const source = read('src/components/StudentForumPrototype.vue')
  assert.match(source, /const active = ref\('all'\)/)
  assert.match(source, /if \(active\.value === 'campus'\) \{\s*return posts\.value\.filter\(post => Boolean\(post\.universityName\)/)
  assert.match(source, /if \(active\.value === 'saved'\) \{\s*return favoritePosts\.value/)
})

test('VolunteerCommunityPrototype supports real clipboard copy, captain contact saving, and comment report fields', () => {
  const source = read('src/components/VolunteerCommunityPrototype.vue')
  assert.match(source, /uni\.setClipboardData\(/)
  assert.match(source, /updateCaptainContact\(/)
  assert.match(source, /targetType:\s*'comment',[\s\S]*commentId:\s*commentReportTarget\.value\.id/)
  assert.match(source, /getReceivedQuestions/)
  assert.match(source, /openPromotionManage/)
})

test('university detail renders banner, gallery preview, admission policy and keeps fallback scoreLines', () => {
  const source = read('src/pages/common/university-detail.vue')
  assert.match(source, /resolveAssetUrl\(detail\.logoUrl \|\| ''\)/)
  assert.match(source, /uni\.previewImage\(/)
  assert.match(source, /university\.admissionPolicy/)
  assert.match(source, /if \(Array\.isArray\(lines\) && lines\.length > 0\)/)
})

test('edit-profile submits student highSchoolId and hides loading before toast', () => {
  const source = read('src/pages/common/edit-profile.vue')
  assert.match(source, /if \(currentRole\.value === 'student' && form\.highSchoolId\)[\s\S]*updates\.highSchoolId = form\.highSchoolId/)
  assert.match(source, /uniApi\.hideLoading\(\)\s*\n\s*uniApi\.showToast\(/)
})

test('forum-moderation registers uni-app onReachBottom lifecycle and confirms mute penalty', () => {
  const source = read('src/pages/volunteer/forum-moderation.vue')
  assert.match(source, /import \{ onShow, onReachBottom \} from '@dcloudio\/uni-app'/)
  assert.match(source, /onReachBottom\(\(\) => \{\s*load\(false\)\s*\}\)/)
  assert.match(source, /确认成立并禁言/)
})

test('team-manage parses picker index as Number and defines standalone picker styles', () => {
  const source = read('src/pages/teacher/team-manage.vue')
  assert.match(source, /const index = Number\(e\.detail\.value\)/)
  assert.match(source, /\.team-manage__picker\s*\{/)
})

test('HighSchoolSearch and UniversitySearch clean up keyboard listeners with offKeyboardHeightChange', () => {
  for (const p of ['src/components/HighSchoolSearch.vue', 'src/components/UniversitySearch.vue']) {
    const source = read(p)
    assert.match(source, /uni\.offKeyboardHeightChange\?\.\(kbHandler\)/)
    assert.match(source, /keyboardHeight\.value > 0 \? \{ paddingBottom:/)
  }
})

test('audit-list wraps action buttons and styles modal button text properly', () => {
  const source = read('src/pages/admin/audit-list.vue')
  assert.match(source, /\.audit-card__hs-actions\s*\{[\s\S]*flex-wrap:\s*wrap/)
  assert.match(source, /&--save\s*\{[\s\S]*\.hs-modal-btn__text\s*\{\s*color:\s*#fff;/)
})

test('notifications page supports post and appeal deep links plus mark-all-read', () => {
  const source = read('src/pages/student/notifications.vue')
  assert.match(source, /markAllAsRead/)
  assert.match(source, /item\.sourceType === 'post'/)
  assert.match(source, /item\.sourceType === 'appeal'/)
})

// ============ 第二轮实机接口故障回归防护 ============

test('sanitizeRequestData strips undefined/null literals from GET query params while preserving POST nulls', () => {
  assert.deepEqual(
    sanitizeRequestData('GET', {
      page: 1,
      size: 20,
      authorType: undefined,
      universityId: null,
      category: 'undefined',
      keyword: '',
      sort: 'latest'
    }),
    { page: 1, size: 20, keyword: '', sort: 'latest' }
  )
  assert.equal(sanitizeRequestData('GET', { universityId: undefined, category: 'null' }), undefined)
  assert.deepEqual(
    sanitizeRequestData('POST', { title: '测试', targetVolunteerId: null, universityId: undefined }),
    { title: '测试', targetVolunteerId: null }
  )
})

test('request layer sanitizes params and StudentForumPrototype avoids leaking undefined or guest 403/404 calls', () => {
  const apiIndex = read('src/api/index.js')
  assert.match(apiIndex, /sanitizeRequestData\(method, options\.data\)/)
  assert.doesNotMatch(apiIndex, /import\.meta|process\.env/)

  const forum = read('src/components/StudentForumPrototype.vue')
  assert.match(forum, /onShow\(\(\) => \{ if \(!props\.detailId\) loadForum\(true\) \}\)/)
  assert.match(forum, /Object\.fromEntries\(\s*Object\.entries\(rawParams\)\.filter/)
  assert.match(forum, /identityType\.value === 'student' && userStore\.hasBoundIdentity/)

  const community = read('src/components/StudentCommunityPrototype.vue')
  assert.match(community, /userStore\.isLoggedIn && userStore\.isStudent && userStore\.hasBoundIdentity/)
})

// ============ 第三轮：帖子审核开关、本人审核放开与全端输入框/排版防护 ============

test('admin pages expose persistent forum post audit toggle wired to backend API', () => {
  const adminApi = read('src/api/admin.js')
  assert.match(adminApi, /getForumAuditConfig[\s\S]*\/api\/admin\/forum\/audit-config/)
  assert.match(adminApi, /updateForumAuditConfig[\s\S]*PUT/)

  const forumApi = read('src/api/forum.js')
  assert.match(forumApi, /getForumAuditConfig[\s\S]*\/api\/forum\/audit-config/)

  for (const p of ['src/pages/admin/dashboard.vue', 'src/pages/volunteer/forum-moderation.vue', 'src/pages/admin/audit-list.vue']) {
    const src = read(p)
    assert.match(src, /postAuditEnabled/)
    assert.match(src, /updateForumAuditConfig/)
  }
})

test('post composers adapt to direct-publish vs audit mode and style textareas with visible borders and border-box', () => {
  const studentForum = read('src/components/StudentForumPrototype.vue')
  assert.match(studentForum, /created\?\.auditStatus === 'APPROVED'/)
  assert.match(studentForum, /\.sheet \.compose-textarea\{[^}]*box-sizing:border-box[^}]*border:2rpx solid/)
  assert.match(studentForum, /class="forum-excerpt"/)

  const volunteerForum = read('src/components/VolunteerCommunityPrototype.vue')
  assert.match(volunteerForum, /created\?\.auditStatus === 'APPROVED'/)
  assert.match(volunteerForum, /<textarea v-model="composeContent" class="compose-textarea"/)
  assert.match(volunteerForum, /<textarea v-model="detailContent" class="compose-textarea"/)
  assert.match(volunteerForum, /\.compose-textarea\{[^}]*box-sizing:border-box[^}]*border:2rpx solid/)

  for (const p of ['src/pages/student/ask-question.vue', 'src/pages/volunteer/answer-question.vue', 'src/pages/volunteer/register.vue', 'src/pages/teacher/promotion.vue', 'src/pages/common/qa-detail.vue']) {
    const src = read(p)
    assert.match(src, /box-sizing:\s*border-box/)
  }
})

// ============ 第四轮：12条讨论无评论根因修复与全业务流回归防护 ============

test('forum posts opened from my-questions route to forum-detail and qa-detail has comment fallback', () => {
  const myQ = read('src/pages/student/my-questions.vue')
  assert.match(myQ, /\/pages\/student\/forum-detail\?id=/)
  assert.match(myQ, /公开帖子/)

  const studentQa = read('src/pages/student/qa-detail.vue')
  assert.match(studentQa, /getComments/)
  assert.match(studentQa, /参与讨论/)
})

test('all three forum detail views flatten nested replies, fix scroll-view flex height, and handle comment load failures', () => {
  const sf = read('src/components/StudentForumPrototype.vue')
  assert.match(sf, /height:\s*0;[^}]*min-height:\s*0/)
  assert.match(sf, /commentLoadError/)
  assert.match(sf, /_rootId/)
  assert.match(sf, /detailSeq/)

  const vc = read('src/components/VolunteerCommunityPrototype.vue')
  assert.match(vc, /height:\s*0;[^}]*min-height:\s*0/)
  assert.match(vc, /flattenCommentTree/)
  assert.match(vc, /commentError/)
  assert.match(vc, /detailSeq/)

  const commonDetail = read('src/pages/common/qa-detail.vue')
  assert.match(commonDetail, /totalCommentCount/)
  assert.match(commonDetail, /descendantsOf/)
})

test('index splash redirects logged-in users on onShow and report.js serializes unhandled rejection objects', () => {
  const indexPage = read('src/pages/index/index.vue')
  assert.match(indexPage, /onShow\(/)
  assert.match(indexPage, /if \(isLoggedIn\.value\)/)

  const reportJs = read('src/utils/report.js')
  assert.match(reportJs, /onUnhandledRejection[\s\S]*serializeField\(res\.reason/)

  const notifications = read('src/pages/student/notifications.vue')
  assert.match(notifications, /item\.sourceType === 'QUESTION'/)
  assert.match(notifications, /item\.sourceType === 'POST'/)
  assert.match(notifications, /item\.sourceType === 'APPEAL'/)
})

test('admin/teacher/volunteer operational pages fix silent errors, highSchoolName display, and stale captain gating', () => {
  const auditList = read('src/pages/admin/audit-list.vue')
  assert.match(auditList, /item\.highSchoolName \|\| item\.targetHighSchoolName/)
  assert.match(auditList, /hsSearchKeyword/)
  assert.match(auditList, /onReachBottom/)
  assert.match(auditList, /formatCategoryLabel\(item\.category\)/)

  const captainContacts = read('src/pages/volunteer/captain-contacts.vue')
  assert.doesNotMatch(captainContacts, /if\s*\(!userStore\.isCaptain\)/)

  const modPage = read('src/pages/volunteer/forum-moderation.vue')
  assert.match(modPage, /showActionSheet[\s\S]*仅撤销处罚/)

  const promotion = read('src/pages/teacher/promotion.vue')
  assert.match(promotion, /@tap="verifyPermissionAndLoad"/)
  assert.match(promotion, /uploadingCount/)

  const teamDetail = read('src/pages/teacher/team-detail.vue')
  assert.match(teamDetail, /缺少有效的队伍ID/)
  assert.match(teamDetail, /当前暂无未组队志愿者可添加/)
})
