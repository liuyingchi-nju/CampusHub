<script setup>
import { ArrowRightIcon, ChatIcon, CheckCircleIcon, StarIcon } from 'tdesign-icons-vue-next'
import { useRouter } from 'vue-router'

import { useAuthStore } from '../stores/auth'
import BrandLogo from './BrandLogo.vue'

const router = useRouter()
const auth = useAuthStore()
</script>

<template>
  <main class="welcome-page">
    <header class="welcome-header app-container">
      <div class="welcome-brand"><BrandLogo :show-subtitle="false" /><span class="welcome-badge">校园互助</span></div>
      <div class="welcome-actions">
        <t-button variant="text" @click="router.push({ name: auth.isLoggedIn ? 'home' : 'login' })">{{ auth.isLoggedIn ? '进入首页' : '登录' }}</t-button>
        <t-button v-if="!auth.isLoggedIn" theme="primary" shape="round" @click="router.push({ name: 'register' })">免费注册</t-button>
      </div>
    </header>

    <section class="welcome-hero app-container">
      <div class="hero-copy">
        <t-tag theme="primary" variant="light">可信赖的校园互助平台</t-tag>
        <h1>让校园里的每一份需要，<br /><span>都能被认真回应。</span></h1>
        <p>发布请求、确认约定、完成评价。清晰的流程让同学之间互相帮助更简单、更安心。</p>
        <div class="hero-buttons">
          <t-button size="large" theme="primary" shape="round" @click="router.push({ name: auth.isLoggedIn ? 'home' : 'register' })">
            {{ auth.isLoggedIn ? '进入互助广场' : '立即开始' }}<ArrowRightIcon />
          </t-button>
          <t-button size="large" variant="outline" @click="router.push({ name: 'login' })">已有账号，去登录</t-button>
        </div>
      </div>
      <t-card class="preview-card" :bordered="false">
        <div class="preview-head"><span>今日互助</span><t-tag theme="success" variant="light">进行中</t-tag></div>
        <div class="preview-task"><span><CheckCircleIcon /></span><div><strong>帮忙领取打印资料</strong><p>图书馆 → 教学楼 · 今天 18:00 前</p></div></div>
        <div class="preview-task"><span><ChatIcon /></span><div><strong>高数期中复习互助</strong><p>已经确认约定，等待完成</p></div></div>
        <div class="preview-footer"><span><StarIcon /> 双向评价</span><span>流程清晰 · 过程可追溯</span></div>
      </t-card>
    </section>

    <section class="welcome-steps app-container">
      <div><span>01</span><strong>发布请求</strong><p>说清时间、地点与交付方式。</p></div>
      <div><span>02</span><strong>确认约定</strong><p>通过站内消息明确双方约定。</p></div>
      <div><span>03</span><strong>完成评价</strong><p>确认结果后留下真实评价。</p></div>
    </section>
  </main>
</template>

<style scoped>
.welcome-page{min-height:100vh;padding-bottom:70px;background:radial-gradient(circle at 85% 10%,rgba(0,82,217,.1),transparent 360px),#f7faff}.welcome-header{height:76px;display:flex;align-items:center;justify-content:space-between}.welcome-brand{display:flex;align-items:center;gap:10px}.welcome-badge{padding:3px 7px;border-radius:5px;color:var(--app-primary);background:var(--app-primary-soft);font-size:10px}.welcome-actions{display:flex;gap:8px}.welcome-hero{padding:70px 0 60px;display:grid;grid-template-columns:1.1fr .9fr;align-items:center;gap:70px}.hero-copy h1{margin:18px 0;font-size:clamp(40px,5vw,62px);font-weight:700;line-height:1.16;letter-spacing:-.045em}.hero-copy h1 span{color:var(--app-primary)}.hero-copy>p{max-width:600px;color:#59697c;font-size:16px;line-height:1.85}.hero-buttons{margin-top:28px;display:flex;gap:12px}.preview-card{padding:26px;border:1px solid #d9e6f7;border-radius:20px;box-shadow:0 24px 60px rgba(16,64,120,.12)}.preview-head,.preview-task,.preview-footer{display:flex;align-items:center}.preview-head,.preview-footer{justify-content:space-between}.preview-head span{font-weight:650}.preview-task{gap:12px;padding:16px 0;border-bottom:1px solid var(--app-border)}.preview-task>span{width:38px;height:38px;display:grid;place-items:center;border-radius:10px;color:var(--app-primary);background:var(--app-primary-soft);font-size:19px}.preview-task strong{font-size:13px}.preview-task p{margin-top:3px;color:var(--app-text-secondary);font-size:11px}.preview-footer{padding-top:17px;color:var(--app-text-secondary);font-size:11px}.preview-footer span{display:flex;align-items:center;gap:5px}.welcome-steps{padding-top:18px;display:grid;grid-template-columns:repeat(3,1fr);gap:18px}.welcome-steps>div{padding:22px;border:1px solid var(--app-border);border-radius:14px;background:white}.welcome-steps span{color:var(--app-primary);font-size:11px;font-weight:700}.welcome-steps strong{display:block;margin-top:8px;font-size:17px}.welcome-steps p{margin-top:5px;color:var(--app-text-secondary);font-size:12px}@media(max-width:850px){.welcome-hero{grid-template-columns:1fr;gap:36px;padding-top:44px}.preview-card{max-width:580px}.welcome-steps{grid-template-columns:1fr}}@media(max-width:560px){.welcome-badge{display:none}.welcome-hero{padding-top:34px}.hero-copy h1{font-size:38px}.hero-buttons{flex-direction:column}.hero-buttons :deep(.t-button){width:100%}}
.preview-card {
  padding: var(--app-card-padding);
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.welcome-steps > div {
  padding: var(--app-card-padding);
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-card-shadow);
}
</style>
