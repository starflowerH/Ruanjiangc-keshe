<template>
  <view class="login">
    <!-- 顶部品牌头图（与选角色页统一深海学院蓝体系） -->
    <view class="login__hero" :style="{ paddingTop: (statusBarHeight + 12) + 'px' }">
      <view class="login__hero-glow"></view>

      <!-- 返回身份选择入口 -->
      <view class="login__back" @tap="goRoleSelect">
        <text class="login__back-icon">‹</text>
        <text class="login__back-text">切换入口</text>
      </view>

      <view class="login__hero-content">
        <view class="login__brand-icon">
          <image class="login__brand-img" src="/static/images/brand-crest.png" mode="aspectFit" />
        </view>
        <view class="login__hero-copy">
          <text class="login__app-name">招生宣传平台</text>
          <text class="login__app-desc">请登录以进入{{ currentRoleMeta.title }}端</text>
        </view>
      </view>
    </view>

    <!-- 主内容区域 -->
    <view class="login__main">
      <!-- 紧凑分段角色切换条（替代冗余 2×2 卡片） -->
      <view class="login__segment">
        <view
          v-for="role in roles"
          :key="role.key"
          :class="['segment-item', loginRole === role.key && 'segment-item--active']"
          @tap="switchRole(role.key)"
        >
          <text class="segment-item__text">{{ role.shortTitle }}</text>
        </view>
      </view>

      <!-- ==================== 高中生 / 大学生：微信授权登录 ==================== -->
      <view class="login__card" v-if="loginRole === 'student' || loginRole === 'volunteer'">
        <view class="login__role-banner">
          <view :class="['login__role-icon-box', `login__role-icon-box--${loginRole}`]">
            <image class="login__role-icon" :src="currentRoleMeta.iconSrc" mode="aspectFit" />
          </view>
          <view class="login__role-meta">
            <text class="login__role-title">{{ currentRoleMeta.title }}</text>
            <text class="login__role-desc">{{ currentRoleMeta.desc }}</text>
          </view>
        </view>

        <view class="login__divider"></view>

        <view class="login__wx-panel">
          <text class="login__wx-tip">
            {{ loginRole === 'student' ? '使用微信一键登录，首次进入补充所在高中即可提问' : '使用微信一键登录，已通过审核可直接查看队伍与答疑' }}
          </text>
          <button
            class="login__submit login__submit--wx"
            :loading="wxLoggingIn"
            @tap="handleWxLogin"
            hover-class="login__submit--hover"
          >
            <text class="login__submit-text">{{ wxLoggingIn ? '登录中...' : '微信一键登录' }}</text>
          </button>
        </view>
      </view>

      <!-- ==================== 管理员登录 ==================== -->
      <view class="login__card" v-else-if="loginRole === 'admin'">
        <view class="login__role-banner">
          <view class="login__role-icon-box login__role-icon-box--admin">
            <image class="login__role-icon" src="/static/images/role-admin.png" mode="aspectFit" />
          </view>
          <view class="login__role-meta">
            <text class="login__role-title">平台管理员</text>
            <text class="login__role-desc">系统审核、数据看板与全站论坛治理</text>
          </view>
        </view>

        <view class="login__divider"></view>

        <view class="login__section">
          <view class="login__field">
            <text class="login__input-label">管理员账号</text>
            <input class="login__input" v-model="adminForm.username" placeholder="请输入管理员账号" />
          </view>
          <view class="login__field">
            <text class="login__input-label">登录密码</text>
            <input class="login__input" v-model="adminForm.password" type="password" placeholder="请输入密码" />
          </view>
        </view>

        <button
          class="login__submit login__submit--admin"
          :loading="adminLoggingIn"
          @tap="handleAdminLogin"
          hover-class="login__submit--hover"
        >
          <text class="login__submit-text">{{ adminLoggingIn ? '登录中...' : '登 录' }}</text>
        </button>
      </view>

      <!-- ==================== 老师登录 ==================== -->
      <view class="login__card" v-else-if="loginRole === 'teacher'">
        <view class="login__role-banner">
          <view class="login__role-icon-box login__role-icon-box--teacher">
            <image class="login__role-icon" src="/static/images/role-teacher.png" mode="aspectFit" />
          </view>
          <view class="login__role-meta">
            <text class="login__role-title">大学老师</text>
            <text class="login__role-desc">管理本校志愿者审核、组队与宣传资料</text>
          </view>
        </view>

        <view class="login__divider"></view>

        <!-- 登录模式 -->
        <view v-if="teacherMode === 'login'" class="login__wx-panel">
          <text class="login__wx-tip">已注册并经管理员启用的老师账号，可直接使用微信授权登录</text>
          <button
            class="login__submit login__submit--teacher"
            @tap="handleTeacherLogin"
            :loading="teacherLoading"
            hover-class="login__submit--hover"
          >
            <text class="login__submit-text">微信授权登录</text>
          </button>

          <view class="login__switch-link" @tap="teacherMode = 'register'">
            <text class="login__switch-link-text">首次使用？点击注册老师账号</text>
          </view>
        </view>

        <!-- 注册模式 -->
        <view v-else>
          <view class="login__section">
            <view class="login__field">
              <text class="login__input-label">真实姓名</text>
              <input class="login__input" v-model="teacherRegForm.name" placeholder="请输入真实姓名" />
            </view>
            <view class="login__field">
              <text class="login__input-label">联系电话（选填）</text>
              <input class="login__input" v-model="teacherRegForm.phone" type="number" placeholder="请输入联系电话" />
            </view>
            <view class="login__field">
              <text class="login__input-label">所属大学</text>
              <picker :range="teacherUniOptions" range-key="name" :value="teacherUniIndex >= 0 ? teacherUniIndex : 0" @change="onTeacherUniChange">
                <view class="login__picker">
                  <text :class="teacherRegForm.universityId ? 'login__picker-text' : 'login__picker-placeholder'">
                    {{ teacherRegForm.universityId ? teacherSelectedUniName : '请选择所属大学' }}
                  </text>
                  <text class="login__picker-arrow">›</text>
                </view>
              </picker>
            </view>
          </view>

          <button
            class="login__submit login__submit--teacher"
            @tap="handleTeacherRegister"
            :loading="teacherLoading"
            hover-class="login__submit--hover"
          >
            <text class="login__submit-text">提交注册申请</text>
          </button>

          <view class="login__switch-link" @tap="teacherMode = 'login'">
            <text class="login__switch-link-text">已有账号？返回微信登录</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { storeToRefs } from 'pinia'
