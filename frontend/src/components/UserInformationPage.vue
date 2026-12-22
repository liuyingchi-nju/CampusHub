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
import { campusLabel } from '../utils/campus'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
import AppFrame from './AppFrame.vue'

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
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [() => user.value?.id])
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
    commentsError.value = cause.message || '暂时无法加载评价'
  } finally {
    commentsLoading.value = false
  }
}

async function load(id) {
  if (!/^\d+$/.test(id)) { error.value = '没有找到这位同学'; loading.value = false; return }
  if (auth.isCurrentUser(id)) { await router.replace({ name: 'userProfile' }); return }
  loading.value = true
  error.value = ''
  user.value = null
  comments.value = []
  demands.value = []
  try {
    user.value = await userApi.get(id)
  } catch (cause) {
    error.value = cause.message || '暂时无法加载用户资料'
    loading.value = false
    return
  }
  loading.value = false
  await Promise.all([
    loadComments(0),
    demandApi.list({ publisherId: id, status: STATUS.demand.OPEN, page: 0, size: 5 }).then((result) => {
      demands.value = result.content || []
    }).catch((cause) => { demandsError.value = cause.message || '暂时无法加载公开请求' }),
  ])
}

watch(userId, load, { immediate: true })
</script>

<template>
  <AppFrame>
    <div class="user-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="user-banner" aria-label="用户主页页头">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1>用户主页</h1>
          </div>
          <p>查看同学的公开资料、近期评价和正在发布的请求。</p>
        </div>
      </section>
    </div>
    <div v-if="loading" class="user-loading"><t-loading text="正在加载用户主页…" /></div>
    <t-card v-else-if="!user" :bordered="false"><t-empty :description="error || '未找到该用户'"><template #action><t-button @click="router.back()">返回上一页</t-button></template></t-empty></t-card>
    <template v-else>
      <t-card class="user-card" :bordered="false">
        <div class="user-profile">
          <t-avatar size="78px" :image="user.avatarUrl || undefined">{{ user.name?.charAt(0) || '用' }}</t-avatar>
          <div><h2>{{ user.name }}</h2><p>{{ campusLabel(user.schoolId) }} · {{ dateText(user.createdAt) }} 加入</p></div>
        </div>
        <div class="user-stats">
          <div><span>信用积分</span><strong>{{ user.creditScore ?? '—' }}</strong></div>
          <div><span>平均评分</span><strong>{{ user.ratingAvg ?? '—' }}</strong><small>每日更新</small></div>
          <div><span>加入时间</span><strong class="student-id">{{ dateText(user.createdAt) }}</strong></div>
        </div>
      </t-card>

      <div class="user-layout">
        <t-card class="user-section" :bordered="false">
          <h2>近期评价</h2>
          <t-alert v-if="commentsError" theme="error" :message="commentsError" />
          <div v-if="commentsLoading" class="section-loading"><t-loading size="small" text="正在加载评价…" /></div>
          <t-empty v-else-if="!comments.length && !commentsError" description="暂无评价" />
          <template v-else-if="comments.length">
            <div class="score-summary">
              <div v-for="row in pageScoreCounts" :key="row.score" class="score-row"><span>{{ row.score }} 星</span><t-progress :percentage="comments.length ? Math.round(row.count / comments.length * 100) : 0" :show-label="false" size="small" /><b>{{ row.count }}</b></div>
            </div>
            <div class="comment-list">
              <div v-for="comment in comments" :key="comment.id" class="comment-item">
                <div><t-rate :value="comment.score" readonly size="small" /><span>{{ dateText(comment.createdAt) }}</span></div>
                <p>{{ comment.content || '未填写评价内容' }}</p>
              </div>
            </div>
          </template>
          <div v-if="totalPages > 0" class="user-pagination"><t-button variant="outline" size="small" :disabled="commentsLoading || page === 0" @click="loadComments(page - 1)">上一页</t-button><span>{{ page + 1 }} / {{ totalPages }}</span><t-button variant="outline" size="small" :disabled="commentsLoading || page >= totalPages - 1" @click="loadComments(page + 1)">下一页</t-button></div>
        </t-card>
        <t-card class="user-section" :bordered="false">
          <h2>正在发布的请求</h2>
          <t-alert v-if="demandsError" theme="error" :message="demandsError" />
          <t-empty v-else-if="!demands.length" description="暂无公开请求" />
          <div v-else class="demand-links">
            <RouterLink v-for="demand in demands" :key="demand.id" :to="{ name: 'demandDetail', params: { id: demand.id } }">
              <strong>{{ demand.title }}</strong><span>{{ demand.category || '未填写类型' }} · {{ dateText(demand.createdAt) }}</span>
            </RouterLink>
          </div>
        </t-card>
      </div>
    </template>
  </AppFrame>
