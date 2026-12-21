<template>
  <view class="student-page">
    <view class="safe-area" />
    <view class="page-top forum-hero"><view><text class="eyebrow">问答广场</text><text class="page-title">看看真实的校园讨论</text><text class="intro">高中生和大学生都可以参与公开回复。</text></view></view>
    <view class="tabs forum-tabs"><text v-for="tab in tabs" :key="tab.key" :class="{ active: active === tab.key }" @tap="switchTab(tab.key)">{{ tab.label }}</text></view>
    <view v-if="active === 'campus'" class="campus-filter"><view class="campus-search"><text class="campus-search-icon">⌕</text><input v-model="schoolSearch" class="campus-search-input" placeholder="搜索大学论坛" confirm-type="search" /></view><view class="campus-chips"><text v-for="school in filteredCampuses" :key="school" :class="{ active: campus === school }" @tap="campus = school">{{ school }}</text></view></view>
    <view v-if="active !== 'saved'" class="forum-subfilters">
      <scroll-view scroll-x class="topic-scroll"><text v-for="item in topicOptions" :key="item.key" class="topic-chip" :class="{ active: selectedCategory === item.key }" @tap="selectCategory(item.key)">{{ item.label }}</text></scroll-view>
      <view class="sort-bar"><text v-for="s in sortOptions" :key="s.key" class="sort-chip" :class="{ active: sortBy === s.key }" @tap="selectSort(s.key)">{{ s.label }}</text></view>
    </view>
    <view class="composer forum-ask" @tap="openComposer"><view><text class="composer-title">想加入讨论？</text><text class="composer-subtitle">发一条公开帖子，让大家一起回复。</text><text class="forum-post-link">＋ 发布帖子</text></view></view>
    <view class="post-list forum-post-list">
      <view v-for="post in visiblePosts" :key="post.id" class="post forum-post" @tap="openPost(post)" @longpress="openPostReport(post)">
        <view class="post-head forum-post-meta">
          <view class="post-author"><text class="author-name">{{ post.authorLabel }}</text><text class="identity-badge" :class="roleClass(post.role)">{{ post.role }}</text><text v-if="post.isFeatured" class="featured-badge">精华</text><text class="forum-school">{{ post.school }}</text></view>
          <text class="favorite" :class="{ saved: saved.has(post.id) }" @tap.stop="toggleSave(post)">{{ saved.has(post.id) ? '★' : '☆' }}</text>
        </view>
        <text class="post-title forum-topic">{{ post.title }}</text>
        <text v-if="post.body && post.body !== post.title" class="forum-excerpt">{{ post.body }}</text>
        <view class="post-footer forum-foot">
          <text class="post-meta">{{ post.time }} · {{ formatCategoryLabel(post.categoryRaw) }}</text>
          <view class="forum-actions"><text>{{ post.comments }} 条讨论</text><text>回复</text></view>
        </view>
      </view>
      <view v-if="loadingPosts && !visiblePosts.length" class="empty">加载讨论中...</view>
      <view v-else-if="loadError && !visiblePosts.length" class="empty">{{ loadError }} <text class="retry-link" @tap="loadForum(true)">重试</text></view>
      <view v-else-if="!visiblePosts.length" class="empty">{{ active === 'saved' ? '你还没有收藏任何帖子' : '这个分区还没有内容' }}</view>
      <view v-if="active !== 'saved' && hasMore && visiblePosts.length" class="load-more" @tap="loadForum(false)"><text>{{ loadingPosts ? '加载中...' : '加载更多讨论' }}</text></view>
    </view>
    <view v-if="composer" class="mask" @tap="closeComposer"><view class="sheet" @tap.stop><view class="sheet-head"><text class="sheet-title">发布公开帖子</text><button class="sheet-close" @tap="closeComposer">关闭</button></view><view class="compose-identity"><text class="identity-label">发帖身份</text><text class="identity-badge" :class="roleClass(activeIdentityLabel)">{{ activeIdentityLabel }}</text></view><UniversitySearch v-if="identityType === 'student'" :selected-id="selectedUniversity?.id" :selected-name="selectedUniversity?.name" :z-index="2200" placeholder="请选择关联大学" @select="onUniversitySelect" /><view class="compose-categories"><text v-for="cat in composeCategories" :key="cat.key" class="compose-cat" :class="{ active: draftCategory === cat.key }" @tap="draftCategory = cat.key">{{ cat.label }}</text></view><text class="compose-field-label">帖子标题</text><input v-model="draftTitle" class="compose-input" placeholder="写一个清晰的标题" maxlength="100" /><text class="compose-field-label">正文内容</text><textarea v-model="draftBody" class="compose-textarea" placeholder="分享你的问题或经验，写得越具体越容易收到高质量回复" maxlength="2000" /><text class="compose-counter">{{ draftBody.length }}/2000 · {{ postAuditEnabled ? '提交后需审核展示' : '当前免审核直接发布' }}</text><button class="primary-button" :disabled="submittingPost" @tap="submitPost">{{ submittingPost ? '提交中...' : (postAuditEnabled ? '提交审核' : '立即发布') }}</button></view></view>

    <view v-if="detailPost" class="discussion-page"><view class="discussion-safe-top" /><view class="discussion-head"><button class="discussion-back" @tap="closeDetail">返回</button><text class="discussion-heading">讨论详情</text><view class="discussion-spacer" /></view><scroll-view scroll-y class="discussion-content"><view class="discussion-inner"><view class="discussion-post"><view class="discussion-author-line"><view class="discussion-avatar">{{ initial(detailPost.author) }}</view><view><text class="discussion-author">{{ detailPost.authorLabel }}</text><view class="author-meta"><text class="identity-badge" :class="roleClass(detailPost.role)">{{ detailPost.role }}</text><text v-if="detailPost.isFeatured" class="featured-badge">精华</text><text>{{ detailPost.school || '校园社区' }}</text><text class="post-time">{{ detailPost.time }}</text></view></view></view><text class="discussion-title">{{ detailPost.title }}</text><text class="discussion-copy">{{ detailPost.body }}</text><view class="discussion-actions"><button class="discussion-action" :class="{ saved: detailPost.liked }" @tap="togglePostLike">♡ {{ detailPost.likes || 0 }}</button><button class="discussion-action" :class="{ saved: saved.has(detailPost.id) }" @tap="toggleSave(detailPost)">{{ saved.has(detailPost.id) ? '已收藏' : '收藏' }}</button><button class="discussion-action" @tap="openDetailReport">🚩 举报</button></view></view><view class="discussion-section-head"><text>全部评论 {{ comments.length }}</text></view><view v-if="loadingComments && !comments.length" class="discussion-empty">加载评论中...</view><view v-else-if="commentLoadError && !comments.length" class="discussion-empty">{{ commentLoadError }} <text class="retry-link" @tap="reloadComments">重试</text></view><view v-else-if="comments.length" class="discussion-comments"><view v-for="comment in topLevelComments" :key="comment.id" class="comment-thread"><view class="comment-row" @longpress="openCommentReport(comment)"><view class="comment-avatar">{{ initial(commentName(comment)) }}</view><view class="comment-main"><view class="comment-author-line"><text class="comment-author">{{ commentName(comment) }}</text><text class="identity-badge" :class="roleClass(commentRole(comment))">{{ commentRole(comment) }}</text></view><text class="comment-copy"><text v-if="comment.parentUserName" class="reply-prefix">回复 @{{ comment.parentUserName }}：</text>{{ comment.content || comment.text || '' }}</text><view class="comment-foot"><text class="comment-meta">{{ formatTime(comment.createdAt || comment.time) || '刚刚' }}</text><text class="comment-action" @tap="replyTo(comment)">回复</text><text class="comment-action" @tap="openCommentReport(comment)">举报</text><text class="like-action" :class="{ liked: comment.liked }" @tap.stop="likeComment(comment)">♡ {{ comment.likeCount || comment.likes || 0 }}</text></view></view></view><view v-if="repliesOf(comment).length" class="reply-summary" @tap="toggleReplies(comment.id)"><view class="reply-line" /><text>{{ expandedReplies[comment.id] ? '收起' : '展开' }} {{ repliesOf(comment).length }} 条回复</text><text class="reply-chevron">⌄</text></view><view v-if="expandedReplies[comment.id]" class="nested-comments"><view v-for="reply in repliesOf(comment)" :key="reply.id" class="comment-row" @longpress="openCommentReport(reply)"><view class="comment-avatar reply-avatar">{{ initial(commentName(reply)) }}</view><view class="comment-main"><view class="comment-author-line"><text class="comment-author">{{ commentName(reply) }}</text><text class="identity-badge" :class="roleClass(commentRole(reply))">{{ commentRole(reply) }}</text></view><text class="comment-copy"><text class="reply-prefix">回复 @{{ reply.parentUserName || commentName(comment) }}：</text>{{ reply.content || reply.text || '' }}</text><view class="comment-foot"><text class="comment-meta">{{ formatTime(reply.createdAt || reply.time) || '刚刚' }}</text><text class="comment-action" @tap="replyTo(reply)">回复</text><text class="comment-action" @tap="openCommentReport(reply)">举报</text><text class="like-action" :class="{ liked: reply.liked }" @tap.stop="likeComment(reply)">♡ {{ reply.likeCount || reply.likes || 0 }}</text></view></view></view></view></view></view><view v-else class="discussion-empty">暂时还没有评论，来发表第一条回复。</view></view></scroll-view><view class="reply-bar"><view v-if="replyTarget" class="reply-target"><text>回复 @{{ commentName(replyTarget) }}</text><text class="reply-cancel" @tap="replyTarget = null">取消</text></view><view class="identity-picker"><text class="identity-label">本次发言身份</text><text class="identity-badge" :class="roleClass(activeIdentityLabel)">{{ activeIdentityLabel }}</text></view><view class="reply-row"><input v-model="replyContent" class="reply-input" :placeholder="replyTarget ? '写下你的回复' : '友善交流，留下你的想法'" /><button class="reply-button" :disabled="submittingReply" @tap="submitReply">发送</button></view></view></view>

    <view v-if="reportTarget" class="report-mask" @tap="reportTarget = null"><view class="report-sheet" @tap.stop><view class="sheet-head"><text class="sheet-title">{{ reportTarget.type === 'comment' ? '举报评论' : '举报帖子' }}</text><button class="sheet-close" @tap="reportTarget = null">关闭</button></view><text class="report-hint">请选择举报原因，提交后将交由社区审核。</text><view class="report-reasons"><text v-for="reason in reportReasons" :key="reason" class="report-reason" :class="{ active: reportReason === reason }" @tap="reportReason = reason">{{ reason }}</text></view><textarea v-model="reportDetail" class="report-textarea" placeholder="可补充具体情况（选填）" /><button class="danger-button" :disabled="submittingReport" @tap="submitReport">{{ submittingReport ? '提交中...' : '提交举报' }}</button></view></view>
    <TabBar v-if="!detailPost" currentPath="/pages/student/qa-forum" />
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/store/modules/user'
import TabBar from '@/components/TabBar.vue'
import UniversitySearch from '@/components/UniversitySearch.vue'
import * as qaApi from '@/api/qa'
import * as commentApi from '@/api/comment'
import * as forumApi from '@/api/forum'
import * as studentApi from '@/api/student'
import { formatTime, formatCategoryLabel, formatIdentityName } from '@/utils/format'
import { safeNavigateBack } from '@/utils/nav'