import { useUserStore } from '@/store/modules/user'
import { useAppStore } from '@/store/modules/app'
import { wxLogin } from '@/utils/auth'
import { safeReLaunch } from '@/utils/nav'
import * as authApi from '@/api/auth'
import * as universityApi from '@/api/university'

const userStore = useUserStore()
const appStore = useAppStore()
const { statusBarHeight } = storeToRefs(appStore)

function generateNickname(prefix) {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789'
  let suffix = ''
  for (let i = 0; i < 4; i++) {
    suffix += chars.charAt(Math.floor(Math.random() * chars.length))
  }
  return prefix + '_' + suffix
}

const loginRole = ref('student')

const roles = [
  { key: 'student', shortTitle: '高中生', title: '高中生', desc: '浏览高校资料与分数线，向校友发起问答', iconSrc: '/static/images/role-student.png' },
  { key: 'volunteer', shortTitle: '大学生', title: '大学生志愿者', desc: '参与返乡宣讲组队，在线答疑分享经验', iconSrc: '/static/images/role-volunteer.png' },
  { key: 'teacher', shortTitle: '大学老师', title: '大学老师', desc: '管理本校志愿者审核、组队与宣传资料', iconSrc: '/static/images/role-teacher.png' },
  { key: 'admin', shortTitle: '管理员', title: '平台管理员', desc: '系统后台审核与数据治理', iconSrc: '/static/images/role-admin.png' }
]

const currentRoleMeta = computed(() => roles.find(r => r.key === loginRole.value) || roles[0])

const adminForm = reactive({ username: '', password: '' })

const teacherMode = ref('login')
const teacherLoading = ref(false)
const teacherRegForm = reactive({ name: '', phone: '', universityId: null })
const teacherUniOptions = ref([])
const teacherUniIndex = ref(-1)
const teacherSelectedUniName = ref('')

onLoad((options) => {
  const validRoles = ['student', 'volunteer', 'admin', 'teacher']
  if (options.role && validRoles.includes(options.role)) {
    loginRole.value = options.role
  }
  if (loginRole.value === 'teacher') {
    loadTeacherUniversities()
  }
})

function goRoleSelect() {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack({ fail: () => safeReLaunch('/pages/index/index') })
  } else {
    safeReLaunch('/pages/index/index')
  }
}

function switchRole(role) {
  loginRole.value = role
  if (role === 'teacher' && teacherUniOptions.value.length === 0) {
    loadTeacherUniversities()
  }
}

