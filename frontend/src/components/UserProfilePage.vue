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
import { AddIcon, ChatIcon, CheckCircleIcon, EditIcon, TaskIcon, UploadIcon } from 'tdesign-icons-vue-next'
import { fileApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { campusLabel, campusOptions, isCampusId } from '../utils/campus'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
import AppFeedbackDialog from './AppFeedbackDialog.vue'
import AppFrame from './AppFrame.vue'

const router = useRouter()
const auth = useAuthStore()
const profile = ref(null)
const loading = ref(true)
const busy = ref(false)
const editing = ref(false)
const error = ref('')
const success = ref('')
const loggingOut = ref(false)
const cancelVisible = ref(false)
const accountError = ref('')
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [])
const form = reactive({ name: '', schoolId: '', studentId: '', avatarUrl: '' })
const schoolOptions = campusOptions.map((campus) => ({ value: String(campus.value), label: campus.label }))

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
  if (form.schoolId && !isCampusId(form.schoolId)) { error.value = '请选择有效的校区'; return }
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
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await auth.logout()
    await router.replace({ name: 'login' })
  } finally {
    loggingOut.value = false
  }
}

function openCancelAccount() {
  accountError.value = ''
  cancelVisible.value = true
}

async function cancelAccount() {
  if (busy.value) return
  busy.value = true
  accountError.value = ''
  try {
    await auth.cancelAccount()
    cancelVisible.value = false
    await router.replace({ name: 'welcome' })
  } catch (cause) {
    accountError.value = cause.message || '注销失败'
  } finally {
    busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <AppFrame active="profile">
    <div class="profile-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="profile-banner" aria-label="个人主页页头">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1>个人主页</h1>
          </div>
          <p>管理个人资料、查看信用信息与常用入口。</p>
        </div>
      </section>
    </div>

    <div v-if="loading" class="profile-loading"><t-loading text="正在加载个人资料…" /></div>
    <template v-else-if="profile">
      <t-card class="profile-card" :bordered="false">
        <div class="profile-main">
          <t-avatar size="82px" :image="profile.avatarUrl || undefined">{{ profile.name?.charAt(0) || '我' }}</t-avatar>
          <div class="profile-copy">
            <div class="profile-name-row"><h2>{{ profile.name }}</h2><t-tag theme="primary" variant="light">校园身份已验证</t-tag></div>
            <p>{{ campusLabel(profile.schoolId) }} · 学号 {{ profile.studentId || '未填写' }}</p>
          </div>
          <div class="profile-actions">
            <t-button variant="outline" @click="editing = !editing"><EditIcon /> {{ editing ? '收起编辑' : '编辑资料' }}</t-button>
            <label class="upload-button"><UploadIcon /> 上传头像<input type="file" accept="image/*" :disabled="busy" @change="uploadAvatar" /></label>
          </div>
        </div>
        <div class="profile-stats">
          <div><span>信用积分</span><strong>{{ profile.creditScore ?? '—' }}</strong></div>
          <div><span>平均评分</span><strong>{{ profile.ratingAvg ?? '—' }}</strong><small>每日更新</small></div>
          <div><span>学号</span><strong class="student-id">{{ profile.studentId || '未填写' }}</strong></div>
        </div>
        <t-alert v-if="error" theme="error" :message="error" show-icon />
        <t-alert v-if="success" theme="success" :message="success" show-icon />
        <form v-if="editing" class="edit-form" novalidate @submit.prevent="save">
          <div><label for="profile-name">用户名</label><t-input id="profile-name" v-model="form.name" size="large" :maxlength="64" /></div>
          <div>
            <label for="profile-school">校区</label>
            <t-select id="profile-school" v-model="form.schoolId" :options="schoolOptions" size="large" clearable placeholder="请选择校区" />
          </div>
          <div><label for="profile-student">学号</label><t-input id="profile-student" v-model="form.studentId" size="large" :maxlength="64" /></div>
          <div class="form-action"><t-button type="submit" theme="primary" :loading="busy">保存资料</t-button></div>
        </form>
      </t-card>

      <section class="profile-section">
        <h2 class="app-section-title">快捷入口</h2>
        <div class="quick-grid">
          <RouterLink to="/my/demands"><span><TaskIcon /></span><div><strong>我的请求</strong><p>管理已发布的请求和草稿</p></div></RouterLink>
          <RouterLink to="/my/acceptances"><span><CheckCircleIcon /></span><div><strong>我的互助</strong><p>查看参与的互助进度</p></div></RouterLink>
          <RouterLink to="/my/conversations"><span><ChatIcon /></span><div><strong>消息</strong><p>继续和同学聊天</p></div></RouterLink>
          <RouterLink to="/create/demand"><span><AddIcon /></span><div><strong>发布请求</strong><p>描述需要的帮助</p></div></RouterLink>
        </div>
      </section>

      <t-card class="danger-card" :bordered="false">
        <div><h2>账号管理</h2><p>注销后账号无法继续登录，历史请求、互助和评价记录仍会保留。</p></div>
        <t-button theme="danger" variant="outline" :disabled="busy" @click="openCancelAccount">注销账号</t-button>
      </t-card>

      <div class="logout-row">
        <t-button class="logout-button" theme="danger" size="large" :loading="loggingOut" @click="logout">退出登录</t-button>
      </div>
    </template>
    <t-card v-else :bordered="false"><t-empty :description="error || '无法加载个人资料'"><template #action><t-button @click="load">重试</t-button></template></t-empty></t-card>
    <AppFeedbackDialog
      :visible="cancelVisible"
      title="注销账号"
      heading="确定要注销账号吗？"
      message="注销后账号无法继续登录，历史请求、互助和评价记录仍会保留。"
      tone="danger"
      confirm-text="确认注销"
      confirm-theme="danger"
      cancel-text="取消"
      :busy="busy"
      :error="accountError"
      @confirm="cancelAccount"
      @cancel="cancelVisible = false"
    />
  </AppFrame>
</template>

<style scoped>
.profile-heading{display:flex;align-items:flex-end;justify-content:space-between;gap:20px;margin-bottom:24px}.profile-heading p{margin-top:7px;color:var(--app-text-secondary)}.page-kicker{color:var(--app-primary);font-size:10px;font-weight:700;letter-spacing:.12em}.profile-loading{min-height:360px;display:grid;place-items:center}.profile-card{padding:28px;border:1px solid var(--app-border);border-radius:18px}.profile-main{display:flex;align-items:center;gap:18px}.profile-copy{min-width:0;flex:1}.profile-name-row{display:flex;align-items:center;gap:10px}.profile-name-row h2{font-size:26px}.profile-copy p{margin-top:5px;color:var(--app-text-secondary);font-size:13px}.profile-actions{display:flex;gap:10px}.upload-button{min-height:32px;padding:6px 14px;display:inline-flex;align-items:center;gap:6px;border:1px solid #cbd7e6;border-radius:8px;color:var(--app-primary);cursor:pointer;font-size:14px}.upload-button input{display:none}.profile-stats{margin:26px 0 18px;display:grid;grid-template-columns:repeat(3,1fr);border:1px solid var(--app-border);border-radius:12px;background:#f8fbff}.profile-stats>div{padding:17px 20px;display:grid;gap:4px;border-left:1px solid var(--app-border)}.profile-stats>div:first-child{border-left:0}.profile-stats span,.profile-stats small{color:var(--app-text-secondary);font-size:11px}.profile-stats strong{color:#124b9d;font-size:25px}.profile-stats .student-id{font-size:17px}.edit-form{margin-top:20px;padding-top:20px;display:grid;grid-template-columns:repeat(3,1fr);gap:14px;border-top:1px solid var(--app-border)}.edit-form label{display:block;margin-bottom:6px;font-size:12px;font-weight:550}.form-action{grid-column:1/-1}.profile-section{margin-top:30px}.quick-grid{margin-top:14px;display:grid;grid-template-columns:repeat(4,1fr);gap:14px}.quick-grid a{padding:18px;display:flex;gap:12px;border:1px solid var(--app-border);border-radius:14px;background:white;transition:all .16s ease}.quick-grid a:hover{border-color:#a8c4ef;box-shadow:0 8px 24px rgba(0,82,217,.08);transform:translateY(-2px)}.quick-grid a>span{width:38px;height:38px;display:grid;place-items:center;flex:none;border-radius:10px;color:var(--app-primary);background:var(--app-primary-soft);font-size:19px}.quick-grid strong{color:#263c56;font-size:14px}.quick-grid p{margin-top:2px;color:var(--app-text-secondary);font-size:11px}.danger-card{margin-top:24px;padding:22px;display:grid;grid-template-columns:1fr auto;align-items:center;gap:20px;border:1px solid #f0d4d0;border-radius:16px}.danger-card h2{font-size:16px}.danger-card p{margin-top:4px;color:var(--app-text-secondary);font-size:12px}@media(max-width:850px){.quick-grid{grid-template-columns:repeat(2,1fr)}.edit-form{grid-template-columns:1fr}.form-action{grid-column:auto}}@media(max-width:600px){.profile-heading,.profile-main{align-items:flex-start;flex-direction:column}.profile-actions{flex-wrap:wrap}.profile-stats{grid-template-columns:1fr}.profile-stats>div{border-left:0;border-top:1px solid var(--app-border)}.profile-stats>div:first-child{border-top:0}.quick-grid{grid-template-columns:1fr}.danger-card{grid-template-columns:1fr}}
.upload-button {
  line-height: 1.2;
}

.upload-button > svg {
  display: block;
  flex: none;
}

.profile-banner-space {
  width: 100%;
  height: 0;
  margin-top: -30px;
}

.profile-banner {
  position: fixed;
  top: var(--app-business-header-height);
  left: 50%;
  z-index: 90;
  width: min(calc(100% - 40px), 1160px);
  min-width: 0;
  margin: 0;
  padding: 24px 0 20px;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px 24px;
  border: 0;
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: var(--app-page);
  box-shadow: none;
  transform: translateX(-50%);
}

.banner-info {
  min-width: 0;
  flex: 1;
}

.banner-title-line {
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 12px;
}

.profile-banner h1 {
  min-width: 0;
  margin: 0;
  overflow: hidden;
  color: #172b45;
  font-size: clamp(21px, 2.2vw, 29px);
  font-weight: 700;
  line-height: 1.35;
  letter-spacing: -0.02em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.profile-banner p {
  margin-top: 5px;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout-row {
  margin-top: 24px;
  display: flex;
  justify-content: flex-end;
}

.logout-button {
  min-width: 120px;
  border-color: #d92d20 !important;
  color: #fff !important;
  background: #d92d20 !important;
}

.logout-button:hover {
  border-color: #b42318 !important;
  background: #b42318 !important;
}

@media (max-width: 760px) {
  .profile-banner-space {
    margin-top: -20px;
  }

  .profile-banner {
    width: calc(100% - 28px);
  }
}

.profile-card {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.profile-stats {
  margin: 24px 0 20px;
  border: 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.profile-stats > div {
  padding: 16px 20px;
}

.profile-section {
  margin-top: 28px;
}

.quick-grid {
  margin-top: 16px;
  gap: 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
}

.quick-grid a {
  padding: 22px 18px;
  border: 0;
  border-radius: 0;
  background: transparent;
  box-shadow: none;
}

.quick-grid a + a {
  border-left: 1px solid var(--app-border);
}

.quick-grid a:hover {
  border-color: transparent;
  background: #f7faff;
  box-shadow: none;
  transform: none;
}

.danger-card {
  margin-top: 24px;
  padding: var(--app-card-padding);
  border-color: #f0d4d0;
  border-radius: var(--app-card-radius) !important;
  background: #fffafa;
  box-shadow: none;
}

@media (max-width: 850px) {
  .quick-grid a:nth-child(3) {
    border-left: 0;
  }

  .quick-grid a:nth-child(n + 3) {
    border-top: 1px solid var(--app-border);
  }
}

@media (max-width: 600px) {
  .quick-grid a + a {
    border-top: 1px solid var(--app-border);
    border-left: 0;
  }
}
</style>
