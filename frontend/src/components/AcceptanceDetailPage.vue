<script setup>
import { ChatIcon, CheckCircleIcon, StarFilledIcon, UserIcon, UsergroupIcon } from 'tdesign-icons-vue-next'
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { acceptanceApi, commentApi, demandApi, STATUS, userApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { campusLabel } from '../utils/campus'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
import AppFeedbackDialog from './AppFeedbackDialog.vue'
import AppFrame from './AppFrame.vue'
import { demandLabels } from './demandUi'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const record = ref(null)
const demand = ref(null)
const publisher = ref(null)
const review = ref(null)
const loading = ref(true)
const reviewLoading = ref(false)
const busy = ref(false)
const error = ref('')
const demandError = ref('')
const reviewError = ref('')
const pendingAction = ref(null)
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [() => record.value?.id])
const labels = ['待确认', '进行中', '已完成', '已取消', '已过期']
const themes = ['warning', 'primary', 'success', 'default', 'default']
const requestThemes = ['default', 'success', 'primary', 'success', 'default', 'default']
const steps = ['参与互助', '进行中', '完成互助']
const isPublisher = computed(() => record.value && auth.isCurrentUser(record.value.publisherId))
const pending = computed(() => record.value?.status === STATUS.acceptance.PENDING)
const active = computed(() => record.value?.status === STATUS.acceptance.IN_PROGRESS)
const publisherId = computed(() => demand.value?.publisherId || record.value?.publisherId)
const publisherName = computed(() => publisher.value?.name || demand.value?.publisherName || '发起人')
const publisherInitial = computed(() => Array.from(publisherName.value)[0] || '发')
const currentStep = computed(() => {
  if (record.value?.status === STATUS.acceptance.COMPLETED) return 2
  if (record.value?.status === STATUS.acceptance.IN_PROGRESS
      || record.value?.status === STATUS.acceptance.CANCELLED
      || record.value?.status === STATUS.acceptance.EXPIRED) return 1
  return 0
})
const progressWidth = computed(() => `${currentStep.value / 2 * 100}%`)

function formatTime(value, fallback = '—') {
  return value ? value.replace('T', ' ').slice(0, 16) : fallback
}

function stepDone(index) {
  return record.value?.status === STATUS.acceptance.COMPLETED ? true : index < currentStep.value
}

async function loadReview(item) {
  review.value = null
  reviewError.value = ''
  if (item?.status !== STATUS.acceptance.COMPLETED) return
  reviewLoading.value = true
  try {
    const result = await commentApi.received(item.acceptorId, { page: 0, size: 100 })
    review.value = (result.content || []).find((comment) => String(comment.acceptanceId) === String(item.id)) || null
  } catch (cause) {
    reviewError.value = cause.message || '暂时无法加载评价'
  } finally {
    reviewLoading.value = false
  }
}

async function load() {
  loading.value = true
  error.value = ''
  demandError.value = ''
  review.value = null
  reviewError.value = ''
  demand.value = null
  publisher.value = null
  try {
    record.value = await acceptanceApi.get(route.params.id)
    const [demandResult, publisherResult] = await Promise.allSettled([
      demandApi.get(record.value.demandId),
      userApi.get(record.value.publisherId),
    ])
    if (demandResult.status === 'fulfilled') {
      demand.value = demandResult.value
    } else {
      demandError.value = '原请求暂时无法查看，以下互助记录仍然保留。'
    }
    if (publisherResult.status === 'fulfilled') publisher.value = publisherResult.value
    await loadReview(record.value)
  } catch (cause) {
    error.value = cause.message || '暂时无法加载互助详情'
    record.value = null
  } finally {
    loading.value = false
  }
}

function openAction(kind) {
  error.value = ''
  const actions = {
    confirm: {
      title: '确认参加',
      heading: '确认接受这次互助吗？',
      message: '确认后双方将进入互助进行中状态。',
      tone: 'success',
      confirmText: '确认参加',
      confirmTheme: 'primary',
    },
    complete: {
      title: '确认完成',
      heading: '确认本次互助已经完成吗？',
      message: '确认完成后，本次互助将进入评价环节。',
      tone: 'success',
      confirmText: '确认完成',
      confirmTheme: 'primary',
    },
    cancel: {
      title: '取消互助',
      heading: '确定要取消这次互助吗？',
      message: '取消后本次互助将停止，当前记录会保留为已取消。',
      tone: 'danger',
      confirmText: '确认取消互助',
      confirmTheme: 'danger',
    },
  }
  pendingAction.value = { kind, ...actions[kind] }
}