const tabs = [
  { key: 'all', label: '全部' },
  { key: 'university', label: '大学生说' },
  { key: 'student', label: '高中生说' },
  { key: 'campus', label: '大学论坛' },
  { key: 'saved', label: '收藏' }
]
const topicOptions = [
  { key: 'all', label: '全部分类' },
  { key: 'admission', label: '报考咨询' },
  { key: 'major', label: '专业选择' },
  { key: 'campus', label: '校园生活' },
  { key: 'study', label: '学习指导' },
  { key: 'other', label: '其他' }
]
const composeCategories = topicOptions.filter(item => item.key !== 'all')
const sortOptions = [
  { key: 'latest', label: '最新' },
  { key: 'heat', label: '最热' },
  { key: 'featured', label: '精华优先' }
]
const reportReasons = ['不当言论', '虚假信息', '广告骚扰', '其他']
const props = defineProps({ detailId: { type: [String, Number], default: '' } })
const userStore = useUserStore()
const active = ref('all')
const selectedCategory = ref('all')
const sortBy = ref('latest')
const campus = ref('全部高校')
const schoolSearch = ref('')
const posts = ref([])
const favoritePosts = ref([])
const saved = ref(new Set())
const comments = ref([])
const mySchool = ref('')
const page = ref(1)
const hasMore = ref(true)
const loadingPosts = ref(false)
const loadError = ref('')
let requestSeq = 0
const PAGE_SIZE = 20

