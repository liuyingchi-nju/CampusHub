<script setup>
import {
  AlarmIcon,
  BrowseIcon,
  ChatIcon,
  CheckCircleIcon,
  EditIcon,
  LocationIcon,
  SendIcon,
  UserIcon,
  UsergroupIcon,
} from 'tdesign-icons-vue-next'
import { computed, nextTick, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { acceptanceApi, demandApi, STATUS, userApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { campusLabel } from '../utils/campus'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
import DemandDecision from './DemandDecision.vue'
import DemandWorkspace from './DemandWorkspace.vue'
import { acceptanceLabels, canEditDemand, demandLabels, demandStatus, formatTime, isPast, ownerDemandLabel } from './demandUi'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const demand = ref(null)
const publisher = ref(null)
const records = ref([])
const ownAcceptance = ref(null)
const loading = ref(true)
const relatedLoading = ref(false)
const busy = ref(false)
const error = ref('')
const relatedError = ref('')
const actionError = ref('')
const notice = ref('')
const decision = ref(null)
const recordsSection = ref(null)
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [() => demand.value?.id])

const owner = computed(() => demand.value && auth.isCurrentUser(demand.value.publisherId))
const activeDemand = computed(() => [demandStatus.OPEN, demandStatus.IN_PROGRESS].includes(demand.value?.status))
const remaining = computed(() => Math.max(0, (demand.value?.needPerson ?? 0) - (demand.value?.acceptedPerson ?? 0)))
const progressPercent = computed(() => demand.value?.needPerson
  ? Math.min(100, Math.round((demand.value.acceptedPerson || 0) / demand.value.needPerson * 100))
  : 0)
const mayAccept = computed(() => !owner.value && [demandStatus.OPEN, demandStatus.IN_PROGRESS].includes(demand.value?.status) && !relatedLoading.value
  && !relatedError.value && !ownAcceptance.value && remaining.value > 0 && !isPast(demand.value?.deadline))
const mayChat = computed(() => activeDemand.value
  && (demand.value?.needPerson || 0) > 1
  && (demand.value?.acceptedPerson || 0) > 0
  && (owner.value || ownAcceptance.value?.status === STATUS.acceptance.IN_PROGRESS))
const headerChat = computed(() => {
  if ((demand.value?.needPerson || 0) > 1) {
    return mayChat.value ? { label: '进入群聊', kind: 'group', target: undefined } : null
  }
  if (owner.value) {
    const record = records.value.find((item) => mayPrivateChat(item))
    return record ? { label: '进入对话', kind: 'private', target: record.acceptorId } : null
  }
  if (ownAcceptance.value && mayPrivateChat(ownAcceptance.value)) {
    return { label: '进入对话', kind: 'private', target: demand.value?.publisherId }
  }
  return null
})
const statusThemes = ['default', 'success', 'primary', 'success', 'default', 'default']
const recordThemes = ['warning', 'primary', 'success', 'default', 'default']

function mayPrivateChat(record) {
  return activeDemand.value
    && (demand.value?.needPerson || 0) <= 1
    && [STATUS.acceptance.PENDING, STATUS.acceptance.IN_PROGRESS].includes(record?.status)
}

async function findAcceptance(id, config) {
  const size = 50
  for (let page = 0; ; page += 1) {
    const result = await acceptanceApi.mine({ page, size }, config)
    const match = result.content.find((record) => String(record.demandId) === String(id))
    if (match || result.last || page + 1 >= result.totalPages) return match || null
  }
}

let controller
onScopeDispose(() => controller?.abort())
async function load() {
  controller?.abort()
  controller = new AbortController()
  const { signal } = controller
  const config = { signal }
  loading.value = true
  relatedLoading.value = false
  error.value = ''
  relatedError.value = ''
  demand.value = null
  publisher.value = null
  records.value = []
  ownAcceptance.value = null
  try {
    const result = await demandApi.get(route.params.id, config)
    if (signal.aborted) return
    demand.value = result
    relatedLoading.value = true
    loading.value = false
    userApi.get(result.publisherId, config).then((user) => {
      if (!signal.aborted) publisher.value = user
    }).catch(() => {})
    if (auth.isCurrentUser(result.publisherId)) {
      if (result.status !== demandStatus.DRAFT) records.value = await demandApi.listAcceptances(result.id, config)
    } else {
      const record = await findAcceptance(result.id, config)
      if (!signal.aborted) ownAcceptance.value = record
    }
  } catch (failure) {
    if (signal.aborted) return
    if (demand.value) relatedError.value = failure.message
    else error.value = failure.message
  } finally {
    if (!signal.aborted) {
      loading.value = false
      relatedLoading.value = false
    }
  }
}

watch(() => route.params.id, () => {
  notice.value = window.history.state?.demandNotice || ''
  actionError.value = ''
  decision.value = null
  if (route.params.id) load()
}, { immediate: true })

watch([() => route.hash, recordsSection], async ([hash, section]) => {
  if (hash !== '#demand-acceptances' || !section) return
  await nextTick()
  section.scrollIntoView({ block: 'start', behavior: 'smooth' })
  section.focus({ preventScroll: true })
}, { flush: 'post' })

function ask(kind) {
  const hasAccepted = kind === 'cancel' && (
    (demand.value?.acceptedPerson || 0) > 0
    || demand.value?.status === demandStatus.IN_PROGRESS
    || records.value.length > 0
  )
  const actions = {
    cancel: [
      '取消请求',
      hasAccepted
        ? '取消后将停止征集，待确认和进行中的互助也会一并取消。'
        : '取消后这个请求将不再展示，其他同学也无法继续参加。',
    ],
    accept: ['参加互助', '参加后会占用一个参与名额，请确认你有时间提供帮助。'],
  }
  const [label, description] = actions[kind]
  actionError.value = ''
  decision.value = { kind, label, description, needsReason: hasAccepted }
}

async function act(kind, reasonOrUserId) {
  if (busy.value || !demand.value) return
  const id = demand.value.id
  busy.value = true
  actionError.value = ''
  notice.value = ''
  try {
    if (kind === 'group' || kind === 'private') {
      const chat = kind === 'group'
        ? await demandApi.getGroupConversation(id)
        : await demandApi.createPrivateConversation(id, reasonOrUserId)
      await router.push({ name: 'myConversations', params: { conversationId: chat.id } })
      return
    }
    if (kind === 'cancel') await demandApi.cancel(id, reasonOrUserId)
    else if (kind === 'accept') await demandApi.accept(id)
    else await demandApi.publish(id)
    decision.value = null
    if (String(id) !== String(route.params.id)) return
    notice.value = { cancel: '请求已取消。', accept: '已参加互助，可在互助详情查看进度。', publish: '请求已发布。' }[kind]
    await load()
  } catch (failure) {
    actionError.value = failure.message
  } finally {
    busy.value = false
  }
}

function contextualHint() {
  if (!demand.value) return ''
  if (demand.value.status === demandStatus.DRAFT) return '草稿仅你可见，发布后同学才可以参加。'
  if (!activeDemand.value) return '这个请求已结束，当前内容仅作历史记录查看。'
  if (isPast(demand.value.deadline)) return '已超过报名截止时间，无法继续参加。'
  if (remaining.value === 0) return '需要人数已满，请等待双方确认与完成。'
  return `当前还缺 ${remaining.value} 位同学，确认约定后即可开始互助。`
}
</script>

<template>
  <DemandWorkspace :section="owner ? 'manage' : ''">
    <div v-if="loading" class="detail-skeleton">
      <t-skeleton animation="gradient" :row-col="[[{ width: '100%', height: '180px' }], [{ width: '100%', height: '220px', marginTop: '18px' }]]" />
    </div>

    <t-card v-else-if="error" :bordered="false" class="error-state">
      <t-empty :description="error"><template #action><t-button @click="load">重新加载</t-button></template></t-empty>
    </t-card>

    <template v-else-if="demand">
      <div class="detail-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="detail-banner" aria-label="请求标题与操作">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1 :title="demand.title || '未命名草稿'">{{ demand.title || '未命名草稿' }}</h1>
            <div class="banner-labels">
              <t-tag v-if="demand.category" variant="outline">{{ demand.category }}</t-tag>
              <t-tag :theme="owner && demand.status === demandStatus.OPEN && (demand.acceptedPerson || 0) > 0 ? 'primary' : statusThemes[demand.status] || 'default'" variant="light" size="large">{{ owner ? ownerDemandLabel(demand) : demandLabels[demand.status] }}</t-tag>
            </div>
          </div>
          <p>发起人 {{ demand.publisherName }} · 创建于 {{ formatTime(demand.createdAt) }}</p>
        </div>
        <div class="banner-actions">
          <t-button v-if="headerChat" size="large" variant="outline" :loading="busy" @click="act(headerChat.kind, headerChat.target)">
            <UsergroupIcon v-if="headerChat.kind === 'group'" />
            <ChatIcon v-else />
            {{ headerChat.label }}
          </t-button>
          <t-button v-if="mayAccept" size="large" theme="primary" :loading="busy" @click="ask('accept')"><SendIcon /> 参加互助</t-button>
          <t-button v-if="owner && demand.status === demandStatus.DRAFT" size="large" theme="primary" :loading="busy" :disabled="isPast(demand.deadline)" @click="act('publish')"><SendIcon /> 立即发布</t-button>
          <t-button v-if="owner && canEditDemand(demand)" size="large" variant="outline" @click="router.push({ name: 'editDemand', params: { id: demand.id } })"><EditIcon /> 编辑请求</t-button>
          <t-button v-if="ownAcceptance" size="large" variant="outline" @click="router.push({ name: 'acceptanceDetail', params: { id: ownAcceptance.id } })"><BrowseIcon /> 查看我的互助</t-button>
          <t-button v-if="owner && activeDemand" size="large" theme="danger" :loading="busy" @click="ask('cancel')">取消请求</t-button>
        </div>
      </section>
      </div>

      <t-alert v-if="notice" theme="success" :message="notice" show-icon />
      <t-alert v-if="actionError && !decision" theme="error" :message="actionError" show-icon />

      <t-alert v-if="owner && demand.status === demandStatus.DRAFT && isPast(demand.deadline)" theme="warning" message="截止时间已经过去，请先编辑截止时间再发布。" show-icon />

      <div class="detail-layout">
        <div class="detail-main">
          <t-card class="detail-card description-card" :bordered="false">
            <div class="card-title"><span>请求说明</span></div>
            <p class="description">{{ demand.content || '尚未填写请求说明。' }}</p>
            <div v-if="demand.picturesUrl?.length" class="picture-grid">
              <a v-for="(url, index) in demand.picturesUrl" :key="index" :href="url" target="_blank" rel="noopener noreferrer" :aria-label="`查看附图 ${index + 1}`">
                <img :src="url" :alt="`请求附图 ${index + 1}`" />
              </a>
            </div>
          </t-card>

          <t-card class="detail-card" :bordered="false">
            <div class="card-title"><span>时间与地点</span><small>互助发生的时间安排</small></div>
            <t-descriptions :column="2" bordered>
              <t-descriptions-item label="地点"><span class="description-value"><LocationIcon /> {{ demand.location || '待协商' }}</span></t-descriptions-item>
              <t-descriptions-item label="需要人数">{{ demand.needPerson }} 人</t-descriptions-item>
              <t-descriptions-item label="开始时间"><span class="description-value"><AlarmIcon /> {{ formatTime(demand.scheduledTime, '待协商') }}</span></t-descriptions-item>
              <t-descriptions-item label="报名截止"><span class="description-value"><AlarmIcon /> {{ formatTime(demand.deadline) }}</span></t-descriptions-item>
              <t-descriptions-item label="校区">{{ campusLabel(demand.schoolId) }}</t-descriptions-item>
            </t-descriptions>
          </t-card>

          <t-card v-if="owner && demand.status !== demandStatus.DRAFT" id="demand-acceptances" ref="recordsSection" class="detail-card records-card" :bordered="false" tabindex="-1" :style="{ scrollMarginTop: `${bannerHeight + 24}px` }">
            <div class="card-title"><span>互助记录</span><small>{{ records.length }} 位同学参加</small></div>
            <t-alert v-if="relatedError" theme="error" :message="relatedError" show-icon />
            <div v-else-if="relatedLoading" class="loading-inline"><t-loading size="small" text="正在加载互助记录…" /></div>
            <t-empty v-else-if="!records.length" description="还没有同学参加这个请求" />
            <div v-else class="record-list">
              <div v-for="record in records" :key="record.id" class="record-item">
                <t-avatar size="40px">{{ record.acceptorName?.charAt(0) || '同' }}</t-avatar>
                <div class="record-copy"><div><strong>{{ record.acceptorName }}</strong><t-tag :theme="recordThemes[record.status] || 'default'" variant="light" size="small">{{ acceptanceLabels[record.status] }}</t-tag></div><p>参与于 {{ formatTime(record.acceptedAt) }}</p></div>
                <t-button size="small" variant="outline" @click="router.push({ name: 'acceptanceDetail', params: { id: record.id } })">互助详情</t-button>
              </div>
            </div>
          </t-card>
        </div>

        <aside class="detail-side">
          <t-card class="detail-card progress-card" :bordered="false">
            <div class="card-title"><span>互助进度</span><small>{{ progressPercent }}%</small></div>
            <div class="progress-numbers"><strong>{{ demand.acceptedPerson }}<small> / {{ demand.needPerson }} 人已接</small></strong><span v-if="activeDemand">剩余 {{ remaining }} 人</span></div>
            <t-progress :percentage="progressPercent" :label="false" :show-label="false" size="medium" />
            <p class="context-hint">{{ contextualHint() }}</p>
            <t-alert v-if="!owner && relatedError" theme="error" :message="relatedError" show-icon />
            <div v-if="!owner && relatedLoading" class="loading-inline"><t-loading size="small" text="正在查询你的互助状态…" /></div>
            <div v-if="ownAcceptance" class="my-status"><span>我的互助状态</span><t-tag :theme="recordThemes[ownAcceptance.status] || 'default'" variant="light">{{ acceptanceLabels[ownAcceptance.status] }}</t-tag></div>
            <div v-if="isPast(demand.deadline) && demand.status === demandStatus.OPEN" class="side-actions">
              <t-button block disabled>已超过报名截止时间</t-button>
            </div>
          </t-card>

          <t-card class="detail-card publisher-card" :bordered="false">
            <div class="card-title"><span>发起人</span><small>校园身份与信用</small></div>
            <div class="publisher-main">
              <t-avatar size="52px">{{ demand.publisherName?.charAt(0) || '校' }}</t-avatar>
              <div><strong>{{ demand.publisherName || '校园用户' }}</strong><span><CheckCircleIcon /> 校园身份已验证</span></div>
            </div>
            <div class="publisher-stats">
              <div><span>信用积分</span><strong>{{ publisher?.creditScore ?? '—' }}</strong></div>
              <div><span>平均评分</span><strong>{{ publisher?.ratingAvg ?? '—' }}</strong></div>
            </div>
            <t-button block variant="outline" @click="router.push(owner ? { name: 'userProfile' } : { name: 'userInformation', params: { id: demand.publisherId } })"><UserIcon /> 查看主页</t-button>
          </t-card>
        </aside>
      </div>
    </template>

    <DemandDecision :decision="decision" :busy="busy" :error="actionError" @dismiss="decision = null" @confirm="act(decision.kind, $event)" />
  </DemandWorkspace>
</template>

<style scoped>
.back-link{margin-bottom:16px;display:inline-flex;align-items:center;gap:6px;color:var(--app-primary);font-size:13px;font-weight:500}.detail-skeleton{padding:24px;border:1px solid var(--app-border);border-radius:18px;background:white}.error-state{padding:42px;border:1px solid var(--app-border);border-radius:16px}.detail-banner{margin:12px 0 18px;padding:26px 28px;display:flex;align-items:flex-end;justify-content:space-between;gap:24px;border:1px solid #d9e6f7;border-radius:18px;background:radial-gradient(circle at 92% 0,rgba(0,82,217,.09),transparent 260px),white}.banner-main{min-width:0}.banner-labels{display:flex;gap:8px}.detail-banner h1{max-width:780px;margin:13px 0 8px;color:#172b45;font-size:clamp(25px,3vw,34px);font-weight:700;line-height:1.35;letter-spacing:-.03em}.detail-banner p{color:var(--app-text-secondary);font-size:12px}.banner-actions{display:flex;align-items:center;flex-wrap:wrap;justify-content:flex-end;gap:8px;flex-shrink:0}.detail-layout{margin-top:4px;display:grid;grid-template-columns:minmax(0,1.45fr) minmax(290px,.75fr);align-items:start;gap:20px}.detail-main,.detail-side{min-width:0;display:grid;gap:18px}.detail-card{padding:24px;border:1px solid var(--app-border);border-radius:16px;box-shadow:0 5px 20px rgba(16,47,87,.03)}.card-title{padding-bottom:14px;display:flex;align-items:baseline;justify-content:space-between;gap:12px;border-bottom:1px solid var(--app-border)}.card-title span{color:#20364f;font-size:18px;font-weight:650}.card-title small{color:#8c98a8;font-size:10px}.description{margin-top:18px;color:#45576d;font-size:14px;line-height:1.9;white-space:pre-wrap;overflow-wrap:anywhere}.picture-grid{margin-top:20px;display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px}.picture-grid a{aspect-ratio:4/3;overflow:hidden;border-radius:10px;background:#eef4fb}.picture-grid img{width:100%;height:100%;display:block;object-fit:cover;transition:transform .2s ease}.picture-grid a:hover img{transform:scale(1.04)}.detail-card :deep(.t-descriptions){margin-top:17px}.description-value{display:inline-flex;align-items:center;gap:5px}.records-card:focus{outline:none}.record-list{margin-top:8px}.record-item{padding:15px 0;display:grid;grid-template-columns:40px minmax(0,1fr) auto auto;align-items:center;gap:11px;border-bottom:1px solid var(--app-border)}.record-item:last-child{border-bottom:0}.record-copy{min-width:0}.record-copy>div{display:flex;align-items:center;gap:8px}.record-copy strong{color:#2e435c;font-size:13px}.record-copy p{margin-top:3px;color:var(--app-text-secondary);font-size:10px}.loading-inline{padding:24px;display:grid;place-items:center}.progress-card{background:linear-gradient(160deg,#fff,#f5f9ff)}.progress-numbers{margin-top:20px;display:flex;align-items:flex-end;justify-content:space-between;gap:12px}.progress-numbers strong{color:#124b9d;font-size:30px;line-height:1}.progress-numbers strong small{color:#59718d;font-size:12px;font-weight:500}.progress-numbers>span{padding:4px 8px;border-radius:999px;color:var(--app-primary);background:var(--app-primary-soft);font-size:10px}.progress-card :deep(.t-progress){margin-top:15px}.context-hint{margin:16px 0;padding:11px 12px;border-radius:9px;color:#60748a;background:#f1f6fc;font-size:11px;line-height:1.65}.my-status{margin:12px 0;padding:10px 12px;display:flex;align-items:center;justify-content:space-between;border:1px solid var(--app-border);border-radius:9px;background:white;font-size:11px;color:var(--app-text-secondary)}.side-actions{margin-top:13px;display:grid;gap:8px}.publisher-main{padding:20px 0 16px;display:flex;align-items:center;gap:12px}.publisher-main strong{display:block;color:#283f59;font-size:15px}.publisher-main span{display:inline-flex;align-items:center;gap:4px;margin-top:3px;color:#587496;font-size:10px}.publisher-main span svg{color:var(--app-primary)}.publisher-stats{margin:0 0 17px;display:grid;grid-template-columns:1fr 1fr;border:1px solid var(--app-border);border-radius:11px;background:#f8fbff}.publisher-stats>div{padding:13px;display:grid;gap:3px}.publisher-stats>div+div{border-left:1px solid var(--app-border)}.publisher-stats span{color:var(--app-text-secondary);font-size:10px}.publisher-stats strong{color:#174f99;font-size:20px}@media(max-width:880px){.detail-layout{grid-template-columns:1fr}.detail-side{grid-template-columns:1fr 1fr;align-items:start}.detail-banner{align-items:flex-start;flex-direction:column}.banner-actions{justify-content:flex-start}}@media(max-width:650px){.detail-side{grid-template-columns:1fr}.detail-card{padding:18px}.detail-banner{padding:20px}.picture-grid{grid-template-columns:repeat(2,1fr)}.record-item{grid-template-columns:40px minmax(0,1fr)}.record-item>.t-button{grid-column:2;justify-self:start}}
button.back-link{padding:0;border:0;background:transparent;cursor:pointer}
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
  justify-content: start;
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
  max-width: none;
  margin: 0;
  overflow: hidden;
  font-size: clamp(21px, 2.2vw, 29px);
  line-height: 1.35;
  letter-spacing: -0.02em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-banner p {
  margin-top: 5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-layout {
  margin-top: 18px;
}

.detail-banner-space ~ .t-alert {
  margin-bottom: 14px;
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

.records-card {
  scroll-margin-top: 160px;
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

@media (max-width: 560px) {
  .banner-title-line {
    flex-wrap: wrap;
    row-gap: 7px;
  }

  .detail-banner h1 {
    flex-basis: 100%;
  }
}

.detail-layout {
  gap: var(--app-section-gap);
}

.detail-main,
.detail-side {
  gap: var(--app-section-gap);
}

.detail-skeleton,
.error-state {
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: var(--app-card-shadow);
}

.error-state {
  padding: 0;
}

.detail-card {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.card-title {
  padding-bottom: 16px;
  border-bottom-color: var(--app-border);
}

.detail-card :deep(.t-descriptions) {
  margin-top: 20px;
}

.publisher-stats {
  border: 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}
</style>
