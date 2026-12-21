<script setup>
import {
  CheckCircleIcon,
  FolderOpenIcon,
  HistoryIcon,
  SearchIcon,
  TaskIcon,
} from 'tdesign-icons-vue-next'
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'

import { acceptanceApi, demandApi, STATUS } from '../api'
import AppFrame from './AppFrame.vue'

const router = useRouter()
const loading = ref(true)
const error = ref('')
const records = ref([])
const demands = reactive({})
const keyword = ref('')
const filterStatus = ref('')
const sortOrder = ref('latest')
const dateOn = ref('')
const currentPage = ref(1)
const pageSize = 6
const labels = ['待确认', '进行中', '已完成', '已取消', '已过期']
const themes = ['warning', 'primary', 'success', 'default', 'default']
const statusOptions = [
  { label: '全部进度', value: '' },
  ...labels.map((label, value) => ({ label, value: String(value) })),
]
const sortOptions = [
  { label: '最近参与', value: 'latest' },
  { label: '最早参与', value: 'earliest' },
  { label: '最近完成', value: 'completed' },
]

const overview = computed(() => ({
  total: records.value.length,
  pending: records.value.filter((record) => record.status === STATUS.acceptance.PENDING).length,
  active: records.value.filter((record) => record.status === STATUS.acceptance.IN_PROGRESS).length,
  completed: records.value.filter((record) => record.status === STATUS.acceptance.COMPLETED).length,
}))
const hasFilters = computed(() => Boolean(keyword.value.trim() || filterStatus.value || dateOn.value))
const filteredRecords = computed(() => {
  const query = keyword.value.trim().toLowerCase()
  const filtered = records.value.filter((record) => {
    if (filterStatus.value && String(record.status) !== filterStatus.value) return false
    if (dateOn.value && !record.acceptedAt?.startsWith(dateOn.value)) return false
    if (!query) return true
    const demand = demands[record.demandId]
    return [
      demand?.title,
      demand?.publisherName,
      demand?.category,
      demand?.location,
      labels[record.status],
    ].join(' ').toLowerCase().includes(query)
  })
  return [...filtered].sort((left, right) => {
    if (sortOrder.value === 'completed') {
      return recordTime(right.completedAt || right.acceptedAt) - recordTime(left.completedAt || left.acceptedAt)
    }
    const difference = recordTime(right.acceptedAt) - recordTime(left.acceptedAt)
    return sortOrder.value === 'earliest' ? -difference : difference
  })
})
const paginatedRecords = computed(() => {
  const start = (currentPage.value - 1) * pageSize
  return filteredRecords.value.slice(start, start + pageSize)
})

watch([keyword, filterStatus, sortOrder, dateOn], () => {
  currentPage.value = 1
})

function recordTime(value) {
  const time = value ? new Date(value).getTime() : 0
  return Number.isFinite(time) ? time : 0
}

function formatTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}

function progressPercent(record) {
  if (record.status === STATUS.acceptance.COMPLETED) return 100
  if (record.status === STATUS.acceptance.IN_PROGRESS) return 60
  if (record.status === STATUS.acceptance.PENDING) return 25
  return 0
}

function progressLabel(record) {
  if (record.status === STATUS.acceptance.COMPLETED) return '互助已完成'
  if (record.status === STATUS.acceptance.IN_PROGRESS) return '正在互助'
  if (record.status === STATUS.acceptance.PENDING) return '等待确认'
  return labels[record.status] || '状态待更新'
}

function resetFilters() {
  keyword.value = ''
  filterStatus.value = ''
  dateOn.value = ''
  sortOrder.value = 'latest'
  currentPage.value = 1
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await acceptanceApi.mine({ page: 0, size: 30 })
    records.value = result.content || []
    const demandIds = [...new Set(records.value.map((record) => record.demandId).filter(Boolean))]
    await Promise.allSettled(demandIds.map(async (demandId) => {
      if (demands[demandId]) return
      try {
        demands[demandId] = await demandApi.get(demandId)
      } catch {
        // 无法访问的请求保留互助时间与状态，不影响其他卡片显示。
      }
    }))
  } catch (cause) {
    error.value = cause.message || '暂时无法加载互助记录'
    records.value = []
  } finally {
    loading.value = false
  }
}