async function loadTeacherUniversities() {
  try {
    const res = await universityApi.getUniversityList()
    teacherUniOptions.value = Array.isArray(res) ? res : (res?.records || [])
  } catch (e) {
    uni.showToast({ title: e?.message || '大学列表加载失败，请重试', icon: 'none' })
  }
}

function onTeacherUniChange(e) {
  const index = e.detail.value
  teacherUniIndex.value = index
  const uniItem = teacherUniOptions.value[index]
  if (uniItem) {
    teacherRegForm.universityId = uniItem.id
    teacherSelectedUniName.value = uniItem.name
  }
}

// ==================== 老师登录/注册 ====================
async function handleTeacherLogin() {
  if (teacherLoading.value) return
  teacherLoading.value = true
  try {
    const code = await wxLogin()
    const result = await authApi.teacherLogin(code)
    teacherSaveAndRedirect(result)
  } catch (e) {
    console.error('老师登录失败:', e)
    uni.showModal({
      title: '登录提示',
      content: e.message || '登录失败，请确认已注册并通过管理员审核',
      showCancel: false,
      confirmText: '知道了'
    })
  } finally { teacherLoading.value = false }
}

async function handleTeacherRegister() {
  if (teacherLoading.value) return
  if (!teacherRegForm.name.trim()) { uni.showToast({ title: '请输入姓名', icon: 'none' }); return }
  const teacherPhone = teacherRegForm.phone.trim()
  if (teacherPhone && !/^1\d{10}$/.test(teacherPhone)) { uni.showToast({ title: '请输入正确的11位手机号', icon: 'none' }); return }
  if (!teacherRegForm.universityId) { uni.showToast({ title: '请选择所属大学', icon: 'none' }); return }

  teacherLoading.value = true
  try {
    const code = await wxLogin()
    const result = await authApi.teacherRegister({
      code, name: teacherRegForm.name.trim(), phone: teacherPhone,
      universityId: teacherRegForm.universityId
    })
    teacherSaveAndRedirect(result)
  } catch (e) {
    teacherLoading.value = false
    console.error('老师注册失败:', e)
    uni.showToast({ title: '注册失败: ' + (e.message || '请重试'), icon: 'none' })
  }
}

function teacherSaveAndRedirect(result) {
  // 注册后账号待管理员审核启用，不签发 token
  if (!result.token) {
    uni.showToast({ title: '注册成功，请等待管理员审核启用后登录', icon: 'none', duration: 2500 })
    // 回身份选择页（而非困在老师登录页），可随时从"大学老师"入口重新登录
    setTimeout(() => { uni.reLaunch({ url: '/pages/index/index' }) }, 1200)
    return
  }
  userStore.setLoginInfo({
    token: result.token,
    userInfo: {
      id: result.relatedId, relatedId: result.relatedId, openid: result.openid,
      nickname: result.nickname || result.name || '老师',
      name: result.name || result.nickname || '老师',
      avatar: result.avatarUrl || '', role: result.role || 'TEACHER',
      universityId: result.universityId, universityName: result.universityName,
      permissions: result.permissions
    },
    role: 'teacher'
  })
  uni.showToast({ title: '登录成功', icon: 'success' })
  setTimeout(() => { safeReLaunch('/pages/teacher/home') }, 500)
}

// ==================== 学生/志愿者微信登录 ====================
const wxLoggingIn = ref(false)
async function handleWxLogin() {
  if (wxLoggingIn.value) return
  wxLoggingIn.value = true
  const role = loginRole.value
  const prefix = role === 'student' ? '同学' : '志愿者'

  uni.showLoading({ title: '登录中...' })
  try {
    const code = await wxLogin()
    const loginResult = await authApi.wxLogin(code, '', '', role)
    const userType = loginResult.userType || 'new_user'
    const normalizedUserType = userType === 'high_school_student' ? 'student' : userType
    const resolvedRole = ['student', 'volunteer'].includes(normalizedUserType)
      ? normalizedUserType
      : role
    const identityNickname = loginResult.nickname || generateNickname(prefix)

    userStore.setWechatIdentity({
      ...loginResult,
      nickname: identityNickname,
      avatarUrl: loginResult.avatarUrl || ''
    }, resolvedRole)
    uni.hideLoading()

    if (userType === 'new_user') {
      uni.showModal({
        title: '欢迎加入',
        content: role === 'student' ? '请先完善学生信息' : '请先填写志愿者报名信息',
        showCancel: false,
        success: () => {
          const url = role === 'student'
            ? '/pages/common/edit-profile?register=1'
            : '/pages/volunteer/register'
          safeReLaunch(url)
        }
      })
    } else {
      uni.showToast({ title: '登录成功', icon: 'success' })
      setTimeout(() => {
        if (resolvedRole === 'student') { safeReLaunch('/pages/student/home') }
        else { safeReLaunch('/pages/volunteer/home') }
      }, 500)
    }
  } catch (e) {
    uni.hideLoading()
    wxLoggingIn.value = false
    console.error('微信登录失败:', e)
    userStore.logout()
    uni.showModal({
      title: '登录失败',
      content: e.message || '登录失败，请重试',
      showCancel: false,
      confirmText: '知道了'
    })
  }
}

