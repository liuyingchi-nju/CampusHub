<script setup>
import { CheckCircleIcon } from 'tdesign-icons-vue-next'
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'

import { useAuthStore } from '../stores/auth'
import { formatPhone, isCompletePhone, phoneDigits } from '../utils/phone'
import AppFeedbackDialog from './AppFeedbackDialog.vue'
import BrandLogo from './BrandLogo.vue'

const router = useRouter()
const auth = useAuthStore()
const submitting = ref(false)
const phoneTouched = ref(false)
const successVisible = ref(false)
const form = reactive({ phone: '', password: '', confirm: '' })
const errors = reactive({ phone: '', password: '', confirm: '', server: '' })
const phoneDisplay = computed({
  get: () => formatPhone(form.phone),
  set: (value) => {
    form.phone = phoneDigits(value)
    errors.phone = phoneTouched.value && !isCompletePhone(form.phone) ? '请输入正确的手机号' : ''
  },
})

function validatePhone() {
  phoneTouched.value = true
  errors.phone = isCompletePhone(form.phone) ? '' : '请输入正确的手机号'
}

function randomDisplayName() {
  return `同学${Math.floor(100000 + Math.random() * 900000)}`
}

async function submit() {
  validatePhone()
  errors.password = form.password.length >= 6 && form.password.length <= 64 ? '' : '密码长度需为 6–64 位'
  errors.confirm = form.confirm === form.password ? '' : '两次输入的密码不一致'
  errors.server = ''
  if (errors.phone || errors.password || errors.confirm || submitting.value) return

  submitting.value = true
  try {
    await auth.register({
      name: randomDisplayName(),
      phone: form.phone,
      password: form.password,
    })
    await auth.login({ phone: form.phone, password: form.password })
    successVisible.value = true
  } catch (error) {
    errors.server = error.message || '注册失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}

async function enterHome() {
  successVisible.value = false
  await router.replace({ name: 'home' })
}
</script>

<template>
  <main class="register-page">
    <div class="register-shell">
      <aside class="register-intro">
        <RouterLink to="/welcome" class="register-brand">
          <BrandLogo inverse :show-subtitle="false" />
        </RouterLink>
        <div>
          <span class="eyebrow">加入校园互助社区</span>
          <h1>从一个清楚的约定，<br />开始一次可靠互助。</h1>
          <p>创建账号后即可发布请求、参加互助，并在完成后留下真实评价。</p>
        </div>
        <ul>
          <li><CheckCircleIcon /> 真实校园身份</li>
          <li><CheckCircleIcon /> 清晰互助记录</li>
          <li><CheckCircleIcon /> 安全友好的沟通环境</li>
        </ul>
      </aside>

      <section class="register-form-panel">
        <div class="register-form-inner">
          <RouterLink to="/welcome" class="register-brand mobile-brand">
            <BrandLogo :show-subtitle="false" />
          </RouterLink>
          <h2>创建账号</h2>
          <p>填写手机号和密码，立即加入 CampusHub。</p>

          <form class="register-form" novalidate @submit.prevent="submit">
            <div class="field">
              <label for="register-phone">手机号 <em>*</em></label>
              <t-input
                id="register-phone"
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
            </div>
            <div class="field">
              <label for="register-password">密码 <em>*</em></label>
              <t-input
                id="register-password"
                v-model="form.password"
                size="large"
                type="password"
                autocomplete="new-password"
                placeholder="6–64 位"
                :status="errors.password ? 'error' : 'default'"
                :tips="errors.password || undefined"
                @change="errors.password = ''"
              />
            </div>
            <div class="field">
              <label for="register-confirm">确认密码 <em>*</em></label>
              <t-input
                id="register-confirm"
                v-model="form.confirm"
                size="large"
                type="password"
                autocomplete="new-password"
                placeholder="再次输入密码"
                :status="errors.confirm ? 'error' : 'default'"
                :tips="errors.confirm || undefined"
                @change="errors.confirm = ''"
              />
            </div>
            <t-alert v-if="errors.server" theme="error" :message="errors.server" show-icon />
            <t-button type="submit" size="large" theme="primary" block :loading="submitting">
              {{ submitting ? '正在注册…' : '注册账号' }}
            </t-button>
          </form>
          <p class="form-bottom">已有账号？<button type="button" @click="router.back()">返回上一页</button></p>
        </div>
      </section>
    </div>

    <AppFeedbackDialog
      :visible="successVisible"
      title="注册成功"
      heading="账号创建成功"
      message="你已自动登录 CampusHub，可以直接进入主页开始使用。"
      confirm-text="进入主页"
      :show-cancel="false"
      @confirm="enterHome"
    />
  </main>
</template>

<style scoped>
.register-page{min-height:100vh;padding:28px;display:grid;place-items:center;background:#f5f8fc}.register-shell{width:min(100%,1080px);display:grid;grid-template-columns:.78fr 1.22fr;overflow:hidden;border:1px solid #dfe8f3;border-radius:24px;background:white;box-shadow:0 28px 80px rgba(20,64,115,.11)}.register-intro{padding:46px 40px;display:flex;flex-direction:column;justify-content:space-between;color:white;background:radial-gradient(circle at 90% 10%,rgba(255,255,255,.18),transparent 250px),linear-gradient(150deg,#0048bd,#1266db 58%,#438fe8)}.register-brand{display:inline-flex;align-items:center;gap:10px;color:white}.eyebrow{color:rgba(255,255,255,.74);font-size:11px;font-weight:600;letter-spacing:.1em}.register-intro h1{margin:14px 0 16px;font-size:34px;line-height:1.3;letter-spacing:-.035em}.register-intro p{color:rgba(255,255,255,.8);font-size:13px;line-height:1.8}.register-intro ul{margin:0;padding:0;display:grid;gap:11px;list-style:none;color:rgba(255,255,255,.86);font-size:12px}.register-intro li{display:flex;align-items:center;gap:8px}.register-form-panel{padding:45px 54px;display:flex;align-items:center}.register-form-inner{width:100%;max-width:560px;margin:0 auto}.register-form-inner h2{color:#172b45;font-size:29px;font-weight:700}.register-form-inner>p{margin:7px 0 24px;color:var(--app-text-secondary);font-size:13px}.register-brand.mobile-brand{display:none;margin-bottom:24px;color:var(--app-text)}.register-form{display:grid;gap:14px}.field{min-width:0;display:grid;gap:6px}.field label{color:#344054;font-size:12px;font-weight:550}.field em{color:#d92d20;font-style:normal}.register-form>.t-button{height:44px;margin-top:4px}.form-bottom{margin-top:20px;text-align:center;font-size:13px}.form-bottom button{margin-left:5px;padding:0;border:0;color:var(--app-primary);background:transparent;cursor:pointer;font-weight:550}.success-dialog{display:grid;grid-template-columns:46px minmax(0,1fr);align-items:center;gap:0 14px;text-align:left}.success-dialog>span{width:46px;height:46px;display:grid;place-items:center;border-radius:12px;color:#0f7a55;background:#eaf8f1;font-size:24px}.success-copy{min-width:0}.success-dialog h3{margin:0;color:#20364f;font-size:16px;font-weight:650;line-height:1.4}.success-dialog p{margin:5px 0 0;color:var(--app-text-secondary);font-size:13px;line-height:1.65}.success-dialog>.t-button{grid-column:1/-1;height:42px;margin-top:24px}:global(.register-success-modal){padding:0;overflow:hidden;border:1px solid #dfe7f1;border-radius:14px;background:#fff;box-shadow:0 24px 70px rgba(15,38,63,.24)}:global(.register-success-modal .t-dialog__header){padding:20px 26px 17px;border-bottom:1px solid #e5ebf2;color:#1d2e44;font-size:18px;font-weight:650;text-align:left}:global(.register-success-modal .t-dialog__body){padding:24px 26px 26px}@media(max-width:880px){.register-shell{max-width:620px;grid-template-columns:1fr}.register-intro{display:none}.register-form-panel{padding:38px 28px}.register-brand.mobile-brand{display:inline-flex}}@media(max-width:560px){.register-page{padding:14px}.register-form-panel{padding:28px 20px}}
.register-shell {
  border-color: var(--app-card-border);
  border-radius: 14px;
  box-shadow: 0 8px 28px rgba(20, 64, 115, 0.08);
}

.register-intro {
  padding: 32px;
}

.register-form-panel {
  padding: 32px;
}

@media (max-width: 880px) {
  .register-form-panel {
    padding: 32px 28px;
  }
}

@media (max-width: 560px) {
  .register-form-panel {
    padding: 28px 20px;
  }
}
</style>
