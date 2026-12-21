<template>
  <view class="qa-detail">
    <NavBar title="问答详情" />

    <view class="qa-detail__content">
      <!-- 问题 -->
      <view class="qa-detail__question">
        <view class="qa-detail__q-header">
          <view class="qa-detail__q-icon">{{ isForumPost ? '帖' : '问' }}</view>
          <text class="qa-detail__q-title">{{ qa.title || '我的问题' }}</text>
        </view>
        <text class="qa-detail__q-text">{{ qa.questionContent || qa.question }}</text>
        <text class="qa-detail__time">{{ formatTime(qa.askedAt || qa.createdAt) }}</text>
      </view>

      <!-- 回答（一对一提问） -->
      <view class="qa-detail__answer" v-if="qa.answerContent || qa.answer">
        <view class="qa-detail__a-header">
          <view class="qa-detail__a-icon">答</view>
          <text class="qa-detail__a-title">学长学姐的回答</text>
        </view>
        <text class="qa-detail__a-text">{{ qa.answerContent || qa.answer }}</text>
        <view class="qa-detail__a-meta">
          <view class="qa-detail__answerer-info">
            <image class="qa-detail__answerer-avatar" :src="resolveAssetUrl(qa.answererAvatar) || '/static/images/default-avatar.png'" mode="aspectFill" />
            <view class="qa-detail__answerer-detail">
              <text class="qa-detail__answerer-name">{{ qa.answererName }}</text>
              <text class="qa-detail__answerer-school">{{ qa.answererUniversity }}</text>
            </view>
          </view>
          <text class="qa-detail__time">{{ formatTime(qa.answeredAt) }}</text>
        </view>
      </view>

      <!-- 公开论坛帖兜底：展示全部评论与跳转讨论页入口，避免误显示“等待回答” -->
      <view class="qa-detail__forum-box" v-else-if="isForumPost">
        <view class="qa-detail__forum-head">
          <text class="qa-detail__forum-title">公开讨论（{{ flatComments.length }} 条评论）</text>
          <text class="qa-detail__forum-link" @tap="openForumDiscussion">参与讨论 ›</text>
        </view>
        <view v-if="flatComments.length" class="qa-detail__comment-list">
          <view v-for="c in flatComments" :key="c.id" class="qa-detail__comment-item">
            <view class="qa-detail__comment-head">
              <text class="qa-detail__comment-author">{{ c.userName || '校园用户' }}</text>
              <text class="qa-detail__time">{{ formatTime(c.createdAt) }}</text>
            </view>
            <text class="qa-detail__comment-body">
              <text v-if="c.parentUserName" class="qa-detail__comment-reply">回复 @{{ c.parentUserName }}：</text>{{ c.content }}
            </text>
          </view>
        </view>
        <view v-else class="qa-detail__pending">
          <text class="qa-detail__pending-text">{{ qa.auditStatus === 'PENDING' ? '帖子正在审核中...' : '暂时还没有评论' }}</text>
          <text class="qa-detail__pending-hint" v-if="qa.auditStatus === 'APPROVED'">点击右上角“参与讨论”发表回复</text>
        </view>
      </view>

      <!-- 待回答提示（仅一对一提问） -->
      <view class="qa-detail__pending" v-else>
        <text class="qa-detail__pending-icon">⏳</text>
        <text class="qa-detail__pending-text">等待学长学姐回答中...</text>
        <text class="qa-detail__pending-hint">回答后会通过消息通知您</text>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { onLoad, onUnload } from '@dcloudio/uni-app'
import { formatTime, resolveAssetUrl } from '@/utils/format'
import NavBar from '@/components/NavBar.vue'
import * as qaApi from '@/api/qa'
import * as commentApi from '@/api/comment'

const qa = reactive({
  id: null,
  targetVolunteerId: null,
  title: '',
  questionContent: '',
  answerContent: '',
  askerName: '',
  answererName: '',
  answererAvatar: '',
  answererUniversity: '',
  askedAt: '',
  answeredAt: '',
  auditStatus: '',
  isPublic: 0,
  commentCount: 0,
  status: ''
})
const flatComments = ref([])

const isForumPost = computed(() => {
  if (qa.targetVolunteerId != null) return false
  return Number(qa.isPublic) === 1 || Boolean(qa.title) || Number(qa.commentCount || 0) > 0
})

let pageAlive = true

onUnload(() => {
  pageAlive = false
})

onLoad(async (options) => {
  if (options.id && options.id !== 'undefined') {
    await loadDetail(options.id)
  }
})

function flattenTree(items) {
  const out = []
  const visit = list => (Array.isArray(list) ? list : []).forEach(item => {
    const { children, ...rest } = item || {}
    out.push(rest)
    visit(children)
  })
  visit(items)
  return out
}

