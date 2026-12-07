<!--
页面：用户公开主页
路由：/user/:id
定位：展示其他用户时可见的公开信息和履约记录。

需要展示：
1. 用户名称、头像、学校、信用分、平均评分和注册时间。
2. 该用户作为接单者收到的评价列表、评分分布和近期履约情况。
3. 该用户的公开需求列表入口。
4. 不展示手机号、学号、账号状态、注销入口等敏感或私人信息。

注意：
1. 当前后端 UserResponse 仍包含手机号和学号，页面层不得直接展示这些字段。
2. 上传头像和注销账号只在 /my/profile 中提供。
3. 平均评分每天更新，因此页面需要注明“评分每日更新”。

可能依赖接口：
GET /api/v1/users/{userId}
GET /api/v1/users/{userId}/comments
GET /api/v1/demands?publisherId={userId}
-->
<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { commentApi, demandApi, STATUS, userApi } from '../api'
import { useAuthStore } from '../stores/auth'
import './account-pages.css'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const user = ref(null)
const comments = ref([])
const demands = ref([])
const page = ref(0)
const totalPages = ref(0)
const loading = ref(true)
const commentsLoading = ref(false)
const error = ref('')
const commentsError = ref('')
const demandsError = ref('')
const userId = computed(() => String(route.params.id || ''))
const pageScoreCounts = computed(() => [5, 4, 3, 2, 1].map((score) => ({
  score,
  count: comments.value.filter((comment) => comment.score === score).length,
})))

function dateText(value) {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleDateString('zh-CN')
}

async function loadComments(nextPage = 0) {
  commentsLoading.value = true
  commentsError.value = ''
  try {
    const result = await commentApi.received(userId.value, { page: nextPage, size: 10 })
    comments.value = result.content || []
    page.value = result.page || 0
    totalPages.value = result.totalPages || 0
  } catch (cause) {
    commentsError.value = cause.message || '评价加载失败'
  } finally {
    commentsLoading.value = false
  }
}

async function load(id) {
  if (!/^\d+$/.test(id)) { error.value = '用户地址无效'; loading.value = false; return }
  if (auth.isCurrentUser(id)) { await router.replace({ name: 'userProfile' }); return }
  loading.value = true
  error.value = ''
  user.value = null
  comments.value = []
  demands.value = []
  try {
    user.value = await userApi.get(id)
  } catch (cause) {
    error.value = cause.message || '用户资料加载失败'
    loading.value = false
    return
  }
  loading.value = false
  await Promise.all([
    loadComments(0),
    demandApi.list({ publisherId: id, status: STATUS.demand.OPEN, page: 0, size: 5 }).then((result) => {
      demands.value = result.content || []
    }).catch((cause) => { demandsError.value = cause.message || '公开需求加载失败' }),
  ])
}

watch(userId, load, { immediate: true })
</script>

<template>
  <main class="account-page">
    <div class="account-shell">
      <header class="account-topbar"><router-link class="account-brand" to="/">CampusHub <span>校园互助</span></router-link><nav><router-link to="/">需求广场</router-link><router-link to="/my/profile">我的主页</router-link></nav></header>
      <p v-if="loading" class="account-muted">正在加载用户主页…</p>
      <section v-else-if="!user" class="account-card account-section"><p class="account-alert" role="alert">{{ error || '未找到该用户' }}</p><router-link to="/">返回需求广场</router-link></section>
      <template v-else>
        <section class="account-card account-section">
          <div class="account-profile-head">
            <img v-if="user.avatarUrl" class="account-avatar" :src="user.avatarUrl" alt="用户头像">
            <div v-else class="account-avatar" aria-hidden="true">{{ user.name?.charAt(0) || '用' }}</div>
            <div><h1>{{ user.name }}</h1><p class="account-muted">学校 ID {{ user.schoolId ?? '未填写' }} · {{ dateText(user.createdAt) }} 加入</p></div>
          </div>
          <div class="account-stats"><div class="account-stat"><strong>{{ user.creditScore ?? '—' }}</strong><span>信用分</span></div><div class="account-stat"><strong>{{ user.ratingAvg ?? '—' }}</strong><span>平均评分 · 每日更新</span></div><div class="account-stat"><strong>{{ user.id }}</strong><span>用户编号</span></div></div>
        </section>
        <section class="account-card account-section">
          <h2>近期评价</h2>
          <p v-if="commentsError" class="account-alert" role="alert">{{ commentsError }}</p>
          <p v-if="commentsLoading" class="account-muted">正在加载评价…</p>
          <p v-else-if="!comments.length && !commentsError" class="account-empty">暂无评价</p>
          <template v-else-if="comments.length">
            <div class="account-score-summary"><p class="account-muted">本页评价评分分布</p><div v-for="row in pageScoreCounts" :key="row.score" class="account-score-row"><span>{{ row.score }} 星</span><div class="account-score-track"><div :style="{ width: `${row.count / comments.length * 100}%` }" /></div><span>{{ row.count }}</span></div></div>
            <ul class="account-list"><li v-for="comment in comments" :key="comment.id"><strong>{{ comment.score }} / 5 分</strong> <span class="account-muted">· {{ dateText(comment.createdAt) }}</span><p>{{ comment.content || '未填写评价内容' }}</p></li></ul>
          </template>
          <div v-if="totalPages > 1" class="account-pagination"><button class="account-button account-button-secondary" type="button" :disabled="commentsLoading || page === 0" @click="loadComments(page - 1)">上一页</button><span>{{ page + 1 }} / {{ totalPages }}</span><button class="account-button account-button-secondary" type="button" :disabled="commentsLoading || page >= totalPages - 1" @click="loadComments(page + 1)">下一页</button></div>
        </section>
        <section class="account-card account-section"><h2>正在发布的需求</h2><p v-if="demandsError" class="account-alert" role="alert">{{ demandsError }}</p><p v-else-if="!demands.length" class="account-empty">暂无公开需求</p><ul v-else class="account-list"><li v-for="demand in demands" :key="demand.id"><router-link :to="{ name: 'demandDetail', params: { id: demand.id } }">{{ demand.title }}</router-link><p class="account-muted">{{ demand.category || '未分类' }} · {{ dateText(demand.createdAt) }}</p></li></ul></section>
      </template>
    </div>
  </main>
</template>