const detailPost = ref(null)
const loadingComments = ref(false)
const commentLoadError = ref('')
let detailSeq = 0
const composer = ref(false)
const postAuditEnabled = ref(true)
const draftTitle = ref('')
const draftBody = ref('')
const draftCategory = ref('admission')
const selectedUniversity = ref(null)
const submittingPost = ref(false)
const replyContent = ref('')
const replyTarget = ref(null)
const submittingReply = ref(false)
const expandedReplies = ref({})
const reportTarget = ref(null)
const reportReason = ref(reportReasons[0])
const reportDetail = ref('')
const submittingReport = ref(false)

// 身份以当前微信身份为准。userInfo.userType 是后端 JWT 的来源，优先于
// 可能残留的 userRole，避免志愿者切回高中生页面后被错误显示成高中生。
const identityType = computed(() => {
  const infoType = String(userStore.userInfo?.userType || '').toLowerCase()
  if (infoType === 'volunteer' || infoType === 'student') return infoType
  const role = String(userStore.userRole || '').toLowerCase()
  return role === 'volunteer' || role === 'student' ? role : ''
})
const activeIdentity = computed(() => identityType.value === 'volunteer' ? '志愿者' : identityType.value === 'student' ? '高中生' : '')
const activeIdentityLabel = computed(() => activeIdentity.value || '未认证')
const campuses = computed(() => ['全部高校', ...new Set(posts.value.map(post => post.universityName).filter(Boolean))])
const filteredCampuses = computed(() => {
  const keyword = schoolSearch.value.trim().toLowerCase()
  return campuses.value.filter(school => school === '全部高校' || !keyword || school.toLowerCase().includes(keyword))
})
const visiblePosts = computed(() => {
  if (active.value === 'saved') {
    return favoritePosts.value.filter(post => saved.value.has(post.id))
  }
  if (active.value === 'campus') {
    return posts.value.filter(post => Boolean(post.universityName) && (campus.value === '全部高校' || post.universityName === campus.value))
  }
  return posts.value
})
const commentIdSet = computed(() => new Set(comments.value.map(c => String(c.id))))
const topLevelComments = computed(() => comments.value.filter(comment => {
  const pid = comment.parentId || comment.parentCommentId
  return !pid || !commentIdSet.value.has(String(pid))
}))

onShow(() => { if (!props.detailId) loadForum(true) })
watch(() => props.detailId, id => { if (id) openPost({ id: Number(id) }) }, { immediate: true })

function rows(result) { return result?.records || result?.data?.records || result?.data || result || [] }
function flattenComments(items) {
  const output = []
  const visit = (list, rootId = null) => (Array.isArray(list) ? list : []).forEach(item => {
    const { children, ...comment } = item || {}
    const effectiveRootId = rootId ?? comment.id
    output.push({ ...comment, _rootId: effectiveRootId })
    visit(children, effectiveRootId)
  })
  visit(items, null)
  return output
}
function initial(value) { return String(value || '匿').slice(0, 1) }
function roleClass(role) { return role === '大学生' ? 'role-university' : role === '志愿者' ? 'role-volunteer' : role === '大学论坛' ? 'role-campus' : role === '管理员' ? 'role-campus' : 'role-student' }
function commentName(comment) { return comment.authorName || comment.userName || comment.nickname || comment.author || '匿名用户' }
function displayRole(value) { const key = String(value || '').toLowerCase(); return key === 'volunteer' || key === '志愿者' ? '志愿者' : key === 'university' || key === 'university_student' || key === '大学生' ? '大学生' : key === 'admin' || key === '管理员' ? '管理员' : key === 'forum' || key === 'campus' || key === '大学论坛' ? '大学论坛' : key === 'student' || key === 'high_school_student' || key === '高中生' ? '高中生' : '身份待确认' }
function commentRole(comment) { return displayRole(comment.identityLabel || comment.authorType || comment.userType || comment.role) }
function normalize(item) {
  const rawRole = item.authorType || item.authorRole || item.userType || item.role
  const role = displayRole(rawRole)
  const author = item.authorName || item.askerName || item.userName || '匿名用户'
  const authorTypeKey = String(rawRole || '').toLowerCase() === 'student' ? 'student' : 'volunteer'
  return {
    id: item.id || item.qaId || item.postId,
    author,
    authorLabel: formatIdentityName(item.askerName || author, authorTypeKey),
    authorType: authorTypeKey,
    role,
    universityId: item.universityId || null,
    universityName: item.universityName || '',
    school: item.universityName || item.askerHighSchool || item.highSchoolName || item.schoolName || '',
    title: item.title || item.questionTitle || item.question || '未命名帖子',
    body: item.questionContent || item.content || item.summary || '',
    time: formatTime(item.askedAt || item.createdAt || item.time) || '刚刚',
    comments: item.commentCount ?? item.answerCount ?? 0,
    likes: item.likeCount || 0,
    liked: Boolean(item.liked),
    isFeatured: Number(item.isFeatured) === 1,
    categoryRaw: item.category || 'other'
  }
}

