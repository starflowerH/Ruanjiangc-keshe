<template>
  <view class="student-page">
    <view class="safe-area" :style="{ height: (statusBarHeight + 8) + 'px' }" />
    <view class="page-top"><view><text class="eyebrow">高校</text><text class="page-title">找到真正走过的人</text></view></view>
    <view class="intro">按近一年广东最低录取位次排序，点击查看专业与真实分数线。</view>
    <view class="search"><text>⌕</text><input v-model="keyword" placeholder="搜索大学名称、城市或类型" /><text v-if="keyword" class="search-clear" @tap="keyword = ''">×</text></view>
    <view class="level-filters">
      <text v-for="lv in levels" :key="lv" class="level-chip" :class="{ active: level === lv }" @tap="level = lv">{{ lv }}</text>
    </view>
    <scroll-view scroll-x class="filters"><text v-for="item in types" :key="item" class="filter" :class="{ active: type === item }" @tap="type = item">{{ item }}</text></scroll-view>
    <view class="section-head"><text>高校名录</text><text class="count">{{ filtered.length }} 所</text></view>
    <view class="school-list">
      <view v-for="school in filtered" :key="school.id" class="school-row" @tap="openSchool(school)">
        <image v-if="school.logoUrl" class="school-logo-img" :src="school.logoUrl" mode="aspectFit" />
        <view v-else class="school-logo">{{ school.name.slice(0, 1) }}</view>
        <view class="school-main">
          <text class="school-name">{{ school.name }}</text>
          <text class="school-meta">{{ school.meta }}</text>
          <text v-if="school.note" class="school-note">{{ school.note }}</text>
        </view>
        <text class="arrow">›</text>
      </view>
      <view v-if="loading" class="empty">正在加载高校数据...</view>
      <view v-else-if="loadError" class="empty">{{ loadError }} <text class="retry-link" @tap="loadSchools">重试</text></view>
      <view v-else-if="!filtered.length" class="empty">没有找到匹配高校</view>
    </view>
    <TabBar currentPath="/pages/student/university-list" />
  </view>
</template>
<script setup>
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { storeToRefs } from 'pinia'
import { useAppStore } from '@/store/modules/app'
import TabBar from '@/components/TabBar.vue'
import * as universityApi from '@/api/university'
import { resolveAssetUrl } from '@/utils/format'

const appStore = useAppStore()
const { statusBarHeight } = storeToRefs(appStore)
const keyword = ref('')
const level = ref('全部')
const type = ref('全部')
const levels = ['全部', '本科', '专科']
const types = ['全部', '综合', '理工', '师范', '医药', '财经', '政法', '艺术', '农林', '体育', '语言', '军事', '民族']
const schools = ref([])
const loading = ref(false)
const loadError = ref('')

const filtered = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return schools.value.filter(s => {
    const levelMatch = level.value === '全部' || s.level === level.value
    const typeMatch = type.value === '全部' || s.type === type.value
    const kwMatch = !kw || s.name.toLowerCase().includes(kw) || s.city.toLowerCase().includes(kw) || s.type.toLowerCase().includes(kw)
    return levelMatch && typeMatch && kwMatch
  })
})

onShow(loadSchools)

async function loadSchools() {
  loading.value = true
  loadError.value = ''
  try {
    const result = await universityApi.getUniversityList()
    const rows = result?.records || result || []
    schools.value = rows.map(item => {
      const lv = item.level || ''
      const tp = item.typeName || item.categoryName || item.type || '综合'
      const city = item.city || ''
      return {
        id: item.id,
        name: item.name || item.universityName || '',
        level: lv,
        type: tp,
        city,
        meta: [lv, tp, city].filter(Boolean).join(' · '),
        logoUrl: resolveAssetUrl(item.logoUrl || ''),
        note: item.introduction || item.description || ''
      }
    }).filter(item => item.id && item.name)
  } catch (error) {
    if (!schools.value.length) {
      loadError.value = '高校数据加载失败'
    }
  } finally {
    loading.value = false
  }
}

function openSchool(s) {
  uni.navigateTo({ url: `/pages/common/university-detail?id=${s.id}` })
}
</script>
<style lang="scss" scoped>
.student-page{min-height:100vh;padding:0 32rpx 160rpx;background:#f3f7fb;color:#1f2937}
.safe-area{height:calc(env(safe-area-inset-top) + 16rpx);min-height:64rpx;margin:0 -32rpx;background:#fff}
.page-top{display:flex;justify-content:flex-start;align-items:flex-end;margin:0 -32rpx;padding:30rpx 32rpx 24rpx;background:#fff}
.eyebrow{display:block;color:#397cba;font-size:22rpx;font-weight:700}
.page-title{display:block;margin-top:8rpx;font-size:44rpx;font-weight:800}
.intro{padding:18rpx 0;color:#7b8b99;font-size:24rpx}
.search{display:flex;align-items:center;gap:12rpx;padding:0 22rpx;height:84rpx;border:2rpx solid #d7e5f2;border-radius:20rpx;background:#f4f9fd}
.search text{font-size:34rpx;color:#397cba}
.search input{flex:1;font-size:25rpx}
.search-clear{padding:0 8rpx;color:#8998a5;font-size:34rpx}
.level-filters{display:flex;gap:14rpx;padding-top:20rpx}
.level-chip{padding:11rpx 28rpx;border-radius:999rpx;background:#e8f2f9;color:#52657e;font-size:23rpx;font-weight:600}
.level-chip.active{background:#397cba;color:#fff}
.filters{white-space:nowrap;padding:18rpx 0 22rpx}
.filter{display:inline-block;margin-right:12rpx;padding:12rpx 22rpx;border-radius:999rpx;background:#e8f2f9;color:#718394;font-size:23rpx}
.filter.active{background:#5b9bd5;color:#fff;font-weight:700}
.section-head{display:flex;justify-content:space-between;align-items:center;margin:4rpx 0 16rpx;font-size:31rpx;font-weight:800}
.count{color:#397cba;font-size:23rpx;font-weight:500}
.school-list{background:#fff;border:1rpx solid #e6eef6;border-radius:20rpx;box-shadow:0 4rpx 16rpx rgba(23,36,58,.04);overflow:hidden}
.school-row{display:flex;align-items:center;gap:18rpx;padding:24rpx;border-bottom:1rpx solid #edf2f6}
.school-row:last-child{border-bottom:0}
.school-logo{display:grid;place-items:center;flex:0 0 76rpx;height:76rpx;border-radius:18rpx;background:#dcecf8;color:#397cba;font-size:32rpx;font-weight:800}
.school-logo-img{flex:0 0 76rpx;width:76rpx;height:76rpx;padding:4rpx;box-sizing:border-box;border:1rpx solid #edf2f6;border-radius:18rpx;background:#fff}
.school-main{flex:1;min-width:0}
.school-name,.school-meta,.school-note{display:block}
.school-name{font-size:28rpx;font-weight:800;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.school-meta{margin-top:5rpx;color:#397cba;font-size:22rpx}
.school-note{margin-top:8rpx;color:#8695a2;font-size:21rpx;line-height:1.45;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.arrow{color:#9aaab8;font-size:38rpx}
.empty{padding:48rpx;text-align:center;color:#8998a5;font-size:24rpx}
.retry-link{color:#397cba;margin-left:12rpx;font-weight:700}
</style>
