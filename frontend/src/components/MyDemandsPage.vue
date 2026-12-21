<script setup>
import {
  AddIcon,
  EditIcon,
  FolderOpenIcon,
  SearchIcon,
  SendIcon,
  TaskIcon,
} from 'tdesign-icons-vue-next'
import { computed, onScopeDispose, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { demandApi } from '../api'
import { useAuthStore } from '../stores/auth'
import DemandWorkspace from './DemandWorkspace.vue'
import { categories, demandStatus, formatTime, ownerDemandLabel, ownerDemandLabels } from './demandUi'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const filters = reactive({ keyword: '', status: '', category: '', sortBy: '', deadlineOn: '', updatedOn: '' })
const page = ref(null)
const loading = ref(true)
const error = ref('')
const seenCategories = reactive(new Set(categories))
const overview = reactive({ total: 0, draft: 0, open: 0, working: 0, completed: 0 })

const orderOptions = { updatedAt: '最近更新', createdAt: '最近创建', deadline: '截止时间' }
const hasFilters = computed(() => Boolean(route.query.keyword || route.query.category || route.query.status || route.query.deadlineOn || route.query.updatedOn))
const categoryOptions = computed(() => [...new Set([...seenCategories, filters.category].filter(Boolean))])
const statusOptions = computed(() => [
  { label: '全部进度', value: '' },
  ...ownerDemandLabels.map((label, value) => ({ label, value: String(value) })),
])
const categorySelectOptions = computed(() => [
  { label: '全部类型', value: '' },
  ...categoryOptions.value.map((category) => ({ label: category, value: category })),
])
const sortOptions = computed(() => [
  { label: '全部时间', value: '' },
  ...Object.entries(orderOptions).map(([value, label]) => ({ value, label })),
])
const statusThemes = ['default', 'success', 'primary', 'success', 'default', 'default']

function demandTheme(demand) {
  if (demand.status === demandStatus.OPEN && (demand.acceptedPerson || 0) > 0) return 'primary'
  return statusThemes[demand.status] || 'default'
}

function setFilters(pageNumber = 0) {
  clearTimeout(keywordTimer)
  const query = Object.fromEntries(Object.entries({ ...filters, keyword: filters.keyword.trim(), page: pageNumber }).filter(([, value]) => value !== '' && value !== 0))
  return router.push({ name: 'myDemands', query })
}

function resetFilters() {
  clearTimeout(keywordTimer)
  return router.push({ name: 'myDemands' })
}

function changePage(pageNumber) {
  return router.push({ name: 'myDemands', query: { ...route.query, page: pageNumber > 1 ? pageNumber : undefined } })
}

function applyStatus(value) {
  filters.status = value === '' ? '' : String(value)
  setFilters(0)
}

function applyCategory() {
  setFilters(0)
}

function applyTime() {
  setFilters(0)
}

let keywordTimer
function searchAfterTyping() {
  clearTimeout(keywordTimer)
  const keyword = filters.keyword.trim()
  if (keyword === String(route.query.keyword || '').trim()) return
  keywordTimer = setTimeout(() => setFilters(0), 300)
}

async function listWithDates(params, deadlineOn, updatedOn, signal) {
  const ownerStatusFilter = ['1', '2'].includes(params.status)
  if (!deadlineOn && !updatedOn && !ownerStatusFilter) return demandApi.list(params, { signal })
  const fetchParams = { ...params }
  if (params.status === '2') delete fetchParams.status
  const matches = []
  for (let index = 0; ; index += 1) {
    const result = await demandApi.list({ ...fetchParams, page: index, size: 50 }, { signal })
    matches.push(...result.content.filter((item) =>
      (!deadlineOn || item.deadline?.startsWith(deadlineOn))
      && (!updatedOn || item.updatedAt?.startsWith(updatedOn))
      && (params.status !== '1' || ((item.acceptedPerson || 0) === 0))
      && (params.status !== '2' || item.status === demandStatus.IN_PROGRESS || (item.status === demandStatus.OPEN && (item.acceptedPerson || 0) > 0))))
    if (result.last || index + 1 >= result.totalPages) break
  }
  const { page: pageIndex, size } = params
  const totalPages = Math.ceil(matches.length / size)
  return {
    content: matches.slice(pageIndex * size, (pageIndex + 1) * size),
    page: pageIndex, size, totalPages, totalElements: matches.length,
    first: pageIndex === 0, last: pageIndex + 1 >= totalPages,
  }
}

let request = 0
let controller
onScopeDispose(() => {
  controller?.abort()
  clearTimeout(keywordTimer)
})
async function load() {
  controller?.abort()
  controller = new AbortController()
  const { signal } = controller
  const current = ++request
  loading.value = true
  error.value = ''
  page.value = null
  const query = route.query
  const sortBy = Object.hasOwn(orderOptions, query.sortBy) ? query.sortBy : ''
  const status = /^[0-5]$/.test(query.status) ? query.status : ''
  const deadlineOn = /^\d{4}-\d{2}-\d{2}$/.test(query.deadlineOn) ? query.deadlineOn : ''
  const updatedOn = /^\d{4}-\d{2}-\d{2}$/.test(query.updatedOn) ? query.updatedOn : ''
  Object.assign(filters, {
    keyword: typeof query.keyword === 'string' ? query.keyword : '',
    category: typeof query.category === 'string' ? query.category : '',
    status, sortBy, deadlineOn, updatedOn,
  })
  try {
    const rawPage = Number(query.page)
    const index = Number.isSafeInteger(rawPage) && rawPage >= 1 ? rawPage - 1 : 0
    const sortField = sortBy || 'updatedAt'
    const params = {
      publisherId: auth.currentUserId,
      keyword: filters.keyword,
      category: filters.category,
      status,
      sortBy: sortField,
      direction: sortField === 'deadline' ? 'asc' : 'desc',
      page: index,
      size: 6,
    }
    const [result, all] = await Promise.all([
      listWithDates(params, deadlineOn, updatedOn, signal),
      demandApi.list({ publisherId: auth.currentUserId, page: 0, size: 100, sortBy: 'updatedAt', direction: 'desc' }, { signal }),
    ])
    if (current !== request) return
    if (index > 0 && index >= result.totalPages) {
      await router.replace({ name: 'myDemands', query: { ...query, page: Math.max(1, result.totalPages) > 1 ? result.totalPages : undefined } })
      return
    }
    result.content.forEach((demand) => demand.category && seenCategories.add(demand.category))
    overview.total = all.totalElements || 0
    overview.draft = all.content.filter((item) => item.status === demandStatus.DRAFT).length
    overview.open = all.content.filter((item) => item.status === demandStatus.OPEN && (item.acceptedPerson || 0) === 0).length
    overview.working = all.content.filter((item) => item.status === demandStatus.IN_PROGRESS || (item.status === demandStatus.OPEN && (item.acceptedPerson || 0) > 0)).length
    overview.completed = all.content.filter((item) => item.status === demandStatus.COMPLETED).length
    page.value = result
  } catch (failure) {
    if (current === request && failure.code !== 'REQUEST_CANCELLED') error.value = failure.message
  } finally {
    if (current === request) loading.value = false
  }
}
watch(() => route.query, load, { immediate: true })
</script>

<template>
  <DemandWorkspace section="manage" wide>
    <div class="manage-heading">
      <div>
        <span class="page-kicker">我发起的请求</span>
        <h1 class="app-page-title">我的请求</h1>
        <p>管理草稿、查看互助进度，并随时回顾已经结束的请求。</p>
      </div>
      <t-button size="large" theme="primary" shape="round" @click="router.push({ name: 'createDemand' })">
        <template #icon><AddIcon /></template>
        发布请求
      </t-button>
    </div>

    <section class="control-panel" aria-label="请求概览与查找">
      <div class="overview-grid" role="group" aria-label="按进度查看请求">
        <button type="button" class="overview-item" :class="{ active: !filters.status }" :aria-pressed="!filters.status" @click="applyStatus('')">
          <span class="overview-icon"><FolderOpenIcon /></span>
          <span class="overview-copy"><strong>{{ overview.total }}</strong><span>全部请求</span></span>
        </button>
        <button type="button" class="overview-item" :class="{ active: filters.status === String(demandStatus.DRAFT) }" :aria-pressed="filters.status === String(demandStatus.DRAFT)" @click="applyStatus(demandStatus.DRAFT)">
          <span class="overview-icon"><EditIcon /></span>
          <span class="overview-copy"><strong>{{ overview.draft }}</strong><span>可编辑</span></span>
        </button>
        <button type="button" class="overview-item" :class="{ active: filters.status === String(demandStatus.OPEN) }" :aria-pressed="filters.status === String(demandStatus.OPEN)" @click="applyStatus(demandStatus.OPEN)">
          <span class="overview-icon"><SendIcon /></span>
          <span class="overview-copy"><strong>{{ overview.open }}</strong><span>可取消</span></span>
        </button>
        <button type="button" class="overview-item" :class="{ active: filters.status === String(demandStatus.IN_PROGRESS) }" :aria-pressed="filters.status === String(demandStatus.IN_PROGRESS)" @click="applyStatus(demandStatus.IN_PROGRESS)">
          <span class="overview-icon"><TaskIcon /></span>
          <span class="overview-copy"><strong>{{ overview.working }}</strong><span>进行中</span></span>
        </button>
      </div>

      <div class="filter-area">
        <form class="filter-form" aria-label="查找我的请求" @submit.prevent="setFilters(0)">
          <div class="filter-row">
            <t-input v-model="filters.keyword" size="large" clearable placeholder="搜索标题或说明" @change="searchAfterTyping">
              <template #prefix-icon><SearchIcon /></template>
            </t-input>
            <t-select v-model="filters.status" :options="statusOptions" size="large" placeholder="全部进度" @change="setFilters(0)" />
            <t-select v-model="filters.category" :options="categorySelectOptions" size="large" placeholder="全部类型" @change="applyCategory" />
            <t-select v-model="filters.sortBy" :options="sortOptions" size="large" placeholder="全部时间" @change="applyTime" />
            <div v-if="hasFilters" class="filter-actions">
              <t-button type="button" size="large" variant="outline" @click="resetFilters">清除</t-button>
            </div>
          </div>
          <details class="date-filter" :open="filters.deadlineOn || filters.updatedOn || undefined">
            <summary>按日期查找</summary>
            <div class="date-fields">
              <label>截止日期<t-date-picker v-model="filters.deadlineOn" value-type="YYYY-MM-DD" clearable placeholder="选择截止日期" @change="setFilters(0)" /></label>
              <label>更新日期<t-date-picker v-model="filters.updatedOn" value-type="YYYY-MM-DD" clearable placeholder="选择更新日期" @change="setFilters(0)" /></label>
            </div>
          </details>
        </form>
      </div>
    </section>

    <div class="result-heading">
      <div><h2 class="app-section-title">请求列表</h2><span v-if="page">共 {{ page.totalElements }} 条记录</span></div>
    </div>

    <div v-if="loading" class="demand-grid">
      <t-card v-for="index in 4" :key="index" class="demand-card" :bordered="false">
        <t-skeleton animation="gradient" :row-col="[[{ width: '28%', height: '22px' }], [{ width: '72%', height: '26px', marginTop: '18px' }], [{ width: '100%', height: '18px', marginTop: '14px' }], [{ width: '100%', height: '8px', marginTop: '26px' }], [{ width: '64%', height: '34px', marginTop: '22px' }]]" />
      </t-card>
    </div>

    <t-card v-else-if="error" class="error-card" :bordered="false">
      <t-alert theme="error" :message="error" show-icon />
      <t-button variant="outline" @click="load">重新加载</t-button>
    </t-card>

    <t-empty v-else-if="!page?.content.length" class="empty-card" :title="hasFilters ? '没有符合条件的请求' : '还没有发布记录'" :description="hasFilters ? '换个关键词或查找条件试试。' : '发起一个请求，或者先保存成草稿。'">
      <template #action>
        <t-button v-if="hasFilters" variant="outline" @click="resetFilters">清除条件</t-button>
        <t-button v-else theme="primary" shape="round" @click="router.push({ name: 'createDemand' })"><AddIcon /> 发布请求</t-button>
      </template>
    </t-empty>

    <div v-else class="demand-grid">
      <RouterLink
        v-for="demand in page.content"
        :key="demand.id"
        :to="{ name: 'demandDetail', params: { id: demand.id } }"
        class="demand-card-link"
      >
        <t-card class="demand-card" :bordered="false">
          <div class="card-head">
            <div><t-tag :theme="demandTheme(demand)" variant="light">{{ ownerDemandLabel(demand) }}</t-tag><span>{{ demand.category || '未选择类型' }}</span></div>
            <time>更新于 {{ formatTime(demand.updatedAt) }}</time>
          </div>
          <h3 class="title-link">{{ demand.title || '未命名草稿' }}</h3>
          <p class="card-desc">{{ demand.content || '尚未填写请求说明' }}</p>
          <div class="card-info">
            <span><strong>地点</strong>{{ demand.location || '地点待定' }}</span>
            <span><strong>截止时间</strong>{{ formatTime(demand.deadline) }}</span>
          </div>
          <div class="progress-row">
            <div><span>互助进度</span><strong>{{ demand.acceptedPerson }} / {{ demand.needPerson }} 人</strong></div>
            <t-progress :percentage="demand.needPerson ? Math.round(demand.acceptedPerson / demand.needPerson * 100) : 0" :show-label="false" :label="false" size="small" />
          </div>
        </t-card>
      </RouterLink>
    </div>

    <div v-if="page?.totalElements > 0" class="pagination-row">
      <t-pagination :current="page.page + 1" :page-size="page.size" :total="page.totalElements" :show-page-size="false" @current-change="changePage" />
    </div>

  </DemandWorkspace>
</template>

<style scoped>
.manage-heading{margin-bottom:24px;display:flex;align-items:flex-end;justify-content:space-between;gap:20px}.manage-heading p{margin-top:7px;color:var(--app-text-secondary)}.page-kicker{color:var(--app-primary);font-size:10px;font-weight:700;letter-spacing:.12em}.control-panel{margin-bottom:18px;overflow:hidden;border:1px solid var(--app-border);border-radius:16px;background:white;box-shadow:0 5px 18px rgba(16,47,87,.035)}.overview-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));background:#fff}.overview-item{position:relative;min-width:0;padding:18px 20px;display:flex;align-items:center;gap:12px;border:0;background:#fff;color:inherit;cursor:pointer;text-align:left;transition:background-color .16s ease}.overview-item+.overview-item{border-left:1px solid var(--app-border)}.overview-item:hover{background:#f8fbff}.overview-item.active{background:#f1f7ff;box-shadow:inset 0 -3px 0 var(--app-primary)}.overview-icon{width:40px;height:40px;display:grid;place-items:center;flex:none;border-radius:11px;color:var(--app-primary);background:var(--app-primary-soft);font-size:20px}.overview-copy{min-width:0;display:grid;gap:2px}.overview-copy strong{font-size:23px;line-height:1.2}.overview-copy>span{color:var(--app-text-secondary);font-size:11px}.filter-area{padding:16px 18px 18px;border-top:1px solid var(--app-border);background:#fbfdff}.filter-form{display:grid;gap:8px}.filter-row{display:grid;grid-template-columns:minmax(190px,1.6fr) repeat(3,minmax(120px,1fr)) auto;gap:10px}.filter-actions{display:flex;gap:8px}.date-filter{color:var(--app-text-secondary);font-size:12px}.date-filter summary{width:max-content;padding:3px 0;cursor:pointer;color:var(--app-primary);font-weight:500}.date-fields{margin-top:10px;display:grid;grid-template-columns:repeat(2,220px);gap:14px}.date-fields label{display:grid;gap:5px}.result-heading{min-height:56px;margin-top:18px;display:flex;align-items:center;justify-content:space-between}.result-heading>div{display:flex;align-items:baseline;gap:10px}.result-heading span{color:var(--app-text-secondary);font-size:12px}.demand-grid{margin-top:8px;display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px}.demand-card{padding:22px;border:1px solid var(--app-border);border-radius:16px;box-shadow:0 5px 18px rgba(16,47,87,.035);transition:all .18s ease}.demand-card:hover{border-color:#b2cbf0;box-shadow:0 12px 30px rgba(16,65,124,.08);transform:translateY(-2px)}.card-head{display:flex;align-items:center;justify-content:space-between;gap:12px}.card-head>div{display:flex;align-items:center;gap:8px}.card-head>div>span{color:var(--app-text-secondary);font-size:11px}.card-head time{color:#8c98a8;font-size:10px}.title-link{display:block;margin:14px 0 8px;color:#1d2e44;font-size:18px;font-weight:650;line-height:1.45}.title-link:hover{color:var(--app-primary)}.card-desc{display:-webkit-box;min-height:2.9em;overflow:hidden;color:var(--app-text-secondary);font-size:12px;line-height:1.65;-webkit-box-orient:vertical;-webkit-line-clamp:2}.card-info{margin-top:16px;padding:11px 12px;display:grid;grid-template-columns:1fr 1fr;gap:12px;border-radius:10px;background:#f6f9fd}.card-info span{min-width:0;display:grid;gap:2px;overflow:hidden;color:#354b63;font-size:12px;text-overflow:ellipsis;white-space:nowrap}.card-info strong{color:#8a96a6;font-size:9px;font-weight:500}.progress-row{margin-top:16px}.progress-row>div{display:flex;justify-content:space-between;margin-bottom:7px}.progress-row span{color:var(--app-text-secondary);font-size:11px}.progress-row strong{font-size:11px}.card-actions{margin-top:18px;padding-top:15px;display:flex;align-items:center;flex-wrap:wrap;gap:7px;border-top:1px solid var(--app-border)}.deadline-warning{margin-left:auto;color:#b54708;font-size:10px}.pagination-row{margin-top:26px;display:flex;justify-content:center}.error-card{padding:24px;display:flex;align-items:center;justify-content:space-between;gap:16px;border:1px solid var(--app-border);border-radius:14px}.empty-card{padding:48px 20px;border:1px dashed #cddbee;border-radius:16px;background:white}@media(max-width:1050px){.filter-row{grid-template-columns:repeat(2,minmax(0,1fr))}.filter-row>:first-child{grid-column:1/-1}.filter-actions{justify-content:flex-end}}@media(max-width:760px){.manage-heading{align-items:flex-start;flex-direction:column}.overview-grid{grid-template-columns:repeat(2,minmax(0,1fr))}.overview-item:nth-child(odd){border-left:0}.overview-item:nth-child(n+3){border-top:1px solid var(--app-border)}.filter-row{grid-template-columns:1fr}.filter-row>:first-child{grid-column:auto}.filter-actions{justify-content:stretch}.filter-actions>.t-button{flex:1}.demand-grid{grid-template-columns:1fr}.date-fields{grid-template-columns:1fr}}@media(max-width:480px){.overview-item{padding:15px 14px;gap:10px}.overview-icon{width:36px;height:36px;font-size:18px}.filter-area{padding:14px}.card-info{grid-template-columns:1fr}.demand-card{padding:17px}}
.overview-item:hover {
  background: #f7f9fc;
}

.overview-item.active {
  background: #eef2f7;
  box-shadow: none;
}

.overview-item.active .overview-icon {
  color: #fff;
  background: var(--app-primary);
}

.overview-item.active .overview-copy > span {
  color: #475467;
  font-weight: 600;
}

.demand-card-link {
  min-width: 0;
  display: block;
  color: inherit;
}

.demand-card-link .demand-card {
  height: 100%;
  cursor: pointer;
}

.control-panel {
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-card-shadow);
}

.filter-area {
  padding: 18px 20px 20px;
}

.demand-grid {
  gap: var(--app-section-gap);
}

.demand-card {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.demand-card:hover {
  border-color: #bdcde2;
  box-shadow: 0 4px 12px rgba(24, 52, 90, 0.075);
  transform: translateY(-2px);
}

.card-info {
  margin-top: 18px;
  padding: 12px 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.progress-row {
  margin-top: 18px;
}

.error-card,
.empty-card {
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius);
  background: #fff;
  box-shadow: var(--app-card-shadow);
}
</style>
