<script setup>
import {
  AlarmIcon,
  LocationIcon,
  SearchIcon,
  UsergroupIcon,
} from 'tdesign-icons-vue-next'
import { computed, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { demandApi, STATUS } from '../api'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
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
const loading = ref(true)
const error = ref('')
const pageData = ref(null)
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [])
let controller
let requestId = 0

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

const activeKeyword = computed(() => typeof route.query.keyword === 'string' ? route.query.keyword.trim() : '')
const keyword = ref(activeKeyword.value)
const resultHeading = computed(() => {
  const count = pageData.value?.totalElements ?? 0
  return activeKeyword.value
    ? `“${activeKeyword.value}”的搜索结果有 ${count} 条`
    : `全部请求的搜索结果有 ${count} 条`
})

watch(activeKeyword, (value) => {
  keyword.value = value
})

function submitSearch() {
  const value = keyword.value.trim()
  router.push({ name: 'search', query: value ? { keyword: value } : {} })
}

function parsePage(value) {
  const number = Number(value)
  return Number.isSafeInteger(number) && number > 0 ? number - 1 : 0
}

function imageFallback(event, category) {
  event.currentTarget.src = categoryImages[category] || pickupImageUrl
}

function taskImage(demand) {
  return demand.picturesUrl?.[0] || categoryImages[demand.category] || pickupImageUrl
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
  return `${Math.floor(hours / 24)} 天前`
}

function deadlineText(value) {
  if (!value) return '时间待协商'
  const time = new Date(value).getTime()
  if (!Number.isFinite(time)) return '时间待协商'
  if (time <= Date.now()) return '已截止'
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(time)
}

function goToPage(page) {
  router.push({
    name: 'search',
    query: {
      ...(activeKeyword.value ? { keyword: activeKeyword.value } : {}),
      ...(page > 1 ? { page } : {}),
    },
  })
}

async function loadResults() {
  controller?.abort()
  controller = new AbortController()
  const current = ++requestId
  const pageIndex = parsePage(route.query.page)
  loading.value = true
  error.value = ''
  pageData.value = null
  try {
    const result = await demandApi.list({
      status: STATUS.demand.OPEN,
      keyword: activeKeyword.value,
      sortBy: 'createdAt',
      direction: 'desc',
      page: pageIndex,
      size: 8,
    }, { signal: controller.signal })
    if (current !== requestId) return
    if (pageIndex > 0 && result.totalPages > 0 && pageIndex >= result.totalPages) {
      await goToPage(result.totalPages)
      return
    }
    pageData.value = result
  } catch (cause) {
    if (current === requestId && cause.code !== 'REQUEST_CANCELLED') {
      error.value = cause.message || '搜索失败，请稍后重试'
    }
  } finally {
    if (current === requestId) loading.value = false
  }
}

watch(() => [route.query.keyword, route.query.page], loadResults, { immediate: true })
onScopeDispose(() => controller?.abort())
</script>

<template>
  <AppFrame wide>
    <div class="search-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="search-banner" aria-label="搜索请求标题">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1>搜索请求</h1>
          </div>
          <p>{{ activeKeyword ? `正在查看与“${activeKeyword}”相关的公开请求。` : '查找你关心的校园互助请求。' }}</p>
        </div>
        <form class="search-banner-form" role="search" @submit.prevent="submitSearch">
          <t-input v-model="keyword" size="large" clearable placeholder="搜索请求标题、说明或地点" aria-label="搜索互助请求">
            <template #prefix-icon><SearchIcon /></template>
          </t-input>
          <t-button type="submit" size="large" theme="primary">搜索</t-button>
        </form>
      </section>
    </div>
    <div class="result-title-row">
      <h2>{{ loading ? '正在搜索…' : resultHeading }}</h2>
    </div>

    <div v-if="loading" class="result-grid" aria-label="正在加载搜索结果">
      <t-card v-for="index in 4" :key="index" class="result-card skeleton-card" :bordered="false">
        <t-skeleton animation="gradient" theme="article" />
        <t-skeleton animation="gradient" :row-col="[[{ width: '72%', height: '22px', marginTop: '14px' }], [{ width: '100%', height: '44px', marginTop: '16px' }]]" />
      </t-card>
    </div>

    <t-alert v-else-if="error" theme="error" :message="error" show-icon>
      <template #operation><t-button size="small" variant="outline" @click="loadResults">重试</t-button></template>
    </t-alert>

    <div v-else-if="pageData?.content.length" class="result-grid" role="list">
      <RouterLink
        v-for="demand in pageData.content"
        :key="demand.id"
        :to="{ name: 'demandDetail', params: { id: demand.id } }"
        class="result-link"
        role="listitem"
      >
        <t-card class="result-card" :bordered="false">
          <div class="result-image">
            <img :src="taskImage(demand)" :alt="`${demand.category}请求示意图`" loading="lazy" @error="imageFallback($event, demand.category)" />
          </div>
          <div class="result-body">
            <div class="result-topline">
              <t-tag theme="primary" variant="light" size="small">{{ demand.category }}</t-tag>
              <span>{{ relativeTime(demand.createdAt) }}</span>
            </div>
            <h3>{{ demand.title }}</h3>
            <p>{{ demand.content }}</p>
            <div class="result-facts">
              <span><LocationIcon /> {{ demand.location || '地点待协商' }}</span>
              <span><AlarmIcon /> {{ deadlineText(demand.deadline) }}</span>
            </div>
            <div class="result-footer">
              <t-avatar size="30px" shape="circle">{{ Array.from(demand.publisherName || '同')[0] }}</t-avatar>
              <strong>{{ demand.publisherName }}</strong>
              <span><UsergroupIcon /> 还需 {{ Math.max(0, demand.needPerson - demand.acceptedPerson) }} 人</span>
            </div>
          </div>
        </t-card>
      </RouterLink>
    </div>

    <t-empty v-else description="没有找到相关请求，换个关键词试试" />

    <div v-if="pageData?.totalElements > 0" class="search-pagination">
      <t-pagination
        :current="pageData.page + 1"
        :page-size="pageData.size"
        :total="pageData.totalElements"
        :show-page-size="false"
        @current-change="goToPage"
      />
    </div>
  </AppFrame>