function switchTab(key) {
  if (active.value === key) return
  active.value = key
  if (key === 'saved') {
    loadFavorites()
  } else {
    loadForum(true)
  }
}

function selectCategory(key) {
  if (selectedCategory.value === key) return
  selectedCategory.value = key
  loadForum(true)
}

function selectSort(key) {
  if (sortBy.value === key) return
  sortBy.value = key
  loadForum(true)
}

async function loadFavorites() {
  if (!userStore.isLoggedIn || !userStore.hasBoundIdentity) {
    favoritePosts.value = []
    saved.value = new Set()
    return
  }
  try {
    const list = rows(await qaApi.getMyFavorites({ page: 1, size: 100 })).map(normalize).filter(item => item.id)
    favoritePosts.value = list
    saved.value = new Set(list.map(item => item.id))
  } catch (error) {
    favoritePosts.value = []
  }
}

async function loadForum(reset = true) {
  if (!reset && (loadingPosts.value || !hasMore.value)) return
  const seq = ++requestSeq
  loadingPosts.value = true
  loadError.value = ''
  const targetPage = reset ? 1 : page.value
  const rawParams = {
    page: targetPage,
    size: PAGE_SIZE,
    authorType: active.value === 'student' ? 'student' : active.value === 'university' ? 'volunteer' : undefined,
    universityId: undefined,
    category: selectedCategory.value !== 'all' ? selectedCategory.value : undefined,
    sort: sortBy.value
  }
  const params = Object.fromEntries(
    Object.entries(rawParams).filter(([, value]) => value !== undefined && value !== null && value !== '')
  )
  try {
    const data = await qaApi.getForumPosts(params)
    if (seq !== requestSeq) return
    const list = rows(data).map(normalize).filter(item => item.id)
    posts.value = reset ? list : [...posts.value, ...list]
    hasMore.value = list.length >= PAGE_SIZE
    page.value = targetPage + 1
  } catch (error) {
    if (seq !== requestSeq) return
    loadError.value = error?.message || '加载帖子失败'
  } finally {
    if (seq === requestSeq) loadingPosts.value = false
  }
  if (reset && userStore.isLoggedIn) {
    if (identityType.value === 'student' && userStore.hasBoundIdentity) {
      try { const info = await studentApi.getMyInfo(); mySchool.value = info?.highSchoolName || '' } catch (error) { mySchool.value = '' }
    }
    if (userStore.hasBoundIdentity) {
      await loadFavorites()
    }
  }
}

async function toggleSave(post) {
  if (!userStore.isLoggedIn) return uni.navigateTo({ url: '/pages/common/login?role=student' })
  try {
    const res = await qaApi.toggleFavorite(post.id)
    const next = new Set(saved.value)
    const isFav = res?.favorited !== undefined ? Boolean(res.favorited) : !next.has(post.id)
    isFav ? next.add(post.id) : next.delete(post.id)
    saved.value = next
    if (isFav && !favoritePosts.value.some(p => p.id === post.id)) {
      favoritePosts.value = [post, ...favoritePosts.value]
    }
    uni.showToast({ title: isFav ? '已收藏' : '已取消收藏', icon: 'none' })
  } catch (error) {
    uni.showToast({ title: error?.message || '收藏操作失败', icon: 'none' })
  }
}

async function openComposer() {
  if (!userStore.isLoggedIn) return uni.navigateTo({ url: '/pages/common/login?role=student' })
  if (!identityType.value || !userStore.hasBoundIdentity) return uni.showToast({ title: '请先完成身份认证', icon: 'none' })
  composer.value = true
  try {
    const cfg = await forumApi.getForumAuditConfig()
    if (cfg && typeof cfg.postAuditEnabled === 'boolean') postAuditEnabled.value = cfg.postAuditEnabled
  } catch (e) {}
}
function closeComposer() { composer.value = false; draftTitle.value = ''; draftBody.value = ''; selectedUniversity.value = null }
function onUniversitySelect(university) { selectedUniversity.value = university }