// ==================== 管理员登录 ====================
const adminLoggingIn = ref(false)
async function handleAdminLogin() {
  if (adminLoggingIn.value) return
  if (!adminForm.username) { uni.showToast({ title: '请输入账号', icon: 'none' }); return }
  if (!adminForm.password) { uni.showToast({ title: '请输入密码', icon: 'none' }); return }

  adminLoggingIn.value = true
  uni.showLoading({ title: '登录中...' })
  try {
    const result = await authApi.adminLogin({ username: adminForm.username, password: adminForm.password })
    uni.hideLoading()
    userStore.setLoginInfo({
      token: result.token,
      userInfo: {
        id: result.relatedId, relatedId: result.relatedId, nickname: result.nickname || '管理员', name: result.nickname || '管理员',
        avatar: result.avatarUrl || '', role: result.role, permissions: result.permissions,
        universityId: result.universityId, universityName: result.universityName
      },
      role: 'admin'
    })
    uni.showToast({ title: '登录成功', icon: 'success' })
    setTimeout(() => { safeReLaunch('/pages/admin/dashboard') }, 500)
  } catch (e) {
    uni.hideLoading()
    adminLoggingIn.value = false
    console.error('管理员登录失败:', e)
    uni.showModal({
      title: '登录失败',
      content: e.message || '请检查账号密码后重试',
      showCancel: false,
      confirmText: '知道了'
    })
  }
}
</script>

