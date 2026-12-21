<template>
  <view v-if="!isLoggedIn" class="landing">
    <!-- 顶部深海学院蓝品牌头图 -->
    <view class="landing__hero" :style="{ paddingTop: (statusBarHeight + 28) + 'px' }">
      <view class="landing__hero-glow landing__hero-glow--tr"></view>
      <view class="landing__hero-glow landing__hero-glow--bl"></view>
      <view class="landing__hero-grid"></view>

      <view class="landing__hero-inner">
        <view class="landing__brand-row">
          <view class="landing__crest">
            <image class="landing__crest-img" src="/static/images/brand-crest.png" mode="aspectFit" />
          </view>
          <view class="landing__brand-badge">
            <text class="landing__brand-badge-text">高校招生宣讲协作平台</text>
          </view>
        </view>

        <text class="landing__title">招生宣传平台</text>
        <text class="landing__subtitle">连接高中生与在校学长学姐的真实升学问答社区</text>

        <view class="landing__highlights">
          <view class="landing__highlight">
            <text class="landing__highlight-num">130+</text>
            <text class="landing__highlight-label">广东高校资料</text>
          </view>
          <view class="landing__highlight-sep"></view>
          <view class="landing__highlight">
            <text class="landing__highlight-num">1对1</text>
            <text class="landing__highlight-label">同校校友答疑</text>
          </view>
          <view class="landing__highlight-sep"></view>
          <view class="landing__highlight">
            <text class="landing__highlight-num">实名</text>
            <text class="landing__highlight-label">宣讲队伍协作</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 角色选择主体区 -->
    <view class="landing__sheet">
      <view class="landing__section-head">
        <text class="landing__section-title">选择你的身份</text>
        <text class="landing__section-hint">按角色进入对应空间</text>
      </view>

      <!-- 核心双端角色（高权重全宽卡片） -->
      <view class="landing__primary-list">
        <view
          class="role-hero-card role-hero-card--student"
          hover-class="role-hero-card--hover"
          :hover-stay-time="120"
          @tap="enterAsStudent"
        >
          <view class="role-hero-card__icon-wrap role-hero-card__icon-wrap--student">
            <image class="role-hero-card__icon" src="/static/images/role-student.png" mode="aspectFit" />
          </view>
          <view class="role-hero-card__body">
            <view class="role-hero-card__head">
              <text class="role-hero-card__title">高中生</text>
              <text class="role-hero-card__tag role-hero-card__tag--student">查高校 · 问校友</text>
            </view>
            <text class="role-hero-card__desc">查看高校录取位次与专业介绍，向同高中毕业的学长学姐直接提问</text>
          </view>
          <view class="role-hero-card__arrow">
            <text class="role-hero-card__arrow-text">›</text>
          </view>
        </view>

        <view
          class="role-hero-card role-hero-card--volunteer"
          hover-class="role-hero-card--hover"
          :hover-stay-time="120"
          @tap="enterAsVolunteer"
        >
          <view class="role-hero-card__icon-wrap role-hero-card__icon-wrap--volunteer">
            <image class="role-hero-card__icon" src="/static/images/role-volunteer.png" mode="aspectFit" />
          </view>
          <view class="role-hero-card__body">
            <view class="role-hero-card__head">
              <text class="role-hero-card__title">大学生志愿者</text>
              <text class="role-hero-card__tag role-hero-card__tag--volunteer">组队 · 答疑</text>
            </view>
            <text class="role-hero-card__desc">报名加入返乡宣讲队，在线解答学弟学妹疑问并分享真实大学生活</text>
          </view>
          <view class="role-hero-card__arrow">
            <text class="role-hero-card__arrow-text">›</text>
          </view>
        </view>
      </view>

      <!-- 校方与管理入口（次级双列精简卡片） -->
      <view class="landing__staff-head">
        <view class="landing__staff-line"></view>
        <text class="landing__staff-label">校方与平台管理</text>
        <view class="landing__staff-line"></view>
      </view>

      <view class="landing__staff-grid">
        <view
          class="role-staff-card"
          hover-class="role-staff-card--hover"
          :hover-stay-time="120"
          @tap="enterAsTeacher"
        >
          <view class="role-staff-card__icon-wrap role-staff-card__icon-wrap--teacher">
            <image class="role-staff-card__icon" src="/static/images/role-teacher.png" mode="aspectFit" />
          </view>
          <view class="role-staff-card__copy">
            <text class="role-staff-card__title">大学老师</text>
            <text class="role-staff-card__desc">本校审核与宣传</text>
          </view>
          <text class="role-staff-card__arrow">›</text>
        </view>

        <view
          class="role-staff-card"
          hover-class="role-staff-card--hover"
          :hover-stay-time="120"
          @tap="enterAsAdmin"
        >
          <view class="role-staff-card__icon-wrap role-staff-card__icon-wrap--admin">
            <image class="role-staff-card__icon" src="/static/images/role-admin.png" mode="aspectFit" />
          </view>
          <view class="role-staff-card__copy">
            <text class="role-staff-card__title">管理员</text>
            <text class="role-staff-card__desc">平台治理与看板</text>
          </view>
          <text class="role-staff-card__arrow">›</text>
        </view>
      </view>

      <!-- 底部声明 -->
      <view class="landing__footer">
        <text class="landing__footer-text">高校招生宣传与校友答疑服务</text>
      </view>
    </view>
  </view>

  <!-- 已登录跳转期间占位，避免闪现身份选择界面 -->
  <view v-else class="splash-loading">
    <view class="splash-loading__crest">
      <image class="splash-loading__crest-img" src="/static/images/brand-crest.png" mode="aspectFit" />
    </view>
    <text class="splash-loading__text">正在进入...</text>
  </view>
