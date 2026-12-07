<script setup>
import { computed, reactive, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Plus, Search } from '@element-plus/icons-vue'
import { demandApi } from '../api'
import { useAuthStore } from '../stores/auth'
import DemandWorkspace from './DemandWorkspace.vue'
import DemandDecision from './DemandDecision.vue'
import { canEditDemand, categories, demandLabels, demandStatus, formatTime, isPast } from './demandUi'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const filters = reactive({ keyword: '', status: '', category: '', sortBy: 'updatedAt', deadlineOn: '', updatedOn: '' })
const page = ref(null)
const loading = ref(true)
const error = ref('')
const notice = ref('')
const decision = ref(null)
const actionError = ref('')
const busy = ref(false)
const seenCategories = reactive(new Set(categories))
const orderOptions = { updatedAt: '最近更新', createdAt: '最近创建', deadline: '截止时间' }
const hasFilters = computed(() => Boolean(route.query.keyword || route.query.category || route.query.status || route.query.deadlineOn || route.query.updatedOn))
const categoryOptions = computed(() => [...new Set([...seenCategories, filters.category].filter(Boolean))])

function setFilters(pageNumber = 0) {
  const query = Object.fromEntries(Object.entries({ ...filters, keyword: filters.keyword.trim(), page: pageNumber }).filter(([, value]) => value !== '' && value !== 0))
  return router.push({ name: 'myDemands', query })
}

function resetFilters() {
  return router.push({ name: 'myDemands' })
}

function changePage(pageNumber) {
  return router.push({ name: 'myDemands', query: { ...route.query, page: pageNumber || undefined } })
}

// The list API supports sorting by date, but does not accept date filters.
async function listWithDates(params, deadlineOn, updatedOn, signal) {
  if (!deadlineOn && !updatedOn) return demandApi.list(params, { signal })

  const matches = []
  for (let page = 0; ; page += 1) {
    const result = await demandApi.list({ ...params, page, size: 50 }, { signal })
    matches.push(...result.content.filter((item) =>
      (!deadlineOn || item.deadline?.startsWith(deadlineOn))
      && (!updatedOn || item.updatedAt?.startsWith(updatedOn))))
    if (result.last || page + 1 >= result.totalPages) break
  }

  const { page, size } = params
  const totalPages = Math.ceil(matches.length / size)
  return {
    content: matches.slice(page * size, (page + 1) * size),
    page, size, totalPages, totalElements: matches.length,
    first: page === 0, last: page + 1 >= totalPages,
  }
}

let request = 0
let controller
onScopeDispose(() => controller?.abort())
async function load() {
  controller?.abort()
  controller = new AbortController()
  const { signal } = controller
  const current = ++request
  loading.value = true
  error.value = ''
  page.value = null
  const query = route.query
  const sortBy = Object.hasOwn(orderOptions, query.sortBy) ? query.sortBy : 'updatedAt'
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
    const index = Number.isSafeInteger(rawPage) && rawPage >= 0 ? rawPage : 0
    const result = await listWithDates({
      publisherId: auth.currentUserId,
      keyword: filters.keyword,
      category: filters.category,
      status,
      sortBy,
      direction: sortBy === 'deadline' ? 'asc' : 'desc',
      page: index,
      size: 8,
    }, deadlineOn, updatedOn, signal)
    if (current !== request) return
    if (index > 0 && index >= result.totalPages) {
      await router.replace({ name: 'myDemands', query: { ...query, page: Math.max(0, result.totalPages - 1) || undefined } })
      return
    }
    for (const demand of result.content) {
      if (demand.category) seenCategories.add(demand.category)
    }
    page.value = result
  } catch (failure) {
    if (current === request) error.value = failure.message
  } finally {
    if (current === request) loading.value = false
  }
}
watch(() => route.query, load, { immediate: true })

function ask(kind, demand) {
  const actions = {
    remove: ['删除草稿', '删除后将无法在列表中恢复此草稿。'],
    cancel: ['取消需求', '取消后，需求将停止接单。'],
  }
  const [label, description] = actions[kind]
  actionError.value = ''
  decision.value = { kind, label, description: `「${demand.title}」${description}`, id: demand.id }
}