load()
</script>

<template>
  <AppFrame active="acceptances" wide>
    <div class="manage-heading">
      <div>
        <span class="page-kicker">我参与的互助</span>
        <h1 class="app-page-title">我的互助</h1>
        <p>查看我参加的请求，随时了解互助进度和完成情况。</p>
      </div>
    </div>

    <section class="control-panel" aria-label="互助概览与查找">
      <div class="overview-grid" role="group" aria-label="按进度查看互助">
        <button type="button" class="overview-item" :class="{ active: !filterStatus }" :aria-pressed="!filterStatus" @click="filterStatus = ''">
          <span class="overview-icon"><FolderOpenIcon /></span>
          <span class="overview-copy"><strong>{{ overview.total }}</strong><span>全部互助</span></span>
        </button>
        <button type="button" class="overview-item" :class="{ active: filterStatus === String(STATUS.acceptance.PENDING) }" :aria-pressed="filterStatus === String(STATUS.acceptance.PENDING)" @click="filterStatus = String(STATUS.acceptance.PENDING)">
          <span class="overview-icon"><HistoryIcon /></span>
          <span class="overview-copy"><strong>{{ overview.pending }}</strong><span>待确认</span></span>
        </button>
        <button type="button" class="overview-item" :class="{ active: filterStatus === String(STATUS.acceptance.IN_PROGRESS) }" :aria-pressed="filterStatus === String(STATUS.acceptance.IN_PROGRESS)" @click="filterStatus = String(STATUS.acceptance.IN_PROGRESS)">
          <span class="overview-icon"><TaskIcon /></span>
          <span class="overview-copy"><strong>{{ overview.active }}</strong><span>进行中</span></span>
        </button>
        <button type="button" class="overview-item" :class="{ active: filterStatus === String(STATUS.acceptance.COMPLETED) }" :aria-pressed="filterStatus === String(STATUS.acceptance.COMPLETED)" @click="filterStatus = String(STATUS.acceptance.COMPLETED)">
          <span class="overview-icon"><CheckCircleIcon /></span>
          <span class="overview-copy"><strong>{{ overview.completed }}</strong><span>已完成</span></span>
        </button>
      </div>

      <div class="filter-area">
        <div class="filter-row">
          <t-input v-model="keyword" size="large" clearable placeholder="搜索请求标题、发起人或地点">
            <template #prefix-icon><SearchIcon /></template>
          </t-input>
          <t-select v-model="filterStatus" :options="statusOptions" size="large" placeholder="全部进度" />
          <t-select v-model="sortOrder" :options="sortOptions" size="large" placeholder="最近参与" />
          <div v-if="hasFilters || sortOrder !== 'latest'" class="filter-actions">
            <t-button size="large" variant="outline" @click="resetFilters">清除</t-button>
          </div>
        </div>
        <details class="date-filter" :open="dateOn || undefined">
          <summary>按参与日期查找</summary>
          <div class="date-fields">
            <label>参与日期<t-date-picker v-model="dateOn" value-type="YYYY-MM-DD" clearable placeholder="选择参与日期" /></label>
          </div>
        </details>
      </div>
    </section>

    <div class="result-heading">
      <div><h2 class="app-section-title">互助列表</h2><span>共 {{ filteredRecords.length }} 条记录</span></div>
    </div>

    <div v-if="loading" class="acceptance-grid">
      <t-card v-for="index in 4" :key="index" class="acceptance-card" :bordered="false">
        <t-skeleton animation="gradient" :row-col="[[{ width: '28%', height: '22px' }], [{ width: '72%', height: '26px', marginTop: '18px' }], [{ width: '100%', height: '18px', marginTop: '14px' }], [{ width: '100%', height: '8px', marginTop: '26px' }], [{ width: '64%', height: '20px', marginTop: '22px' }]]" />
      </t-card>
    </div>

    <t-card v-else-if="error" class="error-card" :bordered="false">
      <t-alert theme="error" :message="error" show-icon />
      <t-button variant="outline" @click="load">重新加载</t-button>
    </t-card>

    <t-empty
      v-else-if="!filteredRecords.length"
      class="empty-card"
      :title="hasFilters ? '没有符合条件的互助' : '还没有互助记录'"
      :description="hasFilters ? '换个关键词或查找条件试试。' : '去互助广场看看，遇到合适的请求就参加吧。'"
    >
      <template #action>
        <t-button v-if="hasFilters" variant="outline" @click="resetFilters">清除条件</t-button>
        <t-button v-else theme="primary" shape="round" @click="router.push({ name: 'home' })">去互助广场</t-button>
      </template>
    </t-empty>

    <template v-else>
      <div class="acceptance-grid">
        <RouterLink
          v-for="record in paginatedRecords"
          :key="record.id"
          :to="{ name: 'acceptanceDetail', params: { id: record.id } }"
          class="acceptance-card-link"
        >
          <t-card class="acceptance-card" :bordered="false">
            <div class="card-head">
              <div>
                <t-tag :theme="themes[record.status] || 'default'" variant="light">{{ labels[record.status] || '状态待更新' }}</t-tag>
                <span>{{ demands[record.demandId]?.category || '互助记录' }}</span>
              </div>
              <time>{{ formatTime(record.completedAt || record.cancelledAt || record.acceptedAt) }}</time>
            </div>
            <h3 class="title-link">{{ demands[record.demandId]?.title || '请求暂不可访问' }}</h3>
            <p class="card-desc">{{ demands[record.demandId]?.content || '暂时无法查看这个请求的详细说明。' }}</p>
            <div class="card-info">
              <span><strong>发起人</strong>{{ demands[record.demandId]?.publisherName || '未知发起人' }}</span>
              <span><strong>参与时间</strong>{{ formatTime(record.acceptedAt) }}</span>
            </div>
            <div class="progress-row">
              <div><span>互助进度</span><strong>{{ progressLabel(record) }}</strong></div>
              <t-progress :percentage="progressPercent(record)" :show-label="false" :label="false" size="small" />
            </div>
          </t-card>
        </RouterLink>
      </div>
      <div class="pagination-row">
        <t-pagination
          :current="currentPage"
          :page-size="pageSize"
          :total="filteredRecords.length"
          :show-page-size="false"
          @current-change="currentPage = $event"
        />
      </div>
    </template>
  </AppFrame>
