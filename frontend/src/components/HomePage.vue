<script setup>
import {
  AddIcon,
  AlarmIcon,
  ChatIcon,
  CheckCircleIcon,
  LocationIcon,
  StarIcon,
  UsergroupIcon,
} from 'tdesign-icons-vue-next'
import { computed, onMounted, onScopeDispose, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { acceptanceApi, conversationApi, demandApi, STATUS } from '../api'
import { useAuthStore } from '../stores/auth'
import AppFrame from './AppFrame.vue'

import campusCollaborationUrl from '../assets/campus-collaboration.jpg'
import libraryStudyUrl from '../assets/library-study.jpg'
import borrowImageUrl from '../assets/tasks/borrow.jpg'
import dailyImageUrl from '../assets/tasks/daily.jpg'
import lostImageUrl from '../assets/tasks/lost.jpg'
import pickupImageUrl from '../assets/tasks/pickup.jpg'
import techImageUrl from '../assets/tasks/tech.jpg'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const categories = [
  { value: '全部', label: '全部' },
  { value: '生活服务', label: '生活服务' },
  { value: '教育培训', label: '学习互助' },
  { value: '专业技术', label: '专业技术' },
  { value: '设计创意', label: '设计创意' },
  { value: '活动组队', label: '活动组队' },
  { value: '二手交易', label: '物品借用' },
  { value: '数据标注', label: '数据标注' },
  { value: '其他', label: '其他' },
]
const sortOptions = [
  { value: 'newest', label: '最新发布', sortBy: 'createdAt', direction: 'desc' },
  { value: 'deadline', label: '即将截止', sortBy: 'deadline', direction: 'asc' },
  { value: 'updated', label: '最近更新', sortBy: 'updatedAt', direction: 'desc' },
]
const categoryImages = {
  生活服务: dailyImageUrl,
  教育培训: libraryStudyUrl,
  专业技术: techImageUrl,
  设计创意: borrowImageUrl,
  活动组队: campusCollaborationUrl,
  二手交易: borrowImageUrl,
  数据标注: techImageUrl,
  其他: lostImageUrl,
}

const filters = reactive({ keyword: '', category: '', sort: 'newest' })
const categoryOptions = ref([...categories])
const resultPage = ref(null)
const loading = ref(true)
const feedError = ref('')
const flowVisible = ref(false)
const summary = reactive({ pending: 0, active: 0, completed: 0, unread: 0 })
const summaryTasks = ref([])
const summaryLoading = ref(true)

let feedController
let summaryController
let feedRequest = 0

const currentCategory = computed({
  get: () => filters.category || '全部',
  set: (value) => updateRoute({ category: value === '全部' ? undefined : value, page: undefined }),
})
const activeSort = computed({
  get: () => filters.sort,
  set: (value) => updateRoute({ sort: value === 'newest' ? undefined : value, page: undefined }),
})
const hasFilters = computed(() => Boolean(filters.keyword || filters.category))
const resultCount = computed(() => resultPage.value?.totalElements || 0)

function firstCharacter(value) {
  return Array.from(String(value || '').trim())[0] || '同'
}

function updateRoute(changes) {
  return router.replace({ name: 'home', query: { ...route.query, ...changes } })
}

function clearFilters() {
  return router.replace({ name: 'home' })
}

function parsePage(value) {
  const page = Number(value)
  return Number.isSafeInteger(page) && page > 0 ? page - 1 : 0
}

function queryText(value) {
  return typeof value === 'string' ? value.trim() : ''
}

function rememberCategory(category) {
  if (!category || categoryOptions.value.some((item) => item.value === category)) return
  categoryOptions.value.push({ value: category, label: category })
}

async function loadFeed() {
  feedController?.abort()
  feedController = new AbortController()
  const { signal } = feedController
  const requestId = ++feedRequest
  const keyword = queryText(route.query.keyword)
  const category = queryText(route.query.category)
  const sort = sortOptions.find((item) => item.value === queryText(route.query.sort)) || sortOptions[0]
  const pageIndex = parsePage(route.query.page)

  Object.assign(filters, { keyword, category, sort: sort.value })
  loading.value = true
  feedError.value = ''

  try {
    const result = await demandApi.list({
      status: STATUS.demand.OPEN,
      keyword,
      category,
      sortBy: sort.sortBy,
      direction: sort.direction,
      page: pageIndex,
      size: 8,
    }, { signal })
    if (requestId !== feedRequest) return
    if (pageIndex > 0 && result.totalPages > 0 && pageIndex >= result.totalPages) {
      await updateRoute({ page: result.totalPages })
      return
    }
    result.content.forEach((demand) => rememberCategory(demand.category))
    resultPage.value = result
  } catch (error) {
    if (requestId !== feedRequest || error?.code === 'REQUEST_CANCELLED') return
    feedError.value = error?.message || '暂时无法加载请求，请稍后重试。'
    resultPage.value = null
  } finally {
    if (requestId === feedRequest) loading.value = false
  }
}

function fulfilled(result) {
  return result.status === 'fulfilled' ? result.value : null
}

async function loadSummary() {
  summaryController?.abort()
  summaryController = new AbortController()
  const { signal } = summaryController
  summaryLoading.value = true
  try {
    const results = await Promise.allSettled([
      acceptanceApi.mine({ page: 0, size: 100 }, { signal }),
      acceptanceApi.published({ page: 0, size: 100 }, { signal }),
      conversationApi.list({ page: 0, size: 100 }, { signal }),
    ])
    if (signal.aborted) return
    const mine = fulfilled(results[0])?.content || []
    const received = fulfilled(results[1])?.content || []
    const conversations = fulfilled(results[2])?.content || []
    const records = [
      ...mine.map((item) => ({ ...item, role: 'mine' })),
      ...received.map((item) => ({ ...item, role: 'publisher' })),
    ]
    summary.pending = records.filter((item) => item.status === STATUS.acceptance.PENDING).length
    summary.active = records.filter((item) => item.status === STATUS.acceptance.IN_PROGRESS).length
    summary.completed = records.filter((item) => item.status === STATUS.acceptance.COMPLETED).length
    summary.unread = conversations.reduce((total, item) => total + (item.unreadCount || 0), 0)

    const recent = records
      .filter((item) => [STATUS.acceptance.PENDING, STATUS.acceptance.IN_PROGRESS].includes(item.status))
      .sort((a, b) => new Date(b.confirmedAt || b.acceptedAt || 0) - new Date(a.confirmedAt || a.acceptedAt || 0))
      .filter((item, index, list) => list.findIndex((other) => String(other.demandId) === String(item.demandId)) === index)
      .slice(0, 3)
    const tasks = await Promise.all(recent.map(async (item) => {
      try {
        const demand = await demandApi.get(item.demandId, { signal })
        return {
          ...item,
          title: demand.title,
          deadline: demand.deadline,
          counterpart: item.role === 'mine' ? demand.publisherName : item.acceptorName,
        }
      } catch {
        return null
      }
    }))
    if (!signal.aborted) summaryTasks.value = tasks.filter(Boolean)
  } finally {
    if (!signal.aborted) summaryLoading.value = false
  }
}

function taskImage(demand) {
  return demand.picturesUrl?.[0] || categoryImages[demand.category] || pickupImageUrl
}

function imageFallback(event, category) {
  event.currentTarget.src = categoryImages[category] || pickupImageUrl
}

function relativeTime(value) {
  if (!value) return '刚刚发布'
  const time = new Date(value).getTime()
  if (!Number.isFinite(time)) return '刚刚发布'
  const minutes = Math.max(0, Math.floor((Date.now() - time) / 60000))
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  return days < 7 ? `${days} 天前` : `${Math.floor(days / 7)} 周前`
}

function deadlineText(value) {
  if (!value) return '时间待协商'
  const time = new Date(value).getTime()
  if (!Number.isFinite(time)) return '时间待协商'
  const difference = time - Date.now()
  if (difference <= 0) return '已截止'
  if (difference < 24 * 60 * 60 * 1000) {
    return `今天 ${new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false }).format(time)}`
  }
  return new Intl.DateTimeFormat('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false }).format(time)
}

function isUrgent(demand) {
  if (!demand.deadline) return false
  const difference = new Date(demand.deadline).getTime() - Date.now()
  return difference > 0 && difference <= 6 * 60 * 60 * 1000
}

function goToPage(page) {
  updateRoute({ page: page <= 1 ? undefined : page })
}

function summaryLabel(status) {
  return status === STATUS.acceptance.PENDING ? '待确认' : '进行中'
}

function summaryTone(status) {
  return status === STATUS.acceptance.PENDING ? 'warning' : 'primary'
}

watch(() => [route.query.keyword, route.query.category, route.query.sort, route.query.page], loadFeed, { immediate: true })
onMounted(loadSummary)
onScopeDispose(() => {
  feedController?.abort()
  summaryController?.abort()
})
</script>

<template>
  <AppFrame active="home" wide>
    <section class="home-hero">
      <div class="app-container hero-layout">
        <div class="hero-copy">
          <h1>校园互助</h1>
          <p>发布请求，查看公开求助，管理正在进行的互助。</p>
          <div class="hero-actions">
            <t-button size="large" theme="primary" @click="router.push({ name: 'createDemand' })">
              <template #icon><AddIcon /></template>
              发布请求
            </t-button>
          </div>
        </div>

        <section class="summary-panel" aria-labelledby="my-help-title">
          <div class="summary-head">
            <div>
              <span>我的互助</span>
              <h2 id="my-help-title">下午好，{{ auth.userName || '同学' }}</h2>
            </div>
          </div>
          <div class="summary-stats">
            <div><strong>{{ summary.active }}</strong><span>进行中</span></div>
            <div><strong>{{ summary.pending }}</strong><span>待确认</span></div>
            <div><strong>{{ summary.completed }}</strong><span>已完成</span></div>
          </div>
          <div class="summary-actions">
            <t-button theme="primary" block @click="router.push({ name: 'createDemand' })"><AddIcon /> 发布</t-button>
            <t-button theme="default" variant="outline" block @click="router.push({ name: 'myConversations' })">
              <template #icon><ChatIcon /></template>
              消息{{ summary.unread ? ` (${summary.unread > 9 ? '9+' : summary.unread})` : '' }}
            </t-button>
          </div>
          <div class="summary-list-title">
            <span>进行中的互助</span>
            <RouterLink :to="{ name: 'myAcceptances' }">查看全部</RouterLink>
          </div>
          <div v-if="summaryLoading" class="summary-skeletons">
            <t-skeleton v-for="index in 3" :key="index" animation="gradient" :row-col="[{ width: '100%', height: '44px' }]" />
          </div>
          <div v-else-if="summaryTasks.length" class="summary-tasks">
            <RouterLink
              v-for="task in summaryTasks"
              :key="task.id"
              :to="{ name: 'demandDetail', params: { id: task.demandId } }"
              class="summary-task"
            >
              <t-avatar size="32px" shape="circle">{{ firstCharacter(task.title) }}</t-avatar>
              <span><strong>{{ task.title }}</strong><small>{{ task.counterpart || '互助伙伴' }} · {{ deadlineText(task.deadline) }}</small></span>
              <t-tag :theme="summaryTone(task.status)" variant="light" size="small">{{ summaryLabel(task.status) }}</t-tag>
            </RouterLink>
          </div>
          <div v-else class="summary-empty">
            <CheckCircleIcon />
            <span>暂时没有进行中的互助</span>
          </div>
        </section>
      </div>
    </section>

    <section id="market-feed" class="market-section app-container">
      <div class="section-head">
        <h2 class="app-section-title">互助广场</h2>
        <span class="section-count">共 {{ resultCount }} 个公开请求</span>
      </div>

      <t-card class="filter-card" :bordered="false">
        <div class="filter-row">
          <t-radio-group v-model="currentCategory" variant="default-filled" size="medium" class="category-group">
            <t-radio-button v-for="category in categoryOptions" :key="category.value" :value="category.value">
              {{ category.label }}
            </t-radio-button>
          </t-radio-group>
          <div class="filter-actions">
            <t-tag v-if="hasFilters" theme="primary" variant="light" closable @close="clearFilters">
              {{ filters.keyword || filters.category }}
            </t-tag>
            <t-select v-model="activeSort" :options="sortOptions" auto-width class="sort-select" aria-label="查看顺序" />
          </div>
        </div>
      </t-card>

      <div v-if="loading" class="demand-grid" aria-label="正在加载请求">
        <t-card v-for="index in 4" :key="index" class="demand-card skeleton-card" :bordered="false">
          <t-skeleton animation="gradient" theme="article" />
          <t-skeleton animation="gradient" :row-col="[{ width: '30%', height: '20px' }, { width: '72%', height: '24px', marginTop: '14px' }, { width: '100%', height: '42px', marginTop: '18px' }]" />
        </t-card>
      </div>

      <t-alert v-else-if="feedError" theme="error" :message="feedError" show-icon>
        <template #operation>
          <t-button size="small" variant="outline" @click="loadFeed">重试</t-button>
        </template>
      </t-alert>

      <div v-else-if="resultPage?.content.length" class="demand-grid" role="list">
        <RouterLink
          v-for="demand in resultPage.content"
          :key="demand.id"
          :to="{ name: 'demandDetail', params: { id: demand.id } }"
          class="demand-link"
          role="listitem"
        >
          <t-card :class="['demand-card', { urgent: isUrgent(demand) }]" :bordered="false">
            <div class="demand-image">
              <img :src="taskImage(demand)" :alt="`${demand.category}请求示意图`" loading="lazy" @error="imageFallback($event, demand.category)" />
              <t-tag v-if="isUrgent(demand)" theme="warning" variant="light" size="small">即将截止</t-tag>
            </div>
            <div class="demand-body">
              <div class="demand-topline">
                <t-tag theme="primary" variant="light" size="small">{{ demand.category }}</t-tag>
                <span>{{ relativeTime(demand.createdAt) }}</span>
              </div>
              <h3>{{ demand.title }}</h3>
              <div class="demand-facts">
                <span><LocationIcon /> {{ demand.location || '地点待协商' }}</span>
                <span><AlarmIcon /> {{ deadlineText(demand.deadline) }}</span>
              </div>
              <div class="demand-footer">
                <t-avatar size="32px" shape="circle">{{ firstCharacter(demand.publisherName) }}</t-avatar>
                <span class="publisher"><strong>{{ demand.publisherName }}</strong><small>校园身份已验证</small></span>
                <span class="remaining"><UsergroupIcon /> 还需 {{ Math.max(0, demand.needPerson - demand.acceptedPerson) }} 人</span>
              </div>
            </div>
          </t-card>
        </RouterLink>
      </div>

      <t-empty v-else :title="hasFilters ? '没有找到符合条件的请求' : '广场正在等待第一条请求'" :description="hasFilters ? '换个类型或关键词试试。' : '发布一条请求，让同校同学看见。'">
        <template #action>
          <t-button v-if="hasFilters" variant="outline" @click="clearFilters">清除条件</t-button>
          <t-button v-else theme="primary" @click="router.push({ name: 'createDemand' })">发布请求</t-button>
        </template>
      </t-empty>

      <div v-if="resultPage?.totalElements > 0" class="pagination-row">
        <t-pagination
          :current="resultPage.page + 1"
          :page-size="resultPage.size"
          :total="resultPage.totalElements"
          :show-page-size="false"
          @current-change="goToPage"
        />
      </div>
    </section>

    <section class="trust-section">
      <div class="app-container">
        <div class="trust-heading">
          <span class="section-kicker">安心互助</span>
          <h2 class="app-section-title">简单互助，也有清楚的边界</h2>
          <p>校园身份验证、过程记录与双向评价共同构成可信赖的校园互助环境。</p>
        </div>
        <div class="trust-grid">
          <t-card :bordered="false">
            <CheckCircleIcon />
            <div><strong>校园身份已验证</strong><p>完成校园验证的同学可以发布和参加请求。</p></div>
          </t-card>
          <t-card :bordered="false">
            <ChatIcon />
            <div><strong>约定过程留痕</strong><p>沟通与完成节点清晰可追溯。</p></div>
          </t-card>
          <t-card :bordered="false">
            <StarIcon />
            <div><strong>双向真实评价</strong><p>每次完成都会更新信用记录。</p></div>
          </t-card>
        </div>
      </div>
    </section>

    <t-dialog v-model:visible="flowVisible" header="三步完成一次校园互助" width="600px" :footer="false">
      <div class="flow-dialog-content">
        <div><span>01</span><div><strong>发布请求</strong><p>写清事项、地点、人数、截止时间和交付方式。</p></div></div>
        <div><span>02</span><div><strong>确认约定</strong><p>通过站内消息确认交付方式和验收标准。</p></div></div>
        <div><span>03</span><div><strong>完成与评价</strong><p>核对结果后确认完成，并留下真实评价。</p></div></div>
      </div>
    </t-dialog>
  </AppFrame>
</template>

<style scoped>
.home-hero {
  padding: 36px 0 40px;
  overflow: hidden;
  background:
    radial-gradient(circle at 82% 16%, rgba(0, 82, 217, 0.1), transparent 340px),
    linear-gradient(180deg, #ffffff 0%, #f7faff 100%);
  border-bottom: 1px solid var(--app-border);
}

.hero-layout {
  display: grid;
  grid-template-columns: minmax(0, 1.25fr) minmax(330px, 0.75fr);
  align-items: stretch;
  gap: 0;
}

.hero-copy {
  padding-right: clamp(36px, 5vw, 72px);
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.hero-copy h1 {
  margin: 0 0 12px;
  color: #10233f;
  font-size: clamp(34px, 4vw, 46px);
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: -0.03em;
}

.hero-copy > p {
  max-width: 600px;
  color: #566579;
  font-size: 15px;
  line-height: 1.7;
}

.hero-actions {
  margin-top: 22px;
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}

.summary-panel {
  min-width: 0;
  padding: 20px 0 20px clamp(28px, 3.5vw, 48px);
  display: flex;
  flex-direction: column;
  justify-content: center;
  border-left: 1px solid #d5e1ef;
  background: transparent;
}

.summary-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.summary-head span {
  color: var(--app-primary);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

.summary-head h2 {
  margin-top: 4px;
  color: var(--app-text);
  font-size: 20px;
  font-weight: 650;
}

.summary-stats {
  margin-top: 20px;
  padding: 14px 0;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
}

.summary-stats div {
  display: grid;
  justify-items: center;
  gap: 3px;
  border-left: 1px solid var(--app-border);
}

.summary-stats div:first-child {
  border-left: 0;
}

.summary-stats strong {
  color: #15345e;
  font-size: 24px;
  line-height: 1.2;
}

.summary-stats span {
  color: var(--app-text-secondary);
  font-size: 11px;
}

.summary-actions {
  margin-top: 16px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
}

.summary-list-title {
  margin-top: 20px;
  display: flex;
  justify-content: space-between;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.summary-list-title a {
  color: var(--app-primary);
}

.summary-tasks,
.summary-skeletons {
  margin-top: 8px;
  display: grid;
  gap: 8px;
}

.summary-task {
  padding: 9px 6px;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr) auto;
  align-items: center;
  gap: 9px;
  border-radius: 10px;
  transition: background 0.16s ease;
}

.summary-task:hover {
  background: #f5f9ff;
}

.summary-task > span {
  min-width: 0;
  display: grid;
}

.summary-task strong,
.summary-task small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.summary-task strong {
  color: #263b56;
  font-size: 12px;
}

.summary-task small {
  color: #8490a0;
  font-size: 10px;
}

.summary-empty {
  min-height: 104px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #8795a6;
  font-size: 12px;
}

.summary-empty svg {
  color: var(--app-primary);
}

.market-section {
  padding-top: 48px;
  padding-bottom: 64px;
}

.section-head {
  margin-bottom: 22px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.section-kicker {
  color: var(--app-primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.trust-heading p {
  color: var(--app-text-secondary);
  font-size: 13px;
}

.section-count {
  color: #8490a0;
  font-size: 12px;
  white-space: nowrap;
}

.filter-card {
  border: 1px solid var(--app-border);
  border-radius: 14px;
  box-shadow: 0 4px 16px rgba(24, 64, 112, 0.035);
}

.filter-card :deep(.t-card__body) {
  padding: 13px 15px;
}

.filter-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.category-group {
  min-width: 0;
  overflow-x: auto;
  flex-wrap: nowrap;
}

.category-group :deep(.t-radio-group__bg-block) {
  background: white;
}

.filter-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.sort-select {
  width: 132px;
}

.demand-grid {
  margin-top: 22px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 22px;
}

.demand-link {
  min-width: 0;
}

.demand-card {
  height: 100%;
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 16px;
  background: white;
  box-shadow: 0 5px 18px rgba(20, 56, 98, 0.04);
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.demand-link:hover .demand-card {
  border-color: #b8cff1;
  box-shadow: 0 14px 32px rgba(20, 56, 98, 0.09);
  transform: translateY(-3px);
}

.demand-card :deep(.t-card__body) {
  height: 100%;
  padding: 0;
  display: flex;
  flex-direction: column;
}

.demand-image {
  position: relative;
  height: 190px;
  overflow: hidden;
  background: #eaf1fa;
}

.demand-image img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
  filter: saturate(0.82) contrast(0.97);
  transition: transform 0.3s ease;
}

.demand-link:hover .demand-image img {
  transform: scale(1.035);
}

.demand-image :deep(.t-tag) {
  position: absolute;
  top: 14px;
  right: 14px;
}

.demand-body {
  padding: 18px 20px 20px;
  display: flex;
  flex: 1;
  flex-direction: column;
}

.demand-topline {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.demand-topline > span {
  color: #8b96a5;
  font-size: 10px;
}

.demand-body h3 {
  margin: 11px 0 14px;
  color: #1d2f47;
  font-size: 18px;
  font-weight: 650;
  line-height: 1.45;
}

.demand-link:hover .demand-body h3 {
  color: var(--app-primary);
}

.demand-facts {
  padding: 10px 12px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  border-radius: 10px;
  background: #f6f9fd;
  color: #66768a;
  font-size: 11px;
}

.demand-facts span {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.demand-facts svg {
  flex-shrink: 0;
  color: #6d8ab0;
}

.demand-footer {
  margin-top: auto;
  padding-top: 16px;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr) auto;
  align-items: center;
  gap: 9px;
}

.publisher {
  min-width: 0;
  display: grid;
}

.publisher strong,
.publisher small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.publisher strong {
  color: #31465f;
  font-size: 11px;
}

.publisher small {
  color: #8b96a5;
  font-size: 9px;
}

.remaining {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: #66768a;
  font-size: 10px;
  white-space: nowrap;
}

.skeleton-card :deep(.t-card__body) {
  padding: 18px 20px 20px;
  display: grid;
  gap: 14px;
}

.pagination-row {
  margin-top: 28px;
  display: flex;
  justify-content: center;
}

.trust-section {
  padding: 48px 0 58px;
  background: #eef5ff;
  border-top: 1px solid #dce8f8;
}

.trust-heading {
  margin-bottom: 24px;
  text-align: center;
}

.trust-heading h2 {
  margin: 6px 0;
}

.trust-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.trust-grid :deep(.t-card) {
  border: 1px solid #d8e5f6;
  border-radius: 14px;
  box-shadow: none;
}

.trust-grid :deep(.t-card__body) {
  padding: 20px;
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.trust-grid svg {
  flex-shrink: 0;
  color: var(--app-primary);
  font-size: 22px;
}

.trust-grid strong {
  color: #213a59;
  font-size: 14px;
}

.trust-grid p {
  margin-top: 4px;
  color: #63748a;
  font-size: 12px;
  line-height: 1.65;
}

.flow-dialog-content {
  display: grid;
  gap: 12px;
}

.flow-dialog-content > div {
  padding: 14px;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  gap: 12px;
  border: 1px solid var(--app-border);
  border-radius: 12px;
  background: #f8fbff;
}

.flow-dialog-content span {
  color: var(--app-primary);
  font-weight: 700;
}

.flow-dialog-content strong {
  color: var(--app-text);
}

.flow-dialog-content p {
  margin-top: 3px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.filter-card {
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-card-shadow);
}

.filter-card :deep(.t-card__body) {
  padding: 16px 18px;
}

.demand-card {
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-card-shadow);
}

.demand-link:hover .demand-card {
  border-color: #bdcde2;
  box-shadow: 0 4px 12px rgba(24, 52, 90, 0.075);
  transform: translateY(-2px);
}

.demand-body {
  padding: 24px;
}

.demand-body h3 {
  margin: 12px 0 16px;
}

.demand-facts {
  padding: 12px 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.demand-footer {
  padding-top: 18px;
}

.skeleton-card :deep(.t-card__body) {
  padding: 24px;
}

.trust-grid {
  gap: 0;
  border-top: 1px solid #d8e5f6;
  border-bottom: 1px solid #d8e5f6;
}

.trust-grid :deep(.t-card) {
  border: 0;
  border-radius: 0 !important;
  background: transparent;
  box-shadow: none;
}

.trust-grid :deep(.t-card + .t-card) {
  border-left: 1px solid #d8e5f6;
}

.trust-grid :deep(.t-card__body) {
  padding: 24px 22px;
}

@media (max-width: 960px) {
  .hero-layout {
    grid-template-columns: 1fr;
  }

  .hero-copy {
    padding-right: 0;
  }

  .summary-panel {
    padding: 24px 0 0;
    border-left: 0;
  }
}

@media (max-width: 780px) {
  .home-hero {
    padding: 30px 0 34px;
  }

  .hero-copy h1 {
    font-size: 34px;
  }

  .section-head {
    align-items: flex-start;
    flex-direction: column;
    gap: 6px;
  }

  .filter-row {
    align-items: stretch;
    flex-direction: column;
  }

  .filter-actions {
    justify-content: space-between;
  }

  .demand-grid {
    grid-template-columns: 1fr;
    gap: 18px;
  }

  .trust-grid {
    grid-template-columns: 1fr;
  }

  .trust-grid :deep(.t-card + .t-card) {
    border-top: 1px solid #d8e5f6;
    border-left: 0;
  }
}

@media (max-width: 520px) {
  .hero-copy h1 {
    font-size: 30px;
  }

  .demand-image {
    height: 170px;
  }

  .demand-body {
    padding: 16px;
  }

  .demand-facts {
    grid-template-columns: 1fr;
  }
}
</style>