async function act(kind, id, reason) {
  if (busy.value) return
  busy.value = true
  notice.value = ''
  actionError.value = ''
  try {
    if (kind === 'cancel') await demandApi.cancel(id, reason)
    else if (kind === 'remove') await demandApi.remove(id)
    else await demandApi.publish(id)
    decision.value = null
    notice.value = { cancel: '需求已取消。', remove: '草稿已删除。', publish: '需求已发布。' }[kind]
    await load()
  } catch (failure) {
    actionError.value = failure.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <DemandWorkspace section="manage">
    <div class="dw-hero dw-row dw-between">
      <div><h1>我的需求</h1><p>继续编辑草稿，查看接单进度和已结束的需求。</p></div>
      <RouterLink class="dw-btn dw-primary" :to="{ name: 'createDemand' }"><Plus aria-hidden="true" /> 发布需求</RouterLink>
    </div>
    <div class="dw-stack">
      <form class="dw-card dw-filter" aria-label="筛选我的需求" @submit.prevent="setFilters()">
        <div class="dw-field"><label for="mine-keyword">关键词</label><input id="mine-keyword" v-model="filters.keyword" class="dw-control" type="search" placeholder="搜索标题或说明" /></div>
        <div class="dw-field"><label for="mine-status">需求状态</label><select id="mine-status" v-model="filters.status" class="dw-control"><option value="">全部状态</option><option v-for="(label, value) in demandLabels" :key="value" :value="String(value)">{{ label }}</option></select></div>
        <div class="dw-field">
          <label for="mine-category">分类</label>
          <select id="mine-category" v-model="filters.category" class="dw-control">
            <option value="">全部分类</option>
            <option v-for="category in categoryOptions" :key="category" :value="category">{{ category }}</option>
          </select>
        </div>
        <div class="dw-field"><label for="mine-sort">排序</label><select id="mine-sort" v-model="filters.sortBy" class="dw-control"><option v-for="(label, value) in orderOptions" :key="value" :value="value">{{ label }}</option></select></div>
        <button class="dw-btn dw-primary" type="submit"><Search aria-hidden="true" /> 筛选</button>
        <details class="dw-wide" :open="filters.deadlineOn || filters.updatedOn ? true : undefined">
          <summary>按日期筛选</summary>
          <div class="dw-date-filters dw-row">
            <div class="dw-field"><label for="mine-deadline">截止日期</label>
              <input id="mine-deadline" v-model="filters.deadlineOn" class="dw-control" type="date" />
            </div>
            <div class="dw-field"><label for="mine-updated">更新日期</label>
              <input id="mine-updated" v-model="filters.updatedOn" class="dw-control" type="date" />
            </div>
          </div>
        </details>
        <button v-if="hasFilters" type="button" class="dw-btn" @click="resetFilters">清除筛选</button>
      </form>
      <p v-if="notice" class="dw-notice dw-success" role="status">{{ notice }}</p>
      <p v-if="actionError && !decision" class="dw-notice dw-error" role="alert">{{ actionError }}</p>
      <section class="dw-card dw-stack" aria-labelledby="mine-results">
        <div class="dw-row dw-between"><h2 id="mine-results">需求列表</h2><p v-if="page" role="status" class="dw-muted">共 {{ page.totalElements }} 条</p></div>
        <p v-if="loading" role="status">正在加载需求…</p>
        <div v-else-if="error" role="alert" class="dw-notice dw-error">{{ error }} <button class="dw-btn" type="button" @click="load">重试</button></div>
        <div v-else-if="!page?.content.length" class="dw-empty">
          <h3>{{ hasFilters ? '没有符合条件的需求' : '还没有发布记录' }}</h3>
          <p class="dw-muted">{{ hasFilters ? '试试其他关键词或清除筛选。' : '创建一条需求，或者先保存成草稿。' }}</p>
          <button v-if="hasFilters" class="dw-btn" type="button" @click="resetFilters">清除筛选</button>
          <RouterLink v-else class="dw-btn dw-primary" :to="{ name: 'createDemand' }">发布需求</RouterLink>
        </div>
        <ul v-else class="dw-list">
          <li v-for="demand in page.content" :key="demand.id" class="dw-item">
            <div>
              <div class="dw-row"><h3><RouterLink :to="{ name: 'demandDetail', params: { id: demand.id } }">{{ demand.title }}</RouterLink></h3><span class="dw-pill" :data-status="demand.status">{{ demandLabels[demand.status] }}</span></div>
              <p class="dw-hint">{{ demand.category }} · {{ demand.location || '地点待定' }} · 更新于 {{ formatTime(demand.updatedAt) }}</p>
              <p class="dw-hint">截止 {{ formatTime(demand.deadline) }} · 已接 {{ demand.acceptedPerson }}/{{ demand.needPerson }} 人</p>
            </div>
            <div class="dw-actions">
              <RouterLink v-if="canEditDemand(demand)" class="dw-btn" :to="{ name: 'editDemand', params: { id: demand.id } }">编辑</RouterLink>
              <template v-if="demand.status === demandStatus.DRAFT">
                <button class="dw-btn" type="button" :disabled="busy || isPast(demand.deadline)" @click="act('publish', demand.id)">发布</button>
                <span v-if="isPast(demand.deadline)" class="dw-hint">请先更新截止时间</span>
                <button v-if="demand.acceptedPerson === 0" class="dw-btn dw-danger" type="button" :disabled="busy" @click="ask('remove', demand)">删除</button>
              </template>
              <button v-else-if="demand.status === demandStatus.OPEN && demand.acceptedPerson === 0" class="dw-btn dw-danger" type="button" :disabled="busy" @click="ask('cancel', demand)">取消需求</button>
              <RouterLink v-if="demand.status !== demandStatus.DRAFT" class="dw-btn" :to="{ name: 'demandDetail', params: { id: demand.id }, hash: '#demand-acceptances' }">查看接单</RouterLink>
            </div>
          </li>
        </ul>
        <nav v-if="page?.totalPages > 1" class="dw-row" aria-label="需求列表分页">
          <button class="dw-btn" type="button" :disabled="page.first" @click="changePage(page.page - 1)">上一页</button>
          <span>第 {{ page.page + 1 }} / {{ page.totalPages }} 页</span>
          <button class="dw-btn" type="button" :disabled="page.last" @click="changePage(page.page + 1)">下一页</button>
        </nav>
      </section>
    </div>
    <DemandDecision :decision="decision" :busy="busy" :error="actionError" @dismiss="decision = null"
      @confirm="act(decision.kind, decision.id, $event)" />
  </DemandWorkspace>
</template>