<style lang="scss" scoped>
.login {
  min-height: 100vh;
  background: #F4F7FB;
  display: flex;
  flex-direction: column;

  &__hero {
    position: relative;
    overflow: hidden;
    background: linear-gradient(155deg, #0D223D 0%, #163761 60%, #1E4D84 100%);
    padding: 80rpx 36rpx 76rpx;
  }

  &__hero-glow {
    position: absolute;
    width: 380rpx;
    height: 380rpx;
    top: -120rpx;
    right: -100rpx;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(96, 165, 250, 0.24) 0%, rgba(96, 165, 250, 0) 70%);
    pointer-events: none;
  }

  &__back {
    display: inline-flex;
    align-items: center;
    gap: 4rpx;
    padding: 8rpx 20rpx 8rpx 14rpx;
    border-radius: 999rpx;
    background: rgba(255, 255, 255, 0.12);
    border: 1rpx solid rgba(255, 255, 255, 0.18);
    margin-bottom: 32rpx;
    position: relative;
    z-index: 2;

    &-icon {
      font-size: 34rpx;
      color: #FFFFFF;
      line-height: 1;
      margin-top: -2rpx;
    }

    &-text {
      font-size: 23rpx;
      color: rgba(255, 255, 255, 0.92);
    }
  }

  &__hero-content {
    position: relative;
    z-index: 1;
    display: flex;
    align-items: center;
    gap: 22rpx;
  }

  &__brand-icon {
    width: 88rpx;
    height: 88rpx;
    border-radius: 22rpx;
    background: rgba(255, 255, 255, 0.12);
    border: 1rpx solid rgba(255, 255, 255, 0.22);
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
  }

  &__brand-img {
    width: 54rpx;
    height: 54rpx;
  }

  &__hero-copy {
    display: flex;
    flex-direction: column;
    gap: 6rpx;
  }

  &__app-name {
    font-size: 40rpx;
    font-weight: 700;
    color: #FFFFFF;
    letter-spacing: 2rpx;
  }

  &__app-desc {
    font-size: 24rpx;
    color: rgba(219, 234, 254, 0.82);
  }

  &__main {
    flex: 1;
    margin-top: -32rpx;
    border-radius: 36rpx 36rpx 0 0;
    background: #F4F7FB;
    position: relative;
    z-index: 2;
    padding: 36rpx 32rpx calc(48rpx + env(safe-area-inset-bottom));
  }

  &__segment {
    display: flex;
    background: #E8EEF6;
    border-radius: 20rpx;
    padding: 8rpx;
    margin-bottom: 28rpx;
    gap: 6rpx;
  }

  &__card {
    background: #FFFFFF;
    border-radius: 24rpx;
    padding: 36rpx 32rpx 40rpx;
    border: 1rpx solid rgba(15, 39, 68, 0.06);
    box-shadow: 0 10rpx 28rpx rgba(15, 39, 68, 0.05);
  }

  &__role-banner {
    display: flex;
    align-items: center;
    gap: 22rpx;
  }

  &__role-icon-box {
    width: 88rpx;
    height: 88rpx;
    border-radius: 22rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;

    &--student { background: #EEF4FF; }
    &--volunteer { background: #ECFDF5; }
    &--teacher { background: #F0F4FA; }
    &--admin { background: #F1F5F9; }
  }

  &__role-icon {
    width: 48rpx;
    height: 48rpx;
  }

  &__role-meta {
    flex: 1;
    min-width: 0;
  }

  &__role-title {
    display: block;
    font-size: 32rpx;
    font-weight: 700;
    color: #0F2744;
  }

  &__role-desc {
    display: block;
    margin-top: 6rpx;
    font-size: 23rpx;
    color: #64748B;
    line-height: 1.45;
  }

  &__divider {
    height: 1rpx;
    background: rgba(15, 39, 68, 0.07);
    margin: 30rpx 0;
  }

  &__wx-panel {
    display: flex;
    flex-direction: column;
    align-items: stretch;
  }

  &__wx-tip {
    display: block;
    font-size: 25rpx;
    color: #5A6B82;
    line-height: 1.6;
    margin-bottom: 32rpx;
  }

  &__section {
    margin-bottom: 28rpx;
  }

  &__field {
    margin-bottom: 22rpx;
    &:last-child { margin-bottom: 0; }
  }

  &__input-label {
    display: block;
    font-size: 24rpx;
    font-weight: 600;
    color: #334155;
    margin-bottom: 10rpx;
  }

  &__input {
    width: 100%;
    height: 88rpx;
    background: #F8FAFC;
    border: 2rpx solid #E2E8F0;
    border-radius: 16rpx;
    padding: 0 24rpx;
    font-size: 28rpx;
    color: #0F2744;
    box-sizing: border-box;

    &:focus {
      background: #FFFFFF;
      border-color: #2563EB;
    }
  }

  &__picker {
    width: 100%;
    height: 88rpx;
    background: #F8FAFC;
    border: 2rpx solid #E2E8F0;
    border-radius: 16rpx;
    padding: 0 24rpx;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    justify-content: space-between;

    &-text { font-size: 28rpx; color: #0F2744; }
    &-placeholder { font-size: 28rpx; color: #94A3B8; }
    &-arrow { font-size: 32rpx; color: #94A3B8; }
  }

  &__switch-link {
    text-align: center;
    margin-top: 28rpx;

    &-text {
      font-size: 25rpx;
      color: #2563EB;
      font-weight: 500;
    }
  }

  &__submit {
    width: 100%;
    height: 96rpx;
    border-radius: 18rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    border: none;
    transition: transform 0.15s ease, opacity 0.15s ease;

    &--wx {
      background: linear-gradient(135deg, #07C160 0%, #05A853 100%);
      box-shadow: 0 10rpx 24rpx rgba(7, 193, 96, 0.25);
    }

    &--teacher {
      background: linear-gradient(135deg, #163761 0%, #1E4D84 100%);
      box-shadow: 0 10rpx 24rpx rgba(22, 55, 97, 0.24);
    }

    &--admin {
      background: linear-gradient(135deg, #334155 0%, #1E293B 100%);
      box-shadow: 0 10rpx 24rpx rgba(30, 41, 59, 0.22);
    }

    &--hover {
      transform: scale(0.985);
      opacity: 0.94;
    }

    &::after {
      display: none;
    }

    &-text {
      font-size: 31rpx;
      color: #FFFFFF;
      font-weight: 600;
      letter-spacing: 3rpx;
    }
  }
}

.segment-item {
  flex: 1;
  height: 70rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.18s ease, box-shadow 0.18s ease;

  &--active {
    background: #FFFFFF;
    box-shadow: 0 4rpx 12rpx rgba(15, 39, 68, 0.08);

    .segment-item__text {
      color: #0F2744;
      font-weight: 700;
    }
  }

  &__text {
    font-size: 25rpx;
    color: #64748B;
    font-weight: 500;
  }
}
</style>