function dismissAction() {
  if (busy.value) return
  pendingAction.value = null
  error.value = ''
}

async function act(kind) {
  if (busy.value || !record.value) return
  busy.value = true
  error.value = ''
  try {
    if (kind === 'confirm') await acceptanceApi.confirm(record.value.id)
    if (kind === 'complete') await acceptanceApi.complete(record.value.id)
    if (kind === 'cancel') await acceptanceApi.cancel(record.value.id, '')
    pendingAction.value = null
    await load()
  } catch (cause) {
    error.value = cause.message || '暂时无法完成操作，请稍后重试'
  } finally {
    busy.value = false
  }
}

async function chat(group) {
  if (busy.value || !record.value) return
  busy.value = true
  error.value = ''
  try {
    const otherUserId = isPublisher.value ? record.value.acceptorId : record.value.publisherId
    const conversation = group
      ? await demandApi.getGroupConversation(record.value.demandId)
      : await demandApi.createPrivateConversation(record.value.demandId, otherUserId)
    await router.push({ name: 'myConversations', params: { conversationId: conversation.id } })
  } catch (cause) {
    error.value = cause.message || '暂时无法打开聊天'
  } finally {
    busy.value = false
  }
}

watch(() => route.params.id, load, { immediate: true })
</script>

<template>
  <AppFrame active="acceptances">
    <div v-if="loading" class="acceptance-loading"><t-loading text="正在加载互助详情…" /></div>
    <t-card v-else-if="!record" :bordered="false">
      <t-empty :description="error || '未找到互助记录'">
        <template #action><t-button @click="load">重试</t-button></template>
      </t-empty>
    </t-card>

    <template v-else>
      <div class="detail-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="detail-banner" aria-label="互助标题与操作">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1 :title="demand?.title || '请求暂不可访问'">{{ demand?.title || '请求暂不可访问' }}</h1>
            <div class="banner-labels">
              <t-tag v-if="demand?.category" variant="outline">{{ demand.category }}</t-tag>
              <t-tag :theme="themes[record.status] || 'default'" variant="light" size="large">
                {{ labels[record.status] || '状态待更新' }}
              </t-tag>
            </div>
          </div>
          <p>发起人 {{ publisherName }} · 参与于 {{ formatTime(record.acceptedAt) }}</p>
        </div>
        <div v-if="pending || active" class="banner-actions">
          <t-button v-if="demand?.needPerson === 1" size="large" variant="outline" :loading="busy" @click="chat(false)">
            <ChatIcon /> 进入对话
          </t-button>
          <t-button v-else-if="demand?.needPerson > 1" size="large" variant="outline" :loading="busy" @click="chat(true)">
            <UsergroupIcon /> 进入群聊
          </t-button>
          <t-button v-if="pending && isPublisher" size="large" theme="primary" :loading="busy" @click="openAction('confirm')"><CheckCircleIcon /> 确认参加</t-button>
          <t-button v-if="active && isPublisher" size="large" theme="primary" :loading="busy" @click="openAction('complete')"><CheckCircleIcon /> 确认完成</t-button>
          <t-button size="large" theme="danger" :loading="busy" @click="openAction('cancel')">取消互助</t-button>
        </div>
      </section>
      </div>

      <t-alert v-if="error" theme="error" :message="error" show-icon />

      <div class="detail-grid" :style="{ '--fixed-header-height': `${bannerHeight}px` }">
        <div class="detail-main">
          <t-card class="detail-card request-card" :bordered="false">
            <div class="card-heading">
              <h2>请求详情</h2>
              <t-tag v-if="demand?.category" variant="outline">{{ demand.category }}</t-tag>
            </div>
            <t-alert v-if="demandError" theme="info" :message="demandError" show-icon />
            <template v-if="demand">
              <p class="request-description">{{ demand.content || '发起人暂未填写请求说明。' }}</p>
              <div v-if="demand.picturesUrl?.length" class="request-pictures">
                <a
                  v-for="(url, index) in demand.picturesUrl"
                  :key="index"
                  :href="url"
                  target="_blank"
                  rel="noopener noreferrer"
                  :aria-label="`查看请求附图 ${index + 1}`"
                >
                  <img :src="url" :alt="`请求附图 ${index + 1}`" />
                </a>
              </div>
              <t-descriptions class="request-descriptions" :column="2" bordered>
                <t-descriptions-item label="请求类型">{{ demand.category || '—' }}</t-descriptions-item>
                <t-descriptions-item label="需要人数">{{ demand.needPerson ?? '—' }} 人</t-descriptions-item>
                <t-descriptions-item label="开始时间">{{ formatTime(demand.scheduledTime, '待协商') }}</t-descriptions-item>
                <t-descriptions-item label="报名截止">{{ formatTime(demand.deadline) }}</t-descriptions-item>
                <t-descriptions-item label="地点">{{ demand.location || '待协商' }}</t-descriptions-item>
                <t-descriptions-item label="校区">{{ campusLabel(demand.schoolId) }}</t-descriptions-item>
                <t-descriptions-item label="参与人数">{{ demand.acceptedPerson ?? 0 }} / {{ demand.needPerson ?? 0 }} 人</t-descriptions-item>
                <t-descriptions-item label="请求进度">
                  <t-tag :theme="requestThemes[demand.status] || 'default'" variant="light">
                    {{ demandLabels[demand.status] || '状态待更新' }}
                  </t-tag>
                </t-descriptions-item>
              </t-descriptions>
            </template>
          </t-card>
        </div>

        <aside class="detail-side">
          <t-card class="detail-card mutual-card" :bordered="false">
            <div class="side-heading">
              <h2>互助信息</h2>
              <t-tag :theme="themes[record.status] || 'default'" variant="light">
                {{ labels[record.status] || '状态待更新' }}
              </t-tag>
            </div>

            <div class="step-progress" aria-label="互助进度">
              <div class="step-line"><span :style="{ width: progressWidth }" /></div>
              <div class="step-nodes">
                <div
                  v-for="(step, index) in steps"
                  :key="step"
                  class="step-item"
                  :class="{ done: stepDone(index), active: index === currentStep }"
                >
                  <span class="step-node">
                    <CheckCircleIcon v-if="stepDone(index)" />
                  </span>
                  <span>{{ step }}</span>
                </div>
              </div>
            </div>

            <div class="mutual-times">
              <div>
                <span>参与时间</span>
                <strong>{{ formatTime(record.acceptedAt) }}</strong>
              </div>
              <div>
                <span>完成时间</span>
                <strong>{{ record.status === STATUS.acceptance.COMPLETED ? formatTime(record.completedAt) : '尚未完成' }}</strong>
              </div>
            </div>

            <p v-if="record.cancelReason" class="cancel-reason">
              {{ record.cancelledAt ? `${formatTime(record.cancelledAt)} 退出：` : '退出原因：' }}{{ record.cancelReason }}
            </p>

            <div class="publisher-block">
              <div class="publisher-title">发起人</div>
              <div class="publisher-main">
                <t-avatar size="48px" :image="publisher?.avatarUrl || undefined">{{ publisherInitial }}</t-avatar>
                <div>
                  <strong>{{ publisherName }}</strong>
                  <span><CheckCircleIcon /> 校园身份已验证</span>
                </div>
              </div>
              <div class="publisher-stats">
                <div><span>信用积分</span><strong>{{ publisher?.creditScore ?? '—' }}</strong></div>
                <div><span>平均评分</span><strong>{{ publisher?.ratingAvg ?? '—' }}</strong></div>
              </div>
              <t-button block variant="outline" @click="router.push(isPublisher ? { name: 'userProfile' } : { name: 'userInformation', params: { id: publisherId } })">
                <template #icon><UserIcon /></template>
                {{ isPublisher ? '查看我的主页' : '查看发起人主页' }}
              </t-button>
            </div>
          </t-card>
        </aside>
      </div>

      <t-card v-if="record.status === STATUS.acceptance.COMPLETED" class="detail-card review-card" :bordered="false">
        <div class="review-heading">
          <div>
            <h2>互助评价</h2>
            <p>发起人对本次互助的完成情况给出的评价</p>
          </div>
          <t-tag theme="success" variant="light">已完成</t-tag>
        </div>
        <t-alert v-if="reviewError" theme="error" :message="reviewError" show-icon />
        <div v-else-if="reviewLoading" class="review-loading"><t-loading size="small" text="正在加载评价…" /></div>
        <div v-else-if="review" class="review-content">
          <div class="review-top">
            <div class="review-author">
              <t-avatar size="40px" :image="publisher?.avatarUrl || undefined">{{ publisherInitial }}</t-avatar>
              <div><strong>{{ publisherName }}</strong><span>发起人 · {{ formatTime(review.createdAt) }}</span></div>
            </div>
            <div class="review-score" :aria-label="`${review.score} 星评价`">
              <StarFilledIcon v-for="index in 5" :key="index" :class="{ active: index <= review.score }" />
              <strong>{{ review.score }}.0</strong>
            </div>
          </div>
          <p class="review-text">{{ review.content }}</p>
          <div v-if="review.picturesUrl?.length" class="review-pictures">
            <a v-for="(url, index) in review.picturesUrl" :key="index" :href="url" target="_blank" rel="noopener noreferrer">
              <img :src="url" :alt="`评价图片 ${index + 1}`" />
            </a>
          </div>
        </div>
        <div v-else class="review-empty">
          <StarFilledIcon />
          <p>{{ isPublisher ? '本次互助已完成，你还没有评价参与同学。' : '发起人暂未填写评价。' }}</p>
        </div>
      </t-card>
    </template>
    <AppFeedbackDialog
      :visible="Boolean(pendingAction)"
      :title="pendingAction?.title || '操作确认'"
      :heading="pendingAction?.heading || ''"
      :message="pendingAction?.message || ''"
      :tone="pendingAction?.tone || 'success'"
      :confirm-text="pendingAction?.confirmText || '确认'"
      :confirm-theme="pendingAction?.confirmTheme || 'primary'"
      cancel-text="取消"
      :busy="busy"
      :error="pendingAction ? error : ''"
      @confirm="pendingAction && act(pendingAction.kind)"
      @cancel="dismissAction"
    />
  </AppFrame>