</template>

<style scoped>
.page-kicker{color:var(--app-primary);font-size:10px;font-weight:700;letter-spacing:.12em}.user-page-heading{margin-bottom:22px}.user-page-heading h1{margin-top:6px}.user-loading{min-height:360px;display:grid;place-items:center}.user-card,.user-section{padding:25px;border:1px solid var(--app-border);border-radius:17px}.user-profile{display:flex;align-items:center;gap:17px}.user-profile h2{font-size:25px}.user-profile p{margin-top:4px;color:var(--app-text-secondary);font-size:13px}.user-stats{margin-top:22px;display:grid;grid-template-columns:repeat(3,1fr);border:1px solid var(--app-border);border-radius:12px;background:#f8fbff}.user-stats>div{padding:16px 19px;display:grid;gap:3px;border-left:1px solid var(--app-border)}.user-stats>div:first-child{border-left:0}.user-stats span,.user-stats small{color:var(--app-text-secondary);font-size:11px}.user-stats strong{color:#124b9d;font-size:24px}.user-layout{margin-top:18px;display:grid;grid-template-columns:1.2fr .8fr;gap:18px;align-items:start}.user-section h2{margin-bottom:17px;font-size:19px}.section-loading{padding:25px}.score-summary{margin-bottom:18px;padding:14px;border-radius:11px;background:#f7faff}.score-row{margin:5px 0;display:grid;grid-template-columns:38px 1fr 24px;align-items:center;gap:8px;font-size:11px}.score-row b{text-align:right}.comment-list{display:grid}.comment-item{padding:14px 0;border-top:1px solid var(--app-border)}.comment-item:first-child{border-top:0}.comment-item>div{display:flex;align-items:center;justify-content:space-between}.comment-item>div>span{color:var(--app-text-secondary);font-size:11px}.comment-item p{margin-top:8px;color:#4f6074;font-size:13px;line-height:1.75}.user-pagination{margin-top:18px;display:flex;align-items:center;justify-content:center;gap:12px;font-size:12px}.demand-links{display:grid}.demand-links a{padding:13px 0;border-top:1px solid var(--app-border)}.demand-links a:first-child{border-top:0}.demand-links strong{display:block;color:#214469;font-size:13px}.demand-links span{display:block;margin-top:4px;color:var(--app-text-secondary);font-size:11px}@media(max-width:780px){.user-layout{grid-template-columns:1fr}}@media(max-width:560px){.user-stats{grid-template-columns:1fr}.user-stats>div{border-left:0;border-top:1px solid var(--app-border)}.user-stats>div:first-child{border-top:0}.user-card,.user-section{padding:18px}}
.user-layout {
  gap: var(--app-section-gap);
}

.user-card,
.user-section {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.user-stats {
  margin-top: 24px;
  border: 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.user-stats > div {
  padding: 16px 20px;
}

.user-section h2 {
  margin-bottom: 20px;
}

.score-summary {
  margin-bottom: 20px;
  padding: 14px 0 18px;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.user-banner-space {
  width: 100%;
  height: 0;
  margin-top: -30px;
}

.user-banner {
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

.user-banner h1 {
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

.user-banner p {
  margin-top: 5px;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 760px) {
  .user-banner-space {
    margin-top: -20px;
  }

  .user-banner {
    width: calc(100% - 28px);
  }
}
</style>
