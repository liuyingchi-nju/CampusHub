<script setup>
import { ArrowLeftIcon } from 'tdesign-icons-vue-next'
import { useRouter } from 'vue-router'

import BrandLogo from './BrandLogo.vue'

const router = useRouter()
</script>

<template>
  <main class="not-found-page">
    <t-card class="not-found-card" :bordered="false">
      <BrandLogo class="not-found-brand" :show-subtitle="false" :size="48" />
      <div class="code">404</div>
      <h1>页面不存在或链接已失效</h1>
      <p>你访问的地址可能已经移动，请返回继续使用 CampusHub。</p>
      <t-button size="large" theme="primary" shape="round" @click="router.back()"><ArrowLeftIcon /> 返回上一页</t-button>
    </t-card>
  </main>
</template>

<style scoped>
.not-found-page{min-height:100vh;padding:24px;display:grid;place-items:center;background:radial-gradient(circle at 50% 15%,rgba(0,82,217,.1),transparent 340px),#f5f8fc}.not-found-card{width:min(100%,590px);padding:44px 32px 52px;text-align:center;border:1px solid var(--app-border);border-radius:24px;box-shadow:0 24px 65px rgba(16,64,120,.1)}.not-found-brand{display:flex;width:fit-content;margin:0 auto 18px}.code{color:var(--app-primary);font-size:clamp(70px,14vw,112px);font-weight:800;line-height:1;letter-spacing:-.07em;opacity:.95}.not-found-card h1{margin-top:18px;font-size:25px}.not-found-card p{max-width:420px;margin:10px auto 24px;color:var(--app-text-secondary)}.not-found-card .t-button{margin:4px}
.not-found-card {
  padding: 32px;
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}
</style>
