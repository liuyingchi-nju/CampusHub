<!--
页面：登录页
路由：/login
定位：完成手机号和密码登录，并建立前端认证状态。

需要展示/交互：
1. 手机号、密码输入，必填与长度校验，显示后端错误信息。
2. 登录成功后由后端建立 HTTP Session Cookie，前端保存用户资料快照，
   再跳转到 redirect 指定页面或首页。
3. 提供前往注册页的入口。
4. 已登录用户进入该页时应直接跳转首页。

可能依赖接口：
POST /api/v1/auth/login
-->
<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import './account-pages.css'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const form = reactive({ phone: '', password: '' })
const errors = reactive({ phone: '', password: '', server: '' })
const submitting = ref(false)

async function submit() {
  errors.phone = form.phone.trim() ? '' : '请输入手机号'
  errors.password = form.password ? '' : '请输入密码'
  errors.server = ''
  if (errors.phone || errors.password || submitting.value) return
  submitting.value = true
  try {
    await auth.login({ phone: form.phone.trim(), password: form.password })
    const redirect = route.query.redirect
    await router.replace(typeof redirect === 'string' && redirect.startsWith('/') && !redirect.startsWith('//') ? redirect : '/')
  } catch (error) {
    errors.server = error.message || '登录失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="account-page account-auth-page">
    <section class="account-card account-auth-card">
      <router-link class="account-brand" to="/welcome">CampusHub <span>校园互助</span></router-link>
      <h1>欢迎回来</h1>
      <p class="account-muted">登录后，继续发现身边的互助机会。</p>
      <p v-if="route.query.registered" class="account-success">注册成功，请登录。</p>
      <form class="account-form" novalidate @submit.prevent="submit">
        <label for="login-phone">手机号</label>
        <input id="login-phone" v-model="form.phone" type="tel" autocomplete="tel" maxlength="20" placeholder="请输入手机号" :aria-invalid="Boolean(errors.phone)" @input="errors.phone = ''">
        <small v-if="errors.phone" class="account-error">{{ errors.phone }}</small>
        <label for="login-password">密码</label>
        <input id="login-password" v-model="form.password" type="password" autocomplete="current-password" placeholder="请输入密码" :aria-invalid="Boolean(errors.password)" @input="errors.password = ''">
        <small v-if="errors.password" class="account-error">{{ errors.password }}</small>
        <p v-if="errors.server" class="account-alert" role="alert">{{ errors.server }}</p>
        <button class="account-button" type="submit" :disabled="submitting">{{ submitting ? '登录中…' : '登录' }}</button>
      </form>
      <p class="account-bottom">还没有账号？ <router-link to="/register">立即注册</router-link></p>
    </section>
  </main>
</template>
