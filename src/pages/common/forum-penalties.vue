<template>
  <view class="penalties">
    <NavBar title="处罚与申诉" />
    <view class="penalty" v-for="item in list" :key="item.id">
      <view class="penalty__head">
        <text>第 {{ item.offenseNumber }} 次处罚</text>
        <text :class="['penalty__status', item.status === 'REVOKED' && 'penalty__status--revoked', isExpired(item) && 'penalty__status--expired']">{{ statusText(item) }}</text>
      </view>
      <text class="penalty__time">禁言至 {{ formatMutedUntil(item.mutedUntil) }}</text>
      <button class="penalty__button" v-if="canAppeal(item)" :disabled="submittingAppeal || appealedIds.has(item.id)" @tap="appeal(item)">{{ appealedIds.has(item.id) ? '已提交申诉' : '提交申诉' }}</button>
    </view>
    <view class="penalties__empty" v-if="loadError && !list.length">{{ loadError }}</view>
    <view class="penalties__empty" v-else-if="!list.length">暂无处罚记录</view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import NavBar from '@/components/NavBar.vue'
import * as forumApi from '@/api/forum'
const list = ref([])
const loadError = ref('')
const submittingAppeal = ref(false)
const appealedIds = ref(new Set())
onShow(load)
function normalizeTimeStr(val) {
  return String(val || '').replace('T', ' ').slice(0, 16)
}
function formatMutedUntil(val) {
  return normalizeTimeStr(val) || '未知时间'
}
// 处罚到期：数据库状态仍为 ACTIVE，前端按禁言截止时间派生显示状态，避免"已失效仍显示生效中"
function isExpired(item) {
  return item.status === 'ACTIVE' && !!item.mutedUntil && normalizeTimeStr(item.mutedUntil) <= currentTimeStr()
}
function currentTimeStr() {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}
const statusText = (item) => item.status === 'REVOKED' ? '已撤销' : (isExpired(item) ? '已失效' : '生效中')
const canAppeal = (item) => item.status !== 'REVOKED' && !isExpired(item)
function appeal(item) {
  if (submittingAppeal.value || appealedIds.value.has(item.id)) return
  uni.showModal({ title: '处罚申诉', editable: true, placeholderText: '请说明申诉理由', success: async (res) => {
    if (!res.confirm || submittingAppeal.value) return
    const reason = (res.content || '').trim()
    if (!reason) {
      uni.showToast({ title: '请填写申诉理由', icon: 'none' })
      return
    }
    submittingAppeal.value = true
    try {
      await forumApi.submitAppeal({ penaltyId: item.id, reason })
      appealedIds.value = new Set([...appealedIds.value, item.id])
      uni.showToast({ title: '申诉已提交', icon: 'success' })
      await load()
    } catch (e) {
      if (String(e?.message || '').includes('已经申诉过')) {
        appealedIds.value = new Set([...appealedIds.value, item.id])
      }
      uni.showToast({ title: e.message || '提交失败', icon: 'none' })
    } finally {
      submittingAppeal.value = false
    }
  } })
}
async function load() {
  loadError.value = ''
  try {
    list.value = (await forumApi.getMyPenalties()) || []
  } catch (e) {
    list.value = []
    loadError.value = e?.message || '加载处罚记录失败'
    uni.showToast({ title: loadError.value, icon: 'none' })
  }
}
</script>

<style lang="scss" scoped>
.penalties { min-height: 100vh; background: #f3f6f9; padding-bottom: 40rpx; }
.penalty { margin: 20rpx 24rpx; padding: 24rpx; background: #fff; border-radius: 8rpx; }
.penalty__head { display: flex; justify-content: space-between; font-size: 28rpx; font-weight: 600; }
.penalty__status { color: #b91c1c; }.penalty__status--revoked { color: #15803d; }.penalty__status--expired { color: #94a3b8; }
.penalty__time { display: block; margin: 16rpx 0; font-size: 24rpx; color: #64748b; }
.penalty__button { margin: 0; width: 180rpx; height: 64rpx; line-height: 64rpx; font-size: 24rpx; color: #1d4ed8; background: #eff6ff; border-radius: 6rpx; }
.penalties__empty { padding: 120rpx 0; text-align: center; color: #94a3b8; }
</style>
