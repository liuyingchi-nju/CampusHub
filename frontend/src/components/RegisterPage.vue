<!--
页面：注册页
路由：/register
定位：创建普通用户账号。

需要展示/交互：
1. 用户名、手机号、密码、确认密码，以及可选的学校 ID、全局唯一学号。
2. 前端校验密码长度、两次密码一致性和必填字段。
3. 注册失败时展示手机号或学号重复、参数错误等后端提示。
4. 注册成功后引导用户前往登录页；注册接口不会自动建立登录 Session。

可能依赖接口：
POST /api/v1/auth/register
-->
<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import './account-pages.css'

const router = useRouter()
const auth = useAuthStore()
const form = reactive({ name: '', phone: '', password: '', confirm: '', schoolId: '', studentId: '' })
const errors = reactive({ name: '', phone: '', password: '', confirm: '', schoolId: '', studentId: '', server: '' })
const submitting = ref(false)

async function submit() {
  errors.name = form.name.trim() && form.name.trim().length <= 64 ? '' : '请输入不超过 64 字的用户名'
  errors.phone = form.phone.trim() && form.phone.trim().length <= 20 ? '' : '请输入不超过 20 字的手机号'
  errors.password = form.password.length >= 6 && form.password.length <= 64 ? '' : '密码长度需为 6–64 位'
  errors.confirm = form.confirm === form.password ? '' : '两次输入的密码不一致'
  errors.schoolId = !form.schoolId || (/^[1-9]\d*$/.test(form.schoolId) && Number.isSafeInteger(Number(form.schoolId))) ? '' : '学校 ID 必须为正整数'
  errors.studentId = form.studentId.trim().length <= 64 ? '' : '学号不能超过 64 字'
  errors.server = ''
  if (Object.entries(errors).some(([key, value]) => key !== 'server' && value) || submitting.value) return
  submitting.value = true
  try {
    await auth.register({
      name: form.name.trim(), phone: form.phone.trim(), password: form.password,
      ...(form.schoolId ? { schoolId: Number(form.schoolId) } : {}),
      ...(form.studentId.trim() ? { studentId: form.studentId.trim() } : {}),
    })
    await router.replace({ name: 'login', query: { registered: '1' } })
  } catch (error) {
    errors.server = error.message || '注册失败，请稍后重试'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main class="account-page account-auth-page">
    <section class="account-card account-auth-card">
      <router-link class="account-brand" to="/welcome">CampusHub <span>校园互助</span></router-link>
      <h1>创建账号</h1>
      <p class="account-muted">加入校园互助社区，从这里开始。</p>
      <form class="account-form" novalidate @submit.prevent="submit">
        <label for="register-name">用户名 <span>*</span></label>
        <input id="register-name" v-model="form.name" autocomplete="username" maxlength="64" placeholder="你的称呼" @input="errors.name = ''">
        <small v-if="errors.name" class="account-error">{{ errors.name }}</small>
        <label for="register-phone">手机号 <span>*</span></label>
        <input id="register-phone" v-model="form.phone" type="tel" autocomplete="tel" maxlength="20" placeholder="用于登录" @input="errors.phone = ''">
        <small v-if="errors.phone" class="account-error">{{ errors.phone }}</small>
        <label for="register-password">密码 <span>*</span></label>
        <input id="register-password" v-model="form.password" type="password" autocomplete="new-password" placeholder="6–64 位" @input="errors.password = ''">
        <small v-if="errors.password" class="account-error">{{ errors.password }}</small>
        <label for="register-confirm">确认密码 <span>*</span></label>
        <input id="register-confirm" v-model="form.confirm" type="password" autocomplete="new-password" placeholder="再次输入密码" @input="errors.confirm = ''">
        <small v-if="errors.confirm" class="account-error">{{ errors.confirm }}</small>
        <div class="account-fields-two">
          <div><label for="register-school">学校 ID（选填）</label><input id="register-school" v-model="form.schoolId" inputmode="numeric" placeholder="学校编号"><small v-if="errors.schoolId" class="account-error">{{ errors.schoolId }}</small></div>
          <div><label for="register-student">学号（选填）</label><input id="register-student" v-model="form.studentId" maxlength="64" placeholder="你的学号"><small v-if="errors.studentId" class="account-error">{{ errors.studentId }}</small></div>
        </div>
        <p v-if="errors.server" class="account-alert" role="alert">{{ errors.server }}</p>
        <button class="account-button" type="submit" :disabled="submitting">{{ submitting ? '注册中…' : '注册账号' }}</button>
      </form>
      <p class="account-bottom">已有账号？ <router-link to="/login">返回登录</router-link></p>
    </section>
  </main>
</template>
