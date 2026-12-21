<template>
  <view class="moderation">
    <NavBar :title="userStore.isSuperAdmin ? '全站论坛治理' : '本校论坛审核'" />
    <view v-if="userStore.isSuperAdmin" class="moderation__config-bar">
      <view class="moderation__config-info">
        <view class="moderation__config-head">
          <text class="moderation__config-title">帖子发布审核开关</text>
          <text :class="['moderation__config-pill', postAuditEnabled ? 'moderation__config-pill--on' : 'moderation__config-pill--off']">
            {{ postAuditEnabled ? '已开启' : '已关闭' }}
          </text>
        </view>
        <text class="moderation__config-desc">
          {{ postAuditEnabled ? '开启：新发帖子需审核后展示（有权限可审核本人帖子）' : '关闭：用户发帖免审核直接公开展示' }}
        </text>
      </view>
      <switch :checked="postAuditEnabled" :disabled="togglingAudit" color="#2563eb" @change="togglePostAudit" />
    </view>
    <view class="moderation__tabs">
      <view v-for="tab in tabs" :key="tab.value" :class="['moderation__tab', active === tab.value && 'moderation__tab--active']" @tap="switchTab(tab.value)">{{ tab.label }}</view>
    </view>

    <view class="moderation__item" v-for="item in list" :key="item.id">
      <template v-if="active === 'words'">
        <text class="moderation__title">{{ item.word }}</text>
        <view class="moderation__actions"><button class="danger" @tap="deleteWord(item)">删除</button></view>
      </template>
      <template v-else-if="active === 'posts'">
        <text class="moderation__title">{{ item.title || '未命名帖子' }}</text>
        <text class="moderation__content">{{ item.questionContent }}</text>
        <view class="moderation__actions">
          <button @tap="reviewPost(item, 'REJECTED')">拒绝</button>
          <button class="primary" @tap="reviewPost(item, 'APPROVED')">通过</button>
        </view>
      </template>
      <template v-else-if="active === 'featured'">
        <text class="moderation__title">{{ item.title || '未命名帖子' }}</text>
        <text class="moderation__content">热度 {{ item.heatScore || 0 }} · {{ item.questionContent }}</text>
        <view class="moderation__actions">
          <text v-if="item.authorType === 'student'" class="moderation__featured-forbidden">高中生内容不可设精华</text>
          <button v-else class="primary" @tap="feature(item)">{{ item.isFeatured ? '取消精华' : '设为精华' }}</button>
        </view>
      </template>
      <template v-else-if="active === 'reports'">
        <view class="moderation__report-post">
          <view class="moderation__report-header">
            <text class="moderation__report-label">{{ item.targetType === 'comment' ? '被举报评论' : '原帖内容' }}</text>
            <text class="moderation__report-id">{{ item.targetType === 'comment' ? '评论 #' + item.commentId : '帖子 #' + item.postId }}</text>
          </view>
          <template v-if="item.targetType === 'comment'">
            <text class="moderation__report-title">{{ item.commentAuthorName ? '评论人：' + item.commentAuthorName : '评论人：未知用户' }}</text>
            <text class="moderation__report-body">{{ item.commentContent || '评论内容不可用' }}</text>
            <text class="moderation__report-context">所在帖子：{{ item.postTitle || '无标题帖子' }}</text>
          </template>
          <template v-else>
            <text class="moderation__report-title">{{ item.postTitle || '无标题帖子' }}</text>
            <text class="moderation__report-body">{{ item.postContent || '原帖内容不可用' }}</text>
          </template>
        </view>
        <view class="moderation__report-reason">
          <text class="moderation__report-label">举报理由</text>
          <text class="moderation__content">{{ item.reason }}{{ item.detail ? '：' + item.detail : '' }}</text>
        </view>
        <view class="moderation__actions">
          <button @tap="reviewReport(item, false)">不成立</button>
          <button class="danger" @tap="reviewReport(item, true)">成立并禁言</button>
        </view>
      </template>
      <template v-else>
        <text class="moderation__title">处罚申诉 #{{ item.penaltyId }}</text>
        <text class="moderation__content">{{ item.reason }}</text>
        <view class="moderation__actions">
          <button @tap="reviewAppeal(item, false)">驳回</button>
          <button class="primary" @tap="reviewAppeal(item, true)">通过</button>
        </view>
      </template>
    </view>
    <view class="moderation__word-add" v-if="active === 'words'">
      <input v-model="newWord" maxlength="100" placeholder="新增屏蔽词" />
      <button @tap="addWord">添加</button>
    </view>
    <view class="moderation__empty" v-if="!loading && !list.length">暂无待处理内容</view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow, onReachBottom } from '@dcloudio/uni-app'
