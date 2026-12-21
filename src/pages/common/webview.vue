<template>
  <web-view v-if="url" :src="url"></web-view>
  <view v-else class="webview-empty">
    <text class="webview-empty__text">{{ errorText }}</text>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'

const url = ref('')
const errorText = ref('未提供有效的网页链接')

onLoad((options) => {
  if (!options?.url) return
  try {
    const decoded = decodeURIComponent(options.url).trim()
    if (/^https?:\/\//i.test(decoded)) {
      url.value = decoded
    } else {
      errorText.value = '链接格式不正确，无法打开'
    }
  } catch (e) {
    errorText.value = '链接解析失败，无法打开'
  }
})
</script>

<style scoped>
.webview-empty {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  padding: 40rpx;
}

.webview-empty__text {
  font-size: 28rpx;
  color: #64748b;
  text-align: center;
}
</style>