</template>

<style scoped>
.manage-heading {
  margin-bottom: 24px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.manage-heading p {
  margin-top: 7px;
  color: var(--app-text-secondary);
}

.page-kicker {
  color: var(--app-primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.control-panel {
  margin-bottom: 18px;
  overflow: hidden;
  border: 1px solid var(--app-border);
  border-radius: 16px;
  background: white;
  box-shadow: 0 5px 18px rgba(16, 47, 87, 0.035);
}

.overview-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  background: #fff;
}

.overview-item {
  min-width: 0;
  padding: 18px 20px;
  display: flex;
  align-items: center;
  gap: 12px;
  border: 0;
  background: #fff;
  color: inherit;
  cursor: pointer;
  text-align: left;
  transition: background-color 0.16s ease;
}

.overview-item + .overview-item {
  border-left: 1px solid var(--app-border);
}

.overview-item:hover {
  background: #f7f9fc;
}

.overview-item.active {
  background: #eef2f7;
}

.overview-icon {
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  flex: none;
  border-radius: 11px;
  color: var(--app-primary);
  background: var(--app-primary-soft);
  font-size: 20px;
}

.overview-item.active .overview-icon {
  color: #fff;
  background: var(--app-primary);
}

.overview-copy {
  min-width: 0;
  display: grid;
  gap: 2px;
}

.overview-copy strong {
  font-size: 23px;
  line-height: 1.2;
}

.overview-copy > span {
  color: var(--app-text-secondary);
  font-size: 11px;
}

.overview-item.active .overview-copy > span {
  color: #475467;
  font-weight: 600;
}

.filter-area {
  padding: 16px 18px 18px;
  border-top: 1px solid var(--app-border);
  background: #fbfdff;
}

.filter-row {
  display: grid;
  grid-template-columns: minmax(210px, 1.7fr) repeat(2, minmax(140px, 1fr)) auto;
  gap: 10px;
}

.filter-actions {
  display: flex;
  gap: 8px;
}

.date-filter {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.date-filter summary {
  width: max-content;
  padding: 3px 0;
  cursor: pointer;
  color: var(--app-primary);
  font-weight: 500;
}

.date-fields {
  margin-top: 10px;
  display: grid;
  grid-template-columns: 220px;
  gap: 14px;
}

.date-fields label {
  display: grid;
  gap: 5px;
}

.result-heading {
  min-height: 56px;
  margin-top: 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.result-heading > div {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.result-heading span {
  color: var(--app-text-secondary);
  font-size: 12px;
}

.acceptance-grid {
  margin-top: 8px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.acceptance-card-link {
  min-width: 0;
  display: block;
  color: inherit;
}

.acceptance-card {
  height: 100%;
  padding: 22px;
  border: 1px solid var(--app-border);
  border-radius: 16px;
  box-shadow: 0 5px 18px rgba(16, 47, 87, 0.035);
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.acceptance-card-link:hover .acceptance-card {
  border-color: var(--app-border);
  box-shadow: 0 12px 30px rgba(16, 65, 124, 0.08);
  transform: translateY(-2px);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card-head > div {
  display: flex;
  align-items: center;
  gap: 8px;
}

.card-head > div > span {
  color: var(--app-text-secondary);
  font-size: 11px;
}

.card-head time {
  color: #8c98a8;
  font-size: 10px;
}

.title-link {
  display: block;
  margin: 14px 0 8px;
  color: #1d2e44;
  font-size: 18px;
  font-weight: 650;
  line-height: 1.45;
}

.acceptance-card-link:hover .title-link {
  color: var(--app-primary);
}

.card-desc {
  display: -webkit-box;
  min-height: 2.9em;
  margin: 0;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card-info {
  margin-top: 16px;
  padding: 11px 12px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  border-radius: 10px;
  background: #f6f9fd;
}

.card-info span {
  min-width: 0;
  display: grid;
  gap: 2px;
  overflow: hidden;
  color: #354b63;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.card-info strong {
  color: #8a96a6;
  font-size: 9px;
  font-weight: 500;
}

.progress-row {
  margin-top: 16px;
}

.progress-row > div {
  display: flex;
  justify-content: space-between;
  margin-bottom: 7px;
}

.progress-row span {
  color: var(--app-text-secondary);
  font-size: 11px;
}

.progress-row strong {
  font-size: 11px;
}

.pagination-row {
  margin-top: 26px;
  display: flex;
  justify-content: center;
}

.error-card {
  padding: 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  border: 1px solid var(--app-border);
  border-radius: 14px;
}

.empty-card {
  padding: 48px 20px;
  border: 1px dashed #cddbee;
  border-radius: 16px;
  background: white;
}

@media (max-width: 1050px) {
  .filter-row {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .filter-row > :first-child {
    grid-column: 1 / -1;
  }

  .filter-actions {
    justify-content: flex-end;
  }
}

@media (max-width: 760px) {
  .manage-heading {
    align-items: flex-start;
    flex-direction: column;
  }

  .overview-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .overview-item:nth-child(odd) {
    border-left: 0;
  }

  .overview-item:nth-child(n + 3) {
    border-top: 1px solid var(--app-border);
  }

  .filter-row {
    grid-template-columns: 1fr;
  }

  .filter-row > :first-child {
    grid-column: auto;
  }

  .filter-actions {
    justify-content: stretch;
  }

  .filter-actions > .t-button {
    flex: 1;
  }

  .acceptance-grid {
    grid-template-columns: 1fr;
  }

  .date-fields {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 480px) {
  .overview-item {
    padding: 15px 14px;
    gap: 10px;
  }

  .overview-icon {
    width: 36px;
    height: 36px;
    font-size: 18px;
  }

  .filter-area {
    padding: 14px;
  }

  .card-info {
    grid-template-columns: 1fr;
  }

  .acceptance-card {
    padding: 17px;
  }
}

.control-panel {
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-card-shadow);
}

.filter-area {
  padding: 18px 20px 20px;
}

.acceptance-grid {
  gap: var(--app-section-gap);
}

.acceptance-card {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.acceptance-card-link:hover .acceptance-card {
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

.error-card,
.empty-card {
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius);
  background: #fff;
  box-shadow: var(--app-card-shadow);
}
</style>