</template>

<style scoped>
.back-button{margin-bottom:15px;padding:0;display:inline-flex;align-items:center;gap:6px;border:0;color:var(--app-primary);background:transparent;cursor:pointer;font-size:13px;font-weight:500}.search-header{margin-bottom:24px;padding:25px 28px;display:flex;align-items:center;justify-content:space-between;gap:28px;border:1px solid var(--app-border);border-radius:17px;background:linear-gradient(135deg,#fff,#f6faff)}.search-kicker{color:var(--app-primary);font-size:10px;font-weight:700;letter-spacing:.12em}.search-header h1{margin-top:5px}.search-header p{margin-top:6px;color:var(--app-text-secondary);font-size:12px}.search-form{width:min(100%,500px);display:grid;grid-template-columns:minmax(0,1fr) auto;gap:9px}.result-title-row{margin-bottom:18px;padding-bottom:14px;border-bottom:1px solid var(--app-border)}.result-title-row h2{color:#20364f;font-size:20px;font-weight:650}.result-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:20px}.result-link{min-width:0}.result-card{height:100%;overflow:hidden;border:1px solid var(--app-border);border-radius:15px;background:white;box-shadow:0 5px 18px rgba(20,56,98,.04);transition:all .18s ease}.result-link:hover .result-card{border-color:#afc8ee;box-shadow:0 14px 32px rgba(20,56,98,.09);transform:translateY(-3px)}.result-card :deep(.t-card__body){height:100%;padding:0;display:flex;flex-direction:column}.result-image{height:170px;overflow:hidden;background:#eaf1fa}.result-image img{width:100%;height:100%;display:block;object-fit:cover;filter:saturate(.82);transition:transform .25s ease}.result-link:hover .result-image img{transform:scale(1.035)}.result-body{padding:17px 19px 19px;display:flex;flex:1;flex-direction:column}.result-topline{display:flex;align-items:center;justify-content:space-between}.result-topline>span{color:#8d99a8;font-size:10px}.result-body h3{margin:10px 0 7px;color:#20364f;font-size:17px;font-weight:650;line-height:1.45}.result-link:hover h3{color:var(--app-primary)}.result-body>p{display:-webkit-box;margin:0 0 13px;overflow:hidden;color:var(--app-text-secondary);font-size:12px;line-height:1.65;-webkit-box-orient:vertical;-webkit-line-clamp:2}.result-facts{padding:9px 11px;display:grid;grid-template-columns:1fr 1fr;gap:10px;border-radius:9px;background:#f6f9fd;color:#66768a;font-size:10px}.result-facts span{min-width:0;display:flex;align-items:center;gap:5px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}.result-facts svg{flex:none;color:#7791b3}.result-footer{margin-top:auto;padding-top:15px;display:flex;align-items:center;gap:7px}.result-footer strong{flex:1;color:#40556d;font-size:11px}.result-footer>span{display:inline-flex;align-items:center;gap:4px;color:#738397;font-size:10px}.skeleton-card :deep(.t-card__body){padding:18px}.search-pagination{margin-top:28px;display:flex;justify-content:center}@media(max-width:800px){.search-header{align-items:flex-start;flex-direction:column;gap:18px}.search-form{width:100%}.result-grid{grid-template-columns:1fr}}@media(max-width:520px){.search-header{padding:19px}.search-form{grid-template-columns:1fr}.result-facts{grid-template-columns:1fr}}
.result-title-row {
  padding-top: 26px;
}

.search-header {
  margin-bottom: 24px;
  padding: 4px 0 24px;
  border: 0;
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.result-grid {
  gap: var(--app-section-gap);
}

.result-card {
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.result-link:hover .result-card {
  border-color: #bdcde2;
  box-shadow: 0 4px 12px rgba(24, 52, 90, 0.075);
  transform: translateY(-2px);
}

.result-body {
  padding: var(--app-card-padding);
}

.result-body h3 {
  margin: 12px 0 8px;
}

.result-facts {
  padding: 12px 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.result-footer {
  padding-top: 18px;
}

.skeleton-card :deep(.t-card__body) {
  padding: var(--app-card-padding);
}

.search-banner-space {
  width: 100%;
  height: 0;
  margin-top: -30px;
}

.search-banner {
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

.search-banner h1 {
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

.search-banner p {
  margin-top: 5px;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.search-banner-form {
  width: min(100%, 420px);
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  align-self: center;
}

@media (max-width: 800px) {
  .search-banner-form {
    width: 100%;
    align-self: stretch;
  }
}

@media (max-width: 760px) {
  .search-banner-space {
    margin-top: -20px;
  }

  .search-banner {
    width: calc(100% - 28px);
  }
}
</style>
