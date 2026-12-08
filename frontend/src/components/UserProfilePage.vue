<!--
页面：个人主页 / 个人工作台
路由：/my/profile
定位：当前登录用户的私人工作台，与公开用户主页严格区分。

需要展示/交互：
1. 当前用户头像、用户名、学校、学号、信用分和平均评分。
2. 编辑资料、上传头像和注销账号。
3. 导航入口：我的需求、我的接单、会话中心、发布需求。
4. 可增加草稿数、进行中需求数、待确认接单数、未读会话数等总览组件。
5. 不展示“他人的公开主页”结构；注销账号需要二次确认并说明历史数据保留。

可能依赖接口：
GET /api/v1/users/me
PUT /api/v1/users/me
POST /api/v1/files/upload
DELETE /api/v1/users/me
GET /api/v1/acceptances/me
GET /api/v1/acceptances/publisher/me
GET /api/v1/conversations
-->
<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fileApi } from '../api'
import { useAuthStore } from '../stores/auth'
import './account-pages.css'

const router = useRouter()
const auth = useAuthStore()
const profile = ref(null)
const loading = ref(true)
const busy = ref(false)
const editing = ref(false)
const error = ref('')
const success = ref('')
const form = reactive({ name: '', schoolId: '', studentId: '', avatarUrl: '' })

function fillForm(user) {
  form.name = user.name || ''
  form.schoolId = user.schoolId == null ? '' : String(user.schoolId)
  form.studentId = user.studentId || ''
  form.avatarUrl = user.avatarUrl || ''
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    profile.value = await auth.refreshUser()
    fillForm(profile.value)
  } catch (cause) {
    error.value = cause.message || '无法加载个人资料'
  } finally {
    loading.value = false
  }
}

async function save() {
  error.value = ''
  success.value = ''
  if (!form.name.trim() || form.name.trim().length > 64) { error.value = '用户名需为 1–64 字'; return }
  if (form.studentId.trim().length > 64) { error.value = '学号不能超过 64 字'; return }
  if (form.schoolId && (!/^[1-9]\d*$/.test(form.schoolId) || !Number.isSafeInteger(Number(form.schoolId)))) { error.value = '学校 ID 必须为正整数'; return }
  busy.value = true
  try {
    profile.value = await auth.updateProfile({
      name: form.name.trim(), studentId: form.studentId.trim(), avatarUrl: form.avatarUrl,
      ...(form.schoolId ? { schoolId: Number(form.schoolId) } : {}),
    })
    fillForm(profile.value)
    editing.value = false
    success.value = '资料已保存'
  } catch (cause) {
    error.value = cause.message || '保存失败'
  } finally {
    busy.value = false
  }
}

async function uploadAvatar(event) {
  const file = event.target.files?.[0]
  if (!file) return
  error.value = ''
  success.value = ''
  if (!file.type.startsWith('image/')) { error.value = '请选择图片文件'; return }
  busy.value = true
  try {
    const result = await fileApi.uploadImage(file)
    profile.value = await auth.updateProfile({ avatarUrl: result.url })
    fillForm(profile.value)
    success.value = '头像已更新'
  } catch (cause) {
    error.value = cause.message || '头像上传失败'
  } finally {
    busy.value = false
    event.target.value = ''
  }
}

async function logout() {
  await auth.logout()
  await router.replace({ name: 'login' })
}

async function cancelAccount() {
  if (!window.confirm('确定注销账号吗？账号无法再登录，但历史需求、接单与评价数据会保留。')) return
  busy.value = true
  error.value = ''
  try {
    await auth.cancelAccount()
    await router.replace({ name: 'welcome' })
  } catch (cause) {
    error.value = cause.message || '注销失败'
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <main class="account-page">
    <div class="account-shell">
      <header class="account-topbar"><router-link class="account-brand" to="/">CampusHub <span>校园互助</span></router-link><nav><router-link to="/">需求广场</router-link><router-link to="/my/demands">我的需求</router-link><button class="account-text-button" type="button" @click="logout">退出登录</button></nav></header>
      <p v-if="loading" class="account-muted">正在加载个人资料…</p>
      <template v-else-if="profile">
        <section class="account-card account-section">
          <div class="account-profile-head">
            <img v-if="profile.avatarUrl" class="account-avatar" :src="profile.avatarUrl" alt="我的头像">
            <div v-else class="account-avatar" aria-hidden="true">{{ profile.name?.charAt(0) || '我' }}</div>
            <div><h1>{{ profile.name }}</h1><p class="account-muted">我的个人工作台 · 学校 ID {{ profile.schoolId ?? '未填写' }}</p></div>
          </div>
          <div class="account-stats">
            <div class="account-stat"><strong>{{ profile.creditScore ?? '—' }}</strong><span>信用分</span></div>
            <div class="account-stat"><strong>{{ profile.ratingAvg ?? '—' }}</strong><span>平均评分 · 每日更新</span></div>
            <div class="account-stat"><strong>{{ profile.studentId || '未填写' }}</strong><span>学号</span></div>
          </div>
          <div class="account-actions"><button class="account-button account-button-secondary" type="button" @click="editing = !editing">{{ editing ? '收起编辑' : '编辑资料' }}</button><label class="account-upload">上传头像<input type="file" accept="image/*" :disabled="busy" @change="uploadAvatar"></label></div>
          <p v-if="error" class="account-alert" role="alert">{{ error }}</p>
          <p v-if="success" class="account-success" role="status">{{ success }}</p>
          <form v-if="editing" class="account-form" novalidate @submit.prevent="save">
            <label for="profile-name">用户名</label><input id="profile-name" v-model="form.name" maxlength="64">
            <label for="profile-school">学校 ID</label><input id="profile-school" v-model="form.schoolId" inputmode="numeric">
            <label for="profile-student">学号</label><input id="profile-student" v-model="form.studentId" maxlength="64">
            <button class="account-button" type="submit" :disabled="busy">{{ busy ? '保存中…' : '保存资料' }}</button>
          </form>
        </section>
        <section class="account-card account-section"><h2>快捷入口</h2><div class="account-link-grid"><router-link to="/my/demands">我的需求 →</router-link><router-link to="/my/acceptances">我的接单 →</router-link><router-link to="/my/conversations">会话中心 →</router-link><router-link to="/create/demand">发布需求 →</router-link></div></section>
        <section class="account-card account-section"><h2>账号管理</h2><p class="account-muted">注销后账号无法继续登录；历史业务数据将保留。</p><div class="account-actions"><button class="account-button account-button-danger" type="button" :disabled="busy" @click="cancelAccount">注销账号</button></div></section>
      </template>
      <section v-else class="account-card account-section"><p class="account-alert" role="alert">{{ error || '无法加载个人资料' }}</p><button class="account-button" type="button" @click="load">重试</button></section>
    </div>
  </main>
</template>