import NavBar from '@/components/NavBar.vue'
import * as forumApi from '@/api/forum'
import * as adminApi from '@/api/admin'
import { useUserStore } from '@/store/modules/user'
import { safeNavigateBack } from '@/utils/nav'
const userStore = useUserStore()
const tabs = [{ label: '帖子', value: 'posts' }, { label: '精华', value: 'featured' }, { label: '举报', value: 'reports' }, { label: '申诉', value: 'appeals' }]
if (userStore.isSuperAdmin) tabs.push({ label: '屏蔽词', value: 'words' })
const active = ref('posts')
const list = ref([])
const newWord = ref('')
const postAuditEnabled = ref(true)
const togglingAudit = ref(false)
// 分页与竞态控制：触底加载下一页；requestSeq 保证快速切换 tab/操作时旧响应不覆盖新结果
const page = ref(1)
const hasMore = ref(true)
const loading = ref(false)
const acting = ref(false)
let requestSeq = 0
const PAGE_SIZE = 20

onShow(async () => {
  if (userStore.isTeacher) {
    try {
      const latestPerms = await adminApi.getTeacherPermissions()
      if (latestPerms && typeof latestPerms === 'object') {
        userStore.updateUserInfo({ permissions: JSON.stringify(latestPerms) })
      }
    } catch (e) { /* keep cached */ }
    if (!userStore.hasPermission('teacherForumModeration')) {
      uni.showToast({ title: '论坛治理权限已被撤销', icon: 'none' })
      setTimeout(() => safeNavigateBack('/pages/teacher/home'), 600)
      return
    }
  }
  if (userStore.isSuperAdmin) {
    loadAuditConfig()
  }
  load(true)
})

async function loadAuditConfig() {
  try {
    const cfg = await adminApi.getForumAuditConfig()
    if (cfg && typeof cfg.postAuditEnabled === 'boolean') {
      postAuditEnabled.value = cfg.postAuditEnabled
    }
  } catch (e) { /* keep default */ }
}