async function submitPost() {
  if (submittingPost.value) return
  if (!identityType.value || !userStore.hasBoundIdentity) return uni.showToast({ title: '请先完成身份认证', icon: 'none' })
  if (identityType.value === 'student' && !selectedUniversity.value) return uni.showToast({ title: '请选择关联大学', icon: 'none' })
  if (!draftTitle.value.trim() || !draftBody.value.trim()) return uni.showToast({ title: '请填写标题和内容', icon: 'none' })
  submittingPost.value = true
  try {
    const created = await qaApi.submitQuestion({
      title: draftTitle.value.trim(),
      questionContent: draftBody.value.trim(),
      category: draftCategory.value || 'other',
      targetVolunteerId: null,
      universityId: identityType.value === 'volunteer' ? userStore.userInfo?.universityId || null : selectedUniversity.value?.id || null
    })
    closeComposer()
    await loadForum(true)
    const published = created?.auditStatus === 'APPROVED' || Number(created?.isPublic) === 1
    uni.showToast({
      title: published ? '发布成功' : '已提交，审核通过后展示',
      icon: published ? 'success' : 'none',
      duration: 2500
    })
  } catch (error) {
    uni.showToast({ title: error?.message || '发布失败', icon: 'none', duration: 2500 })
  } finally {
    submittingPost.value = false
  }
}

async function openPost(post) {
  const seq = ++detailSeq
  detailPost.value = post
  comments.value = []
  expandedReplies.value = {}
  loadingComments.value = true
  commentLoadError.value = ''
  try {
    const detail = await qaApi.getQADetail(post.id)
    if (seq !== detailSeq) return
    const detailData = detail?.data || detail
    detailPost.value = { ...post, ...normalize(detailData) }
    if (detailData?.favorited !== undefined && detailPost.value?.id) {
      const next = new Set(saved.value)
      if (detailData.favorited) next.add(detailPost.value.id)
      else next.delete(detailPost.value.id)
      saved.value = next
    }
  } catch (error) {}
  await fetchDetailComments(post.id, seq)
}

async function fetchDetailComments(postId, seq = detailSeq) {
  loadingComments.value = true
  commentLoadError.value = ''
  try {
    const list = flattenComments(rows(await commentApi.getComments(postId)))
    if (seq !== detailSeq) return
    comments.value = list
    syncPostCommentCount(postId, list.length)
  } catch (error) {
    if (seq !== detailSeq) return
    comments.value = []
    commentLoadError.value = error?.message || '评论加载失败'
  } finally {
    if (seq === detailSeq) loadingComments.value = false
  }
}

function reloadComments() {
  if (detailPost.value?.id) fetchDetailComments(detailPost.value.id, detailSeq)
}

function syncPostCommentCount(postId, count) {
  const idStr = String(postId)
  posts.value = posts.value.map(p => String(p.id) === idStr ? { ...p, comments: count } : p)
  favoritePosts.value = favoritePosts.value.map(p => String(p.id) === idStr ? { ...p, comments: count } : p)
  if (detailPost.value && String(detailPost.value.id) === idStr) {
    detailPost.value = { ...detailPost.value, comments: count }
  }
}

function closeDetail() {
  detailSeq++
  detailPost.value = null
  replyTarget.value = null
  replyContent.value = ''
  if (props.detailId) safeNavigateBack('/pages/student/qa-forum')
}
function repliesOf(comment) {
  const rootId = String(comment.id)
  return comments.value.filter(item => String(item.id) !== rootId && String(item._rootId || item.parentId || item.parentCommentId || '') === rootId)
}
function toggleReplies(id) { expandedReplies.value = { ...expandedReplies.value, [id]: !expandedReplies.value[id] } }
function replyTo(comment) { replyTarget.value = comment }

async function submitReply() {
  if (submittingReply.value) return
  if (!userStore.isLoggedIn) return uni.navigateTo({ url: '/pages/common/login?role=student' })
  if (!identityType.value || !userStore.hasBoundIdentity) return uni.showToast({ title: '请先完成身份认证', icon: 'none' })
  if (!detailPost.value || !replyContent.value.trim()) return uni.showToast({ title: '请输入回复内容', icon: 'none' })
  submittingReply.value = true
  try {
    await commentApi.addComment({
      postId: Number(detailPost.value.id),
      content: replyContent.value.trim(),
      parentId: replyTarget.value?.id ? Number(replyTarget.value.id) : null
    })
    replyContent.value = ''
    replyTarget.value = null
    comments.value = flattenComments(rows(await commentApi.getComments(detailPost.value.id)))
    syncPostCommentCount(detailPost.value.id, comments.value.length)
  } catch (error) {
    uni.showToast({ title: error?.message || '回复失败', icon: 'none', duration: 2500 })
  } finally {
    submittingReply.value = false
  }
}

async function likeComment(comment) {
  if (!userStore.isLoggedIn) return uni.navigateTo({ url: '/pages/common/login?role=student' })
  try {
    const res = await commentApi.toggleCommentLike(comment.id)
    comment.liked = res?.liked ?? !comment.liked
    comment.likeCount = res?.likeCount ?? Math.max(0, (comment.likeCount || 0) + (comment.liked ? 1 : -1))
  } catch (error) {
    uni.showToast({ title: error?.message || '点赞失败', icon: 'none' })
  }
}

async function togglePostLike() {
  if (!detailPost.value) return
  if (!userStore.isLoggedIn) return uni.navigateTo({ url: '/pages/common/login?role=student' })
  try {
    const res = await qaApi.toggleLike(detailPost.value.id)
    detailPost.value = {
      ...detailPost.value,
      liked: res?.liked !== undefined ? Boolean(res.liked) : !detailPost.value.liked,
      likes: res?.count !== undefined ? Number(res.count) : Number(detailPost.value.likes || 0) + (detailPost.value.liked ? -1 : 1)
    }
  } catch (error) {
    uni.showToast({ title: error?.message || '点赞失败', icon: 'none' })
  }
}