function openForumDiscussion() {
  if (!qa.id) return
  uni.redirectTo({ url: `/pages/student/forum-detail?id=${qa.id}` })
}

async function loadDetail(id) {
  uni.showLoading({ title: '加载中...' })
  try {
    const detail = await qaApi.getQADetail(id)
    // 页面已销毁时不再操作组件状态，避免 LifeCycle start fail / Java object is gone
    if (!pageAlive) return
    Object.assign(qa, detail)
    if (isForumPost.value && qa.auditStatus === 'APPROVED' && Number(qa.isPublic) === 1) {
      try {
        const list = await commentApi.getComments(id)
        if (pageAlive) flatComments.value = flattenTree(list)
      } catch (e) {
        if (pageAlive) flatComments.value = []
      }
    }
  } catch (e) {
    if (!pageAlive) return
    console.error('加载问答详情失败:', e)
    uni.showToast({ title: '加载失败', icon: 'none' })
  } finally {
    if (pageAlive) uni.hideLoading()
  }
}
</script>

<style lang="scss" scoped>
.qa-detail {
  min-height: 100vh;
  background: #F2F6FB;

  &__content {
    padding: 24rpx;
  }

  &__question {
    background: #fff;
    border-radius: 16rpx;
    padding: 24rpx;
    margin-bottom: 20rpx;
  }

  &__q-header, &__a-header {
    display: flex;
    align-items: center;
    margin-bottom: 16rpx;
  }

  &__q-icon {
    background: #5B9BD5;
    color: #fff;
    font-size: 22rpx;
    width: 40rpx;
    height: 40rpx;
    border-radius: 8rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-right: 12rpx;
  }

  &__q-title, &__a-title {
    font-size: 28rpx;
    font-weight: 600;
    color: #333;
  }

  &__q-text {
    font-size: 28rpx;
    color: #333;
    line-height: 1.6;
    display: block;
    margin-bottom: 12rpx;
  }

  &__time {
    font-size: 22rpx;
    color: #999;
  }

  &__answer {
    background: #fff;
    border-radius: 16rpx;
    padding: 24rpx;
    margin-bottom: 20rpx;
  }

  &__a-icon {
    background: #52c41a;
    color: #fff;
    font-size: 22rpx;
    width: 40rpx;
    height: 40rpx;
    border-radius: 8rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-right: 12rpx;
  }

  &__a-text {
    font-size: 28rpx;
    color: #333;
    line-height: 1.8;
    display: block;
    margin-bottom: 16rpx;
  }

  &__a-meta {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  &__answerer-info {
    display: flex;
    align-items: center;
  }

  &__answerer-avatar {
    width: 48rpx;
    height: 48rpx;
    border-radius: 50%;
    margin-right: 12rpx;
    background: #f0f0f0;
  }

  &__answerer-detail {
    display: flex;
    flex-direction: column;
  }

  &__answerer-name {
    font-size: 24rpx;
    color: #333;
    font-weight: 500;
  }

  &__answerer-school {
    font-size: 20rpx;
    color: #5B9BD5;
  }

  &__forum-box {
    background: #fff;
    border-radius: 16rpx;
    padding: 24rpx;
  }

  &__forum-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-bottom: 16rpx;
    margin-bottom: 16rpx;
    border-bottom: 2rpx solid #f0f4f8;
  }

  &__forum-title {
    font-size: 28rpx;
    font-weight: 700;
    color: #17243a;
  }

  &__forum-link {
    font-size: 24rpx;
    color: #397cba;
    font-weight: 600;
  }

  &__comment-list {
    display: flex;
    flex-direction: column;
    gap: 18rpx;
  }

  &__comment-item {
    padding-bottom: 16rpx;
    border-bottom: 1rpx solid #f1f5f9;
  }

  &__comment-item:last-child {
    border-bottom: 0;
    padding-bottom: 0;
  }

  &__comment-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 8rpx;
  }

  &__comment-author {
    font-size: 25rpx;
    font-weight: 600;
    color: #334155;
  }

  &__comment-body {
    display: block;
    font-size: 27rpx;
    color: #1e293b;
    line-height: 1.55;
    word-break: break-all;
  }

  &__comment-reply {
    color: #64748b;
  }

  &__pending {
    background: #fff;
    border-radius: 16rpx;
    padding: 48rpx;
    display: flex;
    flex-direction: column;
    align-items: center;
  }

  &__pending-icon {
    font-size: 64rpx;
    margin-bottom: 16rpx;
  }

  &__pending-text {
    font-size: 28rpx;
    color: #333;
    margin-bottom: 8rpx;
  }

  &__pending-hint {
    font-size: 24rpx;
    color: #999;
  }
}
</style>
