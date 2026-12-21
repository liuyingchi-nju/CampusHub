<script setup>
import { CheckCircleIcon } from 'tdesign-icons-vue-next'
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '../stores/auth'
import { formatPhone, isCompletePhone, phoneDigits } from '../utils/phone'
import BrandLogo from './BrandLogo.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const form = reactive({ phone: '', password: '' })
const errors = reactive({ phone: '', password: '', server: '' })
const submitting = ref(false)
const phoneTouched = ref(false)
const phoneDisplay = computed({
  get: () => formatPhone(form.phone),
  set: (value) => {
    form.phone = phoneDigits(value)
    errors.phone = phoneTouched.value && !isCompletePhone(form.phone)
      ? '请输入正确的手机号'
      : ''
  },
})

function validatePhone() {
  phoneTouched.value = true
  errors.phone = isCompletePhone(form.phone) ? '' : '请输入正确的手机号'
}

async function submit() {
  phoneTouched.value = true
  errors.phone = isCompletePhone(form.phone) ? '' : '请输入正确的手机号'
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
  <main class="auth-page">
    <div class="auth-shell">
      <section class="auth-intro" aria-hidden="true">
        <RouterLink to="/welcome" class="auth-brand auth-brand-light">
          <BrandLogo inverse :show-subtitle="false" />
        </RouterLink>
        <div>
          <span class="auth-eyebrow">校园互助服务平台</span>
          <h1>让需要被看见，<br />让帮助有回应。</h1>
          <p>发布请求、确认约定、完成评价，在清晰可信的流程里帮助身边的人。</p>
        </div>
        <ul>
          <li><CheckCircleIcon /> 校园身份验证</li>
          <li><CheckCircleIcon /> 互助过程留痕</li>
          <li><CheckCircleIcon /> 双向真实评价</li>
        </ul>
      </section>

      <section class="auth-form-panel">
        <div class="auth-form-inner">
          <RouterLink class="auth-brand auth-brand-mobile" to="/welcome">
            <BrandLogo :show-subtitle="false" />
          </RouterLink>
          <h2>欢迎回来</h2>
          <p>登录后继续发现身边的互助机会。</p>
          <t-alert v-if="route.query.registered" theme="success" message="注册成功，请使用新账号登录。" />

          <form class="auth-form" novalidate @submit.prevent="submit">
            <label for="login-phone">手机号</label>
            <t-input
              id="login-phone"
              v-model="phoneDisplay"
              size="large"
              clearable
              type="tel"
              inputmode="numeric"
              :maxlength="13"
              autocomplete="tel"
              placeholder="填写手机号"
              :status="errors.phone ? 'error' : 'default'"
              :tips="errors.phone || undefined"
              @blur="validatePhone"
            />
            <label for="login-password">密码</label>
            <t-input
              id="login-password"
              v-model="form.password"
              size="large"
              type="password"
              autocomplete="current-password"
              placeholder="请输入密码"
              :status="errors.password ? 'error' : 'default'"
              :tips="errors.password || undefined"
              @change="errors.password = ''"
            />
            <t-alert v-if="errors.server" theme="error" :message="errors.server" show-icon />
            <t-button type="submit" theme="primary" size="large" block :loading="submitting">
              {{ submitting ? '登录中…' : '登录' }}
            </t-button>
          </form>
          <p class="auth-bottom">还没有账号？<RouterLink to="/register">立即注册</RouterLink></p>
        </div>
      </section>
    </div>
  </main>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  padding: 28px;
  display: grid;
  place-items: center;
  background:
    radial-gradient(circle at 12% 15%, rgba(0, 82, 217, 0.09), transparent 360px),
    #f5f8fc;
}

.auth-shell {
  width: min(100%, 1020px);
  min-height: 620px;
  display: grid;
  grid-template-columns: 0.95fr 1.05fr;
  overflow: hidden;
  border: 1px solid #dfe8f3;
  border-radius: 24px;
  background: white;
  box-shadow: 0 28px 80px rgba(20, 64, 115, 0.12);
}

.auth-intro {
  padding: 48px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  color: white;
  background:
    radial-gradient(circle at 90% 10%, rgba(255, 255, 255, 0.2), transparent 260px),
    linear-gradient(145deg, #0052d9 0%, #176bd8 55%, #3a8be8 100%);
}

.auth-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: var(--app-text);
}

.auth-brand-light {
  color: white;
}

.auth-brand-mobile {
  display: none;
}

.auth-eyebrow {
  color: rgba(255, 255, 255, 0.76);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.1em;
}

.auth-intro h1 {
  margin: 14px 0 16px;
  font-size: 40px;
  font-weight: 700;
  line-height: 1.24;
  letter-spacing: -0.04em;
}

.auth-intro p {
  color: rgba(255, 255, 255, 0.8);
  font-size: 14px;
  line-height: 1.85;
}

.auth-intro ul {
  margin: 0;
  padding: 0;
  display: grid;
  gap: 12px;
  list-style: none;
  color: rgba(255, 255, 255, 0.88);
  font-size: 13px;
}

.auth-intro li {
  display: flex;
  align-items: center;
  gap: 8px;
}

.auth-form-panel {
  padding: 56px 60px;
  display: flex;
  align-items: center;
  background: white;
}

.auth-form-inner {
  width: 100%;
  max-width: 370px;
  margin: 0 auto;
}

.auth-form-inner h2 {
  color: #172b45;
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.03em;
}

.auth-form-inner > p {
  margin: 8px 0 28px;
  color: var(--app-text-secondary);
}

.auth-form {
  display: grid;
  gap: 9px;
}

.auth-form :deep(.t-alert) {
  margin: 4px 0;
}

.auth-form label {
  margin-top: 8px;
  color: #344054;
  font-size: 13px;
  font-weight: 550;
}

.auth-form > .t-button {
  margin-top: 12px;
  height: 44px;
}

.auth-bottom {
  margin-top: 24px !important;
  text-align: center;
  font-size: 13px;
}

.auth-bottom a {
  margin-left: 5px;
  color: var(--app-primary);
  font-weight: 550;
}

.auth-shell {
  border-color: var(--app-card-border);
  border-radius: 14px;
  box-shadow: 0 8px 28px rgba(20, 64, 115, 0.08);
}

.auth-intro {
  padding: 32px;
}

.auth-form-panel {
  padding: 32px;
}

@media (max-width: 800px) {
  .auth-shell {
    max-width: 500px;
    min-height: 0;
    grid-template-columns: 1fr;
  }

  .auth-intro {
    display: none;
  }

  .auth-form-panel {
    padding: 40px 28px;
  }

  .auth-brand-mobile {
    display: inline-flex;
    margin-bottom: 28px;
  }
}

@media (max-width: 480px) {
  .auth-page {
    padding: 14px;
  }

  .auth-form-panel {
    padding: 28px 22px;
  }
}
</style>