</template>

<style scoped>
.acceptance-loading {
  min-height: 360px;
  display: grid;
  place-items: center;
}

.detail-banner-space {
  width: 100%;
  height: 0;
  margin-top: -30px;
}

.detail-banner {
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
  flex-direction: row;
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

.banner-title-line .banner-labels {
  display: flex;
  align-items: center;
  flex: none;
  gap: 6px;
  white-space: nowrap;
}

.detail-banner h1 {
  min-width: 0;
  flex: 0 1 auto;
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

.detail-banner p {
  margin-top: 5px;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.banner-actions {
  width: 132px;
  display: flex;
  flex: 0 0 132px;
  flex-direction: column;
  align-items: stretch;
  justify-content: flex-start;
  gap: 8px;
}

.banner-actions :deep(.t-button) {
  width: 100%;
  margin: 0;
}

.detail-grid {
  margin-top: 18px;
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) minmax(310px, 0.7fr);
  align-items: start;
  gap: 18px;
}

.detail-main,
.detail-side {
  min-width: 0;
  display: grid;
  gap: 18px;
  align-content: start;
}

.detail-side {
  position: sticky;
  top: calc(var(--fixed-header-height, 140px) + 18px);
}

.detail-card {
  padding: 23px;
  border: 1px solid var(--app-border);
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 5px 20px rgba(16, 47, 87, 0.03);
}

.detail-card h2 {
  margin: 0 0 17px;
  color: #20364f;
  font-size: 18px;
  font-weight: 650;
}

.card-heading,
.side-heading {
  margin-bottom: 17px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card-heading h2,
.side-heading h2 {
  margin: 0;
}

.request-description {
  margin: 0;
  color: #45576d;
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.request-pictures {
  margin-top: 18px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.request-pictures a {
  aspect-ratio: 4 / 3;
  overflow: hidden;
  border-radius: 10px;
  background: #eef4fb;
}

.request-pictures img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
  transition: transform 0.2s ease;
}

.request-pictures a:hover img {
  transform: scale(1.04);
}

.request-descriptions {
  margin-top: 18px;
}

.request-card > :deep(.t-alert) {
  margin-bottom: 16px;
}

.step-progress {
  position: relative;
  margin: 22px 0 24px;
}

.step-line {
  position: absolute;
  top: 10px;
  right: 16.66%;
  left: 16.66%;
  height: 3px;
  overflow: hidden;
  border-radius: 999px;
  background: #e1e9f2;
}

.step-line > span {
  height: 100%;
  display: block;
  border-radius: inherit;
  background: var(--app-primary);
  transition: width 0.2s ease;
}

.step-nodes {
  position: relative;
  z-index: 1;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.step-item {
  display: grid;
  justify-items: center;
  gap: 7px;
  color: #8997a8;
  font-size: 10px;
  text-align: center;
}

.step-node {
  width: 22px;
  height: 22px;
  display: grid;
  place-items: center;
  border: 2px solid #d4dfec;
  border-radius: 50%;
  color: #fff;
  background: #fff;
  font-size: 13px;
}

.step-item.active:not(.done) .step-node {
  border-color: var(--app-primary);
  box-shadow: 0 0 0 4px rgba(0, 82, 217, 0.11);
}

.step-item.active:not(.done) .step-node::after {
  content: "";
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--app-primary);
}

.step-item.done .step-node {
  border-color: var(--app-primary);
  background: var(--app-primary);
}

.step-item.active {
  color: #244a7d;
  font-weight: 600;
}

.mutual-times {
  padding: 13px 14px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  border-radius: 11px;
  background: #f6f9fd;
}

.mutual-times > div {
  min-width: 0;
  display: grid;
  gap: 3px;
}

.mutual-times span {
  color: #8a97a8;
  font-size: 10px;
}

.mutual-times strong {
  color: #334a63;
  font-size: 12px;
  font-weight: 600;
}

.cancel-reason {
  margin-top: 13px;
  padding: 10px 12px;
  border-radius: 9px;
  color: #b42318;
  background: #fff3f1;
  font-size: 12px;
  line-height: 1.65;
}

.publisher-block {
  margin-top: 20px;
  padding-top: 18px;
  border-top: 1px solid var(--app-border);
}

.publisher-title {
  margin-bottom: 12px;
  color: #66768a;
  font-size: 11px;
  font-weight: 600;
}

.publisher-main {
  display: flex;
  align-items: center;
  gap: 11px;
}

.publisher-main strong {
  display: block;
  color: #283f59;
  font-size: 14px;
}

.publisher-main span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-top: 3px;
  color: #587496;
  font-size: 10px;
}

.publisher-main span svg {
  color: var(--app-primary);
}

.publisher-stats {
  margin: 14px 0;
  display: grid;
  grid-template-columns: 1fr 1fr;
  border: 1px solid var(--app-border);
  border-radius: 10px;
  background: #f8fbff;
}

.publisher-stats > div {
  padding: 10px 12px;
  display: grid;
  gap: 2px;
}

.publisher-stats > div + div {
  border-left: 1px solid var(--app-border);
}

.publisher-stats span {
  color: var(--app-text-secondary);
  font-size: 10px;
}

.publisher-stats strong {
  color: #174f99;
  font-size: 18px;
}

.review-card {
  margin-top: 18px;
}

.review-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.review-heading h2 {
  margin-bottom: 4px;
}

.review-heading p {
  color: var(--app-text-secondary);
  font-size: 11px;
}

.review-top {
  margin-top: 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.review-author {
  display: flex;
  align-items: center;
  gap: 10px;
}

.review-author strong {
  display: block;
  color: #263d57;
  font-size: 13px;
}

.review-author span {
  display: block;
  margin-top: 2px;
  color: #8996a7;
  font-size: 10px;
}

.review-score {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: none;
  color: #d7dfe8;
}

.review-score svg {
  width: 17px;
  height: 17px;
}

.review-score svg.active {
  color: #f5a524;
}

.review-score strong {
  margin-left: 6px;
  color: #d4820a;
  font-size: 13px;
}

.review-text {
  margin-top: 15px;
  color: #4f6074;
  font-size: 13px;
  line-height: 1.8;
  white-space: pre-wrap;
}

.review-pictures {
  margin-top: 14px;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.review-pictures a {
  aspect-ratio: 4 / 3;
  overflow: hidden;
  border-radius: 9px;
  background: #edf3fa;
}

.review-pictures img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
}

.review-loading,
.review-empty {
  padding: 26px 12px 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  color: #8795a6;
  font-size: 12px;
  text-align: center;
}

.review-empty {
  flex-direction: column;
}

.review-empty > svg {
  font-size: 30px;
  color: #c8d3e0;
}

@media (max-width: 700px) {
  .detail-banner {
    flex-wrap: wrap;
    gap: 12px;
  }

  .banner-actions {
    order: 2;
    width: 120px;
    margin-left: auto;
    flex-basis: 120px;
  }

  .banner-info {
    order: 3;
    flex: 1 0 100%;
  }
}

@media (max-width: 760px) {
  .detail-banner-space {
    margin-top: -20px;
  }

  .detail-banner {
    width: calc(100% - 28px);
  }
}

@media (max-width: 900px) {
  .detail-grid {
    grid-template-columns: 1fr;
  }

  .detail-side {
    position: static;
  }
}

@media (max-width: 520px) {
  .banner-title-line {
    flex-wrap: wrap;
    row-gap: 7px;
  }

  .detail-banner h1 {
    flex-basis: 100%;
  }

  .detail-card {
    padding: 18px;
  }

  .request-pictures {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .review-top {
    align-items: flex-start;
    flex-direction: column;
  }

  .review-pictures {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.detail-grid {
  gap: var(--app-section-gap);
}

.detail-main,
.detail-side {
  gap: var(--app-section-gap);
}

.detail-card {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.mutual-times {
  padding: 12px 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.publisher-stats {
  border: 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}
</style>