</template>

<script setup>
import { computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { storeToRefs } from 'pinia'
import { useUserStore } from '@/store/modules/user'
import { useAppStore } from '@/store/modules/app'
import { goRoleHome } from '@/utils/nav'

const userStore = useUserStore()
const appStore = useAppStore()
const { statusBarHeight } = storeToRefs(appStore)

const isLoggedIn = computed(() => userStore.isLoggedIn)

// 已登录时同步跳转到对应身份首页，页面不渲染身份选择界面
if (isLoggedIn.value) {
  goRoleHome()
}

// 从注册/登录页按返回回到入口页时，若已产生登录态则自动跳转，防止卡死在“正在进入...”占位页
onShow(() => {
  if (isLoggedIn.value) {
    goRoleHome()
  }
})

function enterAsStudent() {
  uni.navigateTo({ url: '/pages/common/login?role=student' })
}

function enterAsVolunteer() {
  uni.navigateTo({ url: '/pages/common/login?role=volunteer' })
}

function enterAsAdmin() {
  uni.navigateTo({ url: '/pages/common/login?role=admin' })
}

function enterAsTeacher() {
  uni.navigateTo({ url: '/pages/common/login?role=teacher' })
}
</script>

<style lang="scss" scoped>
.landing {
  min-height: 100vh;
  background: #F4F7FB;
  display: flex;
  flex-direction: column;

  &__hero {
    position: relative;
    overflow: hidden;
    background: linear-gradient(155deg, #0D223D 0%, #163761 58%, #1E4D84 100%);
    padding: 96rpx 40rpx 88rpx;
  }

  &__hero-glow {
    position: absolute;
    border-radius: 50%;
    pointer-events: none;

    &--tr {
      width: 440rpx;
      height: 440rpx;
      top: -140rpx;
      right: -120rpx;
      background: radial-gradient(circle, rgba(96, 165, 250, 0.24) 0%, rgba(96, 165, 250, 0) 70%);
    }

    &--bl {
      width: 340rpx;
      height: 340rpx;
      bottom: -140rpx;
      left: -80rpx;
      background: radial-gradient(circle, rgba(45, 212, 191, 0.16) 0%, rgba(45, 212, 191, 0) 70%);
    }
  }

  &__hero-grid {
    position: absolute;
    inset: 0;
    background-image:
      linear-gradient(rgba(255, 255, 255, 0.035) 1px, transparent 1px),
      linear-gradient(90deg, rgba(255, 255, 255, 0.035) 1px, transparent 1px);
    background-size: 48rpx 48rpx;
    pointer-events: none;
  }

  &__hero-inner {
    position: relative;
    z-index: 1;
  }

  &__brand-row {
    display: flex;
    align-items: center;
    gap: 18rpx;
    margin-bottom: 28rpx;
  }

  &__crest {
    width: 84rpx;
    height: 84rpx;
    border-radius: 22rpx;
    background: rgba(255, 255, 255, 0.12);
    border: 1rpx solid rgba(255, 255, 255, 0.22);
    display: flex;
    align-items: center;
    justify-content: center;
  }

  &__crest-img {
    width: 52rpx;
    height: 52rpx;
  }

  &__brand-badge {
    padding: 8rpx 20rpx;
    border-radius: 999rpx;
    background: rgba(255, 255, 255, 0.1);
    border: 1rpx solid rgba(255, 255, 255, 0.16);

    &-text {
      font-size: 22rpx;
      color: rgba(226, 238, 255, 0.92);
      letter-spacing: 1rpx;
    }
  }

  &__title {
    display: block;
    font-size: 52rpx;
    font-weight: 700;
    color: #FFFFFF;
    letter-spacing: 2rpx;
    line-height: 1.2;
  }

  &__subtitle {
    display: block;
    margin-top: 14rpx;
    font-size: 26rpx;
    color: rgba(219, 234, 254, 0.82);
    line-height: 1.5;
  }

  &__highlights {
    margin-top: 38rpx;
    padding: 22rpx 24rpx;
    border-radius: 20rpx;
    background: rgba(255, 255, 255, 0.08);
    border: 1rpx solid rgba(255, 255, 255, 0.12);
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  &__highlight {
    flex: 1;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 4rpx;
  }

  &__highlight-num {
    font-size: 30rpx;
    font-weight: 700;
    color: #FFFFFF;
  }

  &__highlight-label {
    font-size: 20rpx;
    color: rgba(219, 234, 254, 0.78);
  }

  &__highlight-sep {
    width: 1rpx;
    height: 44rpx;
    background: rgba(255, 255, 255, 0.16);
  }

  &__sheet {
    flex: 1;
    margin-top: -36rpx;
    border-radius: 36rpx 36rpx 0 0;
    background: #F4F7FB;
    position: relative;
    z-index: 2;
    padding: 40rpx 32rpx calc(44rpx + env(safe-area-inset-bottom));
    display: flex;
    flex-direction: column;
  }

  &__section-head {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    margin-bottom: 22rpx;
    padding: 0 4rpx;
  }

  &__section-title {
    font-size: 30rpx;
    font-weight: 700;
    color: #0F2744;
  }

  &__section-hint {
    font-size: 22rpx;
    color: #8A99AE;
  }

  &__primary-list {
    display: flex;
    flex-direction: column;
    gap: 20rpx;
  }

  &__staff-head {
    display: flex;
    align-items: center;
    gap: 18rpx;
    margin: 40rpx 4rpx 22rpx;
  }

  &__staff-line {
    flex: 1;
    height: 1rpx;
    background: rgba(15, 39, 68, 0.08);
  }

  &__staff-label {
    font-size: 22rpx;
    color: #7B8BA1;
    font-weight: 500;
  }

  &__staff-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 18rpx;
  }

  &__footer {
    margin-top: auto;
    padding-top: 44rpx;
    text-align: center;
  }

  &__footer-text {
    font-size: 22rpx;
    color: #9AA8BC;
  }
}

.role-hero-card {
  background: #FFFFFF;
  border-radius: 24rpx;
  padding: 28rpx 24rpx 28rpx 28rpx;
  display: flex;
  align-items: center;
  gap: 22rpx;
  border: 1rpx solid rgba(15, 39, 68, 0.07);
  box-shadow: 0 10rpx 28rpx rgba(15, 39, 68, 0.05);
  transition: transform 0.16s ease, box-shadow 0.16s ease, border-color 0.16s ease;

  &--hover {
    transform: scale(0.985);
    box-shadow: 0 4rpx 14rpx rgba(15, 39, 68, 0.06);
    border-color: rgba(37, 99, 235, 0.25);
  }

  &__icon-wrap {
    width: 96rpx;
    height: 96rpx;
    border-radius: 24rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;

    &--student {
      background: #EEF4FF;
      border: 1rpx solid rgba(29, 78, 216, 0.12);
    }

    &--volunteer {
      background: #ECFDF5;
      border: 1rpx solid rgba(15, 118, 110, 0.14);
    }
  }

  &__icon {
    width: 52rpx;
    height: 52rpx;
  }

  &__body {
    flex: 1;
    min-width: 0;
  }

  &__head {
    display: flex;
    align-items: center;
    gap: 12rpx;
    margin-bottom: 8rpx;
  }

  &__title {
    font-size: 32rpx;
    font-weight: 700;
    color: #0F2744;
  }

  &__tag {
    font-size: 20rpx;
    font-weight: 600;
    padding: 4rpx 14rpx;
    border-radius: 999rpx;

    &--student {
      color: #1D4ED8;
      background: #E8F0FE;
    }

    &--volunteer {
      color: #0F766E;
      background: #DDF7F1;
    }
  }

  &__desc {
    display: block;
    font-size: 23rpx;
    color: #5F7086;
    line-height: 1.5;
  }

  &__arrow {
    width: 48rpx;
    height: 48rpx;
    border-radius: 50%;
    background: #F4F7FB;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;

    &-text {
      font-size: 34rpx;
      color: #64748B;
      line-height: 1;
      margin-top: -2rpx;
    }
  }
}

.role-staff-card {
  background: #FFFFFF;
  border-radius: 20rpx;
  padding: 24rpx 20rpx;
  display: flex;
  align-items: center;
  gap: 14rpx;
  border: 1rpx solid rgba(15, 39, 68, 0.06);
  box-shadow: 0 6rpx 18rpx rgba(15, 39, 68, 0.035);
  transition: transform 0.16s ease, border-color 0.16s ease;

  &--hover {
    transform: scale(0.98);
    border-color: rgba(15, 39, 68, 0.18);
  }

  &__icon-wrap {
    width: 68rpx;
    height: 68rpx;
    border-radius: 18rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;

    &--teacher {
      background: #F0F4FA;
    }

    &--admin {
      background: #F1F5F9;
    }
  }

  &__icon {
    width: 38rpx;
    height: 38rpx;
  }

  &__copy {
    flex: 1;
    min-width: 0;
  }

  &__title {
    display: block;
    font-size: 27rpx;
    font-weight: 700;
    color: #1E293B;
  }

  &__desc {
    display: block;
    margin-top: 4rpx;
    font-size: 21rpx;
    color: #7B8BA1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  &__arrow {
    font-size: 30rpx;
    color: #94A3B8;
    flex-shrink: 0;
  }
}

// 已登录跳转占位
.splash-loading {
  min-height: 100vh;
  background: linear-gradient(155deg, #0D223D 0%, #163761 60%, #1E4D84 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 24rpx;

  &__crest {
    width: 120rpx;
    height: 120rpx;
    background: rgba(255, 255, 255, 0.12);
    border-radius: 30rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    border: 1rpx solid rgba(255, 255, 255, 0.22);
  }

  &__crest-img {
    width: 72rpx;
    height: 72rpx;
  }

  &__text {
    font-size: 26rpx;
    color: rgba(219, 234, 254, 0.8);
    letter-spacing: 2rpx;
  }
}
</style>