async function togglePostAudit(e) {
  if (togglingAudit.value) return
  const nextVal = Boolean(e?.detail?.value)
  const prevVal = postAuditEnabled.value
  postAuditEnabled.value = nextVal
  togglingAudit.value = true
  try {
    const res = await adminApi.updateForumAuditConfig(nextVal)
    postAuditEnabled.value = res?.postAuditEnabled !== undefined ? Boolean(res.postAuditEnabled) : nextVal
    uni.showToast({
      title: postAuditEnabled.value ? '已开启帖子审核' : '已关闭审核，发帖将直接公开',
      icon: 'none',
      duration: 2200
    })
  } catch (err) {
    postAuditEnabled.value = prevVal
    uni.showToast({ title: err?.message || '开关更新失败', icon: 'none' })
  } finally {
    togglingAudit.value = false
  }
}
onReachBottom(() => {
  load(false)
})
async function load(reset = false) {
  if ((!reset && loading.value) || (!hasMore.value && !reset)) return
  loading.value = true
  const seq = ++requestSeq
  const targetPage = reset ? 1 : page.value
  if (reset) {
    list.value = []
    hasMore.value = true
  }
  try {
    if (active.value === 'words') {
      const words = (await adminApi.getSensitiveWords()) || []
      if (seq !== requestSeq) return
      list.value = words
      hasMore.value = false
      return
    }
    const api = userStore.isSuperAdmin
      ? (active.value === 'posts' ? adminApi.getForumPendingPosts : active.value === 'featured' ? adminApi.getForumFeaturedCandidates : active.value === 'reports' ? adminApi.getForumReports : adminApi.getForumAppeals)
      : (active.value === 'posts' ? forumApi.getPendingPosts : active.value === 'featured' ? forumApi.getFeaturedCandidates : active.value === 'reports' ? forumApi.getPendingReports : forumApi.getPendingAppeals)
    const data = await api({ page: targetPage, size: PAGE_SIZE })
    if (seq !== requestSeq) return
    const records = data?.records || []
    list.value = reset ? records : [...list.value, ...records]
    hasMore.value = records.length >= PAGE_SIZE
    page.value = targetPage + 1
    if (!reset && records.length === 0) hasMore.value = false
  } catch (e) {
    if (seq === requestSeq) uni.showToast({ title: e.message || '加载失败', icon: 'none' })
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}
function switchTab(tab) { active.value = tab; load(true) }
async function addWord() {
  if (acting.value || !newWord.value.trim()) return
  acting.value = true
  try { await adminApi.addSensitiveWord(newWord.value.trim()); newWord.value = ''; await load(true) }
  catch (e) { uni.showToast({ title: e.message || '添加失败', icon: 'none' }) }
  finally { acting.value = false }
}
function deleteWord(item) {
  if (acting.value) return
  uni.showModal({
    title: '删除屏蔽词',
    content: `确认删除屏蔽词「${item.word}」？`,
    confirmColor: '#b91c1c',
    success: async (res) => {
      if (!res.confirm) return
      acting.value = true
      try { await adminApi.deleteSensitiveWord(item.id); await load(true) }
      catch (e) { uni.showToast({ title: e.message || '删除失败', icon: 'none' }) }
      finally { acting.value = false }
    }
  })
}
async function reviewPost(item, action) {
  if (acting.value) return
  acting.value = true
  try { await (userStore.isSuperAdmin ? adminApi.reviewForumPost : forumApi.reviewPost)(item.id, action); uni.showToast({ title: '审核完成', icon: 'success' }); await load(true) }
  catch (e) { uni.showToast({ title: e.message || '操作失败', icon: 'none' }) }
  finally { acting.value = false }
}
async function feature(item) {
  if (acting.value) return
  acting.value = true
  try { await (userStore.isSuperAdmin ? adminApi.setForumFeatured : forumApi.setFeatured)(item.id, !item.isFeatured); uni.showToast({ title: '精华状态已更新', icon: 'success' }); await load(true) }
  catch (e) { uni.showToast({ title: e.message || '操作失败', icon: 'none' }) }
  finally { acting.value = false }
}
function reviewReport(item, founded) {
  if (acting.value) return
  const submit = async () => {
    acting.value = true
    try { await (userStore.isSuperAdmin ? adminApi.reviewForumReport : forumApi.reviewReport)(item.id, { founded }); uni.showToast({ title: '处理完成', icon: 'success' }); await load(true) }
    catch (e) { uni.showToast({ title: e.message || '操作失败', icon: 'none' }) }
    finally { acting.value = false }
  }
  if (!founded) return submit()
  uni.showModal({
    title: '确认成立并禁言',
    content: item.targetType === 'comment' ? '确认举报成立？将隐藏该评论并对发布者实施阶梯禁言。' : '确认举报成立？将隐藏该帖子并对发布者实施阶梯禁言。',
    confirmText: '确认处罚',
    confirmColor: '#b91c1c',
    success: (res) => { if (res.confirm) submit() }
  })
}
function reviewAppeal(item, approved) {
  if (acting.value) return
  const complete = async (restorePost) => {
    acting.value = true
    try { await (userStore.isSuperAdmin ? adminApi.reviewForumAppeal : forumApi.reviewAppeal)(item.id, { approved, restorePost }); uni.showToast({ title: '复核完成', icon: 'success' }); await load(true) }
    catch (e) { uni.showToast({ title: e.message || '操作失败', icon: 'none' }) }
    finally { acting.value = false }
  }
  if (!approved) return complete(false)
  const isComment = item.targetType === 'comment'
  // 使用 ActionSheet 明确区分“仅撤处罚 / 恢复内容 / 取消操作”，避免点击取消或返回键时误通过申诉
  uni.showActionSheet({
    itemList: ['仅撤销处罚', isComment ? '撤销处罚并恢复评论' : '撤销处罚并恢复帖子'],
    success: (res) => {
      complete(res.tapIndex === 1)
    }
  })
}
</script>

<style lang="scss" scoped>
.moderation { min-height: 100vh; background: #f2f6fb; padding-bottom: calc(32rpx + env(safe-area-inset-bottom)); }
.moderation__config-bar { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; margin: 18rpx 24rpx 14rpx; padding: 22rpx 24rpx; background: #fff; border: 1rpx solid #e3edf7; border-radius: 16rpx; box-shadow: 0 4rpx 14rpx rgba(23, 36, 58, 0.04); }
.moderation__config-info { flex: 1; min-width: 0; }
.moderation__config-head { display: flex; align-items: center; gap: 12rpx; }
.moderation__config-title { font-size: 28rpx; font-weight: 700; color: #17243a; }
.moderation__config-pill { padding: 4rpx 14rpx; border-radius: 999rpx; font-size: 20rpx; font-weight: 600; }
.moderation__config-pill--on { color: #2773b8; background: #e6f2fc; }
.moderation__config-pill--off { color: #15803d; background: #e7f8ed; }
.moderation__config-desc { display: block; margin-top: 8rpx; font-size: 22rpx; line-height: 1.45; color: #64748b; }
.moderation__tabs { display: flex; height: 84rpx; background: #fff; border-bottom: 1rpx solid #e2e8f0; }
.moderation__tab { flex: 1; text-align: center; line-height: 84rpx; color: #64748b; font-size: 26rpx; }.moderation__tab--active { color: #2563eb; font-weight: 700; border-bottom: 4rpx solid #2563eb; }
.moderation__item { margin: 18rpx 24rpx; padding: 26rpx; background: #fff; border: 1rpx solid #e6eef6; border-radius: 16rpx; box-shadow: 0 4rpx 14rpx rgba(23, 36, 58, 0.04); }
.moderation__title { display: block; font-size: 29rpx; font-weight: 700; color: #172033; line-height: 1.45; }.moderation__content { display: block; margin: 14rpx 0 22rpx; font-size: 26rpx; line-height: 1.6; color: #475569; white-space: pre-wrap; }
.moderation__report-post { padding: 20rpx; background: #f8fbfe; border: 1rpx solid #e5eef7; border-left: 6rpx solid #2563eb; border-radius: 10rpx; }
.moderation__report-header { display: flex; justify-content: space-between; align-items: center; }
.moderation__report-label { font-size: 24rpx; font-weight: 600; color: #334155; }
.moderation__report-id { font-size: 22rpx; color: #94a3b8; }
.moderation__report-title { display: block; margin-top: 14rpx; font-size: 28rpx; font-weight: 600; color: #172033; }
.moderation__report-body { display: block; margin-top: 12rpx; font-size: 25rpx; line-height: 1.6; color: #475569; white-space: pre-wrap; }
.moderation__report-context { display: block; margin-top: 10rpx; font-size: 22rpx; color: #94a3b8; }
.moderation__report-reason { margin-top: 20rpx; }
.moderation__actions { display: flex; justify-content: flex-end; gap: 14rpx; }.moderation__actions button { margin: 0; padding: 0 28rpx; height: 68rpx; line-height: 68rpx; font-size: 24rpx; border-radius: 10rpx; }.moderation__actions .primary { color: #fff; background: #2563eb; }.moderation__actions .danger { color: #fff; background: #b91c1c; }
.moderation__featured-forbidden { align-self: center; font-size: 24rpx; color: #94a3b8; }
.moderation__empty { padding: 120rpx 0; text-align: center; color: #94a3b8; font-size: 26rpx; }
.moderation__word-add { position: sticky; bottom: 0; display: flex; gap: 14rpx; padding: 18rpx 24rpx calc(18rpx + env(safe-area-inset-bottom)); background: #fff; border-top: 1rpx solid #e2e8f0; }.moderation__word-add input { box-sizing: border-box; flex: 1; height: 74rpx; padding: 0 20rpx; background: #f8fbfe; border: 2rpx solid #d4e1ed; border-radius: 12rpx; font-size: 25rpx; color: #17243a; }.moderation__word-add button { margin: 0; width: 132rpx; height: 74rpx; line-height: 74rpx; border-radius: 12rpx; font-size: 25rpx; font-weight: 600; color: #fff; background: #2563eb; }
</style>