function openPostReport(post) { reportTarget.value = { type: 'post', post }; reportReason.value = reportReasons[0]; reportDetail.value = '' }
// 详情页内的帖子举报入口（列表长按举报在详情页不可用）
function openDetailReport() { if (detailPost.value) openPostReport(detailPost.value) }
function openCommentReport(comment) { reportTarget.value = { type: 'comment', comment }; reportReason.value = reportReasons[0]; reportDetail.value = '' }
async function submitReport() {
  if (!reportTarget.value || submittingReport.value) return
  if (!userStore.isLoggedIn) return uni.navigateTo({ url: '/pages/common/login?role=student' })
  submittingReport.value = true
  try {
    await forumApi.reportPost({
      postId: detailPost.value?.id || reportTarget.value.post?.id,
      targetType: reportTarget.value.type,
      ...(reportTarget.value.comment?.id ? { commentId: reportTarget.value.comment.id } : {}),
      reason: reportReason.value,
      detail: reportDetail.value
    })
    reportTarget.value = null
    uni.showToast({ title: '举报已提交', icon: 'success' })
  } catch (error) {
    uni.showToast({ title: error?.message || '举报失败', icon: 'none' })
  } finally {
    submittingReport.value = false
  }
}
</script>

<style lang="scss" scoped>
.role-student{color:#b45309;background:#fef3c7}.role-university{color:#2879e8;background:#edf5ff}.role-volunteer{color:#087a6d;background:#e6f7f4}.role-campus{color:#87631a;background:#fff5de}
.featured-badge{padding:2rpx 10rpx;border-radius:6rpx;color:#9a3412;background:#ffedd5;font-size:20rpx;font-weight:700}
.student-page{min-height:100vh;padding:0 0 160rpx;background:#f2f6fb;color:#1f2937}
.safe-area{height:calc(env(safe-area-inset-top) + 16rpx);min-height:48rpx;background:#fff}
.forum-hero{display:block;margin:0;padding:36rpx 32rpx 28rpx;background:#fff}
.eyebrow{display:block;color:#397cba;font-size:22rpx;font-weight:700}
.page-title{display:block;margin-top:8rpx;font-size:42rpx;font-weight:800}
.intro{display:block;margin-top:12rpx;color:#7b8b99;font-size:24rpx}
.forum-tabs{display:flex;align-items:flex-end;justify-content:space-between;gap:0;padding:0 20rpx;overflow-x:auto;white-space:nowrap;background:#fff;border-bottom:1rpx solid #edf2f6}
.forum-tabs text{position:relative;display:flex;align-items:center;justify-content:center;flex:none;box-sizing:border-box;min-width:120rpx;min-height:82rpx;padding:0 12rpx;color:#74869a;font-size:25rpx}
.forum-tabs text.active{color:#397cba;font-weight:800}
.forum-tabs text.active:after{position:absolute;right:20rpx;bottom:0;left:20rpx;height:5rpx;border-radius:5rpx;background:#5b9bd5;content:''}
.forum-subfilters{padding:18rpx 32rpx 6rpx;background:#fff;border-bottom:1rpx solid #edf2f6}
.topic-scroll{white-space:nowrap}
.topic-chip{display:inline-block;margin-right:12rpx;padding:10rpx 20rpx;border-radius:999rpx;color:#60788e;background:#eef4fa;font-size:22rpx}
.topic-chip.active{color:#fff;background:#5b9bd5;font-weight:700}
.sort-bar{display:flex;gap:20rpx;margin-top:14rpx;padding-bottom:10rpx}
.sort-chip{color:#81909d;font-size:22rpx}
.sort-chip.active{color:#2879e8;font-weight:700}
.campus-filter{display:block;padding:18rpx 32rpx 20rpx;background:#fff}
.campus-search{display:flex;align-items:center;box-sizing:border-box;height:72rpx;padding:0 22rpx;border:1rpx solid #d9e5ee;border-radius:12rpx;background:#f6f9fc}
.campus-search-icon{margin-right:12rpx;color:#6e8aa2;font-size:30rpx}
.campus-search-input{flex:1;min-width:0;height:100%;color:#243b53;font-size:25rpx}
.campus-chips{display:flex;gap:14rpx;margin-top:16rpx;overflow-x:auto;white-space:nowrap}
.campus-chips text{flex:none;box-sizing:border-box;min-height:58rpx;padding:13rpx 22rpx;border:1rpx solid transparent;border-radius:29rpx;color:#60788e;background:#eaf2f8;font-size:23rpx}
.campus-chips text.active{border-color:#5b9bd5;color:#2773b8;background:#e2f1fd;font-weight:700}
.forum-ask{margin:20rpx 32rpx 24rpx;padding:32rpx;border-radius:18rpx;background:linear-gradient(135deg,#4889c4,#64a3da);box-shadow:0 8rpx 22rpx rgba(57,124,186,.18);color:#fff}
.composer-title{display:block;font-size:32rpx;font-weight:800;color:#fff}
.composer-subtitle{display:block;margin-top:8rpx;font-size:24rpx;color:#e7f3ff}
.forum-post-link{display:inline-block;margin-top:18rpx;padding:8rpx 22rpx;border-radius:999rpx;background:rgba(255,255,255,.18);color:#fff;font-size:25rpx;font-weight:700}
.forum-post-list{padding:0 32rpx}
.forum-post{margin-bottom:20rpx;padding:28rpx 30rpx;border:1rpx solid #e6eef6;border-radius:18rpx;background:#fff;box-shadow:0 4rpx 16rpx rgba(23,36,58,.04)}
.forum-post-meta{display:flex;align-items:center;justify-content:space-between;gap:12rpx}
.post-author{display:flex;align-items:center;gap:10rpx;flex-wrap:wrap;min-width:0;line-height:1.3}
.author-name{max-width:260rpx;font-size:25rpx;font-weight:700;color:#243b53;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.identity-badge{display:inline-flex;align-items:center;padding:4rpx 10rpx;border-radius:6rpx;font-size:20rpx;font-weight:600;white-space:nowrap}
.forum-school,.post-meta{color:#8a99a6;font-size:22rpx}
.forum-school{color:#7d8c9b;font-size:21rpx;line-height:1.3;word-break:break-all}
.forum-topic{display:block;margin:16rpx 0 10rpx;font-size:30rpx;font-weight:700;line-height:1.48;color:#17243a}
.forum-excerpt{display:-webkit-box;margin-bottom:18rpx;color:#526478;font-size:25rpx;line-height:1.6;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.forum-foot{display:flex;align-items:center;justify-content:space-between;padding-top:16rpx;border-top:1rpx solid #f0f4f8}
.forum-actions{display:flex;gap:24rpx;color:#5c748d;font-size:23rpx}
.favorite{color:#98a6b3;font-size:38rpx;line-height:1}
.favorite.saved{color:#d9a441}
.empty{padding:48rpx 20rpx;text-align:center;color:#8a99a6;font-size:24rpx}
.retry-link{color:#2879e8;margin-left:10rpx;font-weight:700}
.load-more{margin:10rpx 0 28rpx;padding:20rpx;border:1rpx solid #e6eef6;border-radius:14rpx;background:#fff;text-align:center;color:#397cba;font-size:24rpx;font-weight:600}
.discussion-page{position:fixed;z-index:2000;inset:0;display:flex;flex-direction:column;background:#f7fafe}.discussion-safe-top{height:env(safe-area-inset-top);min-height:48rpx;background:#fff}.discussion-head{display:flex;align-items:center;justify-content:space-between;min-height:96rpx;padding:0 32rpx;border-bottom:1rpx solid #e8eef5;background:#fff;font-size:30rpx}.discussion-back,.discussion-spacer{width:104rpx}.discussion-back{box-sizing:border-box;display:flex;align-items:center;justify-content:center;height:62rpx;margin:0;padding:0;border-radius:31rpx;color:#4a5c6e;background:#f1f5f9;font-size:24rpx;font-weight:700;line-height:1}.discussion-back:after{border:0}.discussion-heading{color:#17243a;font-size:30rpx;font-weight:800}.discussion-content{flex:1;height:0;min-height:0;box-sizing:border-box;background:#f7fafe}.discussion-inner{box-sizing:border-box;padding:28rpx 32rpx calc(184rpx + env(safe-area-inset-bottom))}.discussion-post{padding:28rpx;border:1rpx solid #e5eef7;border-radius:18rpx;background:#fff;box-shadow:0 4rpx 14rpx rgba(23,36,58,.04)}.discussion-author-line{display:flex;align-items:center;gap:18rpx}.discussion-avatar{display:flex;align-items:center;justify-content:center;flex:none;width:72rpx;height:72rpx;border-radius:50%;color:#fff;background:#5b9bd5;font-size:25rpx;font-weight:700}.discussion-author{display:block;color:#17243a;font-size:28rpx;font-weight:700;line-height:1.3}.author-meta{display:flex;flex-wrap:wrap;align-items:center;gap:10rpx;margin-top:8rpx;color:#7b8b9c;font-size:22rpx;line-height:1.3}.post-time{color:#9aa7b4}.discussion-title{display:block;margin:22rpx 0 14rpx;color:#17243a;font-size:34rpx;font-weight:800;line-height:1.45}.discussion-copy{display:block;color:#334155;font-size:28rpx;line-height:1.75;white-space:pre-wrap;word-break:break-all}.discussion-actions{display:flex;gap:16rpx;margin-top:26rpx;padding-top:20rpx;border-top:1rpx solid #f0f4f8}.discussion-action{display:flex;align-items:center;justify-content:center;min-width:144rpx;height:66rpx;margin:0;padding:0 22rpx;border:1rpx solid #e2eaf2;border-radius:33rpx;color:#52657e;background:#f8fbfe;font-size:24rpx;line-height:1}.discussion-action:after{border:0}.discussion-action.saved{border-color:#bfd9f8;color:#2879e8;background:#edf5ff}.discussion-section-head{display:flex;align-items:center;justify-content:space-between;margin:30rpx 4rpx 14rpx;color:#17243a;font-size:28rpx;font-weight:700}.discussion-comments{padding:0 24rpx;border:1rpx solid #e5eef7;border-radius:18rpx;background:#fff}.comment-thread{border-bottom:1rpx solid #f0f3f7}.comment-thread:last-child{border-bottom:0}.comment-row{display:flex;position:relative;gap:18rpx;padding:26rpx 0 22rpx}.comment-avatar{display:flex;align-items:center;justify-content:center;flex:none;width:68rpx;height:68rpx;border-radius:50%;color:#fff;background:#68a8de;font-size:24rpx;font-weight:700}.reply-avatar{width:56rpx;height:56rpx;background:#9eb6cf;font-size:21rpx}.comment-main{flex:1;min-width:0}.comment-author-line{display:flex;align-items:center;gap:10rpx}.comment-author{display:block;color:#475569;font-size:25rpx;font-weight:600;line-height:1.25}.comment-copy{display:block;margin-top:10rpx;color:#1e293b;font-size:28rpx;line-height:1.58;word-break:break-all}.comment-foot{display:flex;align-items:center;gap:22rpx;margin-top:14rpx}.comment-meta{color:#94a3b8;font-size:22rpx;line-height:1.2}.comment-action{display:inline-flex;align-items:center;min-height:40rpx;margin:0;padding:0;color:#64748b;font-size:23rpx;line-height:1.2}.like-action{display:inline-flex;align-items:center;justify-content:flex-end;flex:none;margin-left:auto;color:#7b8b9c;font-size:25rpx;line-height:1.2;text-align:right}.like-action.liked{color:#e36b78}.identity-label{color:#64748b;font-size:22rpx;line-height:1.2}.identity-picker{display:flex;align-items:center;gap:10rpx;flex-wrap:wrap;flex:none;width:100%;margin-bottom:10rpx}.reply-prefix{color:#64748b;font-size:26rpx}.reply-summary{display:flex;align-items:center;gap:12rpx;margin:0 0 22rpx 86rpx;color:#64748b;font-size:24rpx}.reply-line{width:34rpx;height:1rpx;background:#d8dde0}.reply-chevron{font-size:29rpx;line-height:1;transform:translateY(-3rpx)}.nested-comments{margin-left:86rpx}.nested-comments .comment-row{padding-top:18rpx}.discussion-empty{padding:48rpx 28rpx;border:1rpx solid #e5eef7;border-radius:18rpx;background:#fff;color:#8c959d;text-align:center}.reply-bar{position:fixed;right:0;bottom:0;left:0;z-index:2001;padding:16rpx 28rpx calc(16rpx + env(safe-area-inset-bottom));border-top:1rpx solid #e5eef7;background:#fff;box-shadow:0 -4rpx 16rpx rgba(23,36,58,.05)}.reply-target{display:flex;align-items:center;justify-content:space-between;height:46rpx;color:#64748b;font-size:23rpx}.reply-cancel{color:#2879e8}.reply-row{display:flex;align-items:center;gap:14rpx}.reply-input{box-sizing:border-box;flex:1;height:76rpx;padding:0 26rpx;border:2rpx solid #d4e1ed;border-radius:38rpx;background:#f8fbfe;color:#17243a;font-size:26rpx}.reply-button{box-sizing:border-box;display:flex;align-items:center;justify-content:center;min-width:110rpx;height:72rpx;margin:0;padding:0 22rpx;border:0;border-radius:36rpx;color:#fff;background:#2879e8;font-size:25rpx;font-weight:700}.reply-button:after{border:0}
</style>

<style lang="scss" scoped>
.mask,.report-mask{position:fixed;top:0;right:0;bottom:0;left:0;z-index:2000;display:flex;align-items:flex-end;background:rgba(22,36,58,.42)}
.sheet,.report-sheet{box-sizing:border-box;width:100%;max-height:84vh;padding:30rpx 32rpx calc(32rpx + env(safe-area-inset-bottom));overflow:auto;border-radius:18rpx 18rpx 0 0;background:#fff}
.sheet-head{display:flex;align-items:center;justify-content:space-between;padding-bottom:24rpx;border-bottom:1rpx solid #e5eaf0}
.sheet-title{color:#17243a;font-size:32rpx;font-weight:800}
.sheet-close{flex:none;width:112rpx;height:64rpx;border:0;border-radius:32rpx;color:#52657e;background:#f2f6fb;font-size:24rpx;font-weight:700;line-height:64rpx}
.sheet-close:after{border:0}
.compose-identity{display:flex;align-items:center;justify-content:space-between;min-height:64rpx;margin-top:20rpx;margin-bottom:16rpx;padding:0 20rpx;border-radius:10rpx;background:#f1f6fa;color:#6f8293;font-size:23rpx}
.compose-categories{display:flex;flex-wrap:wrap;gap:12rpx;margin-top:16rpx}
.compose-cat{padding:10rpx 20rpx;border-radius:999rpx;background:#eef4fa;color:#52657e;font-size:23rpx}
.compose-cat.active{background:#2879e8;color:#fff;font-weight:700}
.compose-field-label{display:block;margin-top:20rpx;margin-bottom:10rpx;color:#334155;font-size:24rpx;font-weight:600}
.sheet .compose-input{box-sizing:border-box;width:100%;height:84rpx;padding:0 24rpx;border:2rpx solid #d4e1ed;border-radius:12rpx;background:#f8fbfe;color:#17243a;font-size:28rpx}
.sheet .compose-textarea{box-sizing:border-box;width:100%;height:260rpx;padding:22rpx 24rpx;border:2rpx solid #d4e1ed;border-radius:12rpx;background:#f8fbfe;color:#17243a;font-size:27rpx;line-height:1.6}
.compose-counter{display:block;margin-top:10rpx;text-align:right;color:#8a99a8;font-size:22rpx}
.sheet .primary-button,.report-sheet .danger-button{display:flex;align-items:center;justify-content:center;width:100%;height:86rpx;margin-top:24rpx;padding:0;border:0;border-radius:14rpx;color:#fff;font-size:28rpx;font-weight:800;line-height:86rpx}
.sheet .primary-button{background:#2879e8}
.report-sheet .danger-button{background:#c23742}
.sheet .primary-button:after,.report-sheet .danger-button:after{border:0}
.report-hint{display:block;margin-top:18rpx;color:#60728a;font-size:24rpx}
.report-reasons{display:flex;flex-wrap:wrap;gap:14rpx;margin-top:20rpx}
.report-reason{padding:12rpx 22rpx;border:1rpx solid #dce5ef;border-radius:8rpx;color:#52657e;background:#fff;font-size:24rpx}
.report-reason.active{border-color:#c23742;color:#c23742;background:#fff0f1;font-weight:700}
.report-textarea{box-sizing:border-box;width:100%;height:176rpx;margin-top:20rpx;padding:20rpx 22rpx;border:2rpx solid #d4e1ed;border-radius:12rpx;background:#f8fbfe;color:#17243a;font-size:26rpx;line-height:1.55}
</style>
