<script setup>
import { computed, nextTick, onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { acceptanceApi, demandApi, STATUS, userApi } from '../api'
import { useAuthStore } from '../stores/auth'
import DemandWorkspace from './DemandWorkspace.vue'
import DemandDecision from './DemandDecision.vue'
import { acceptanceLabels, canEditDemand, demandLabels, demandStatus, formatTime, isPast } from './demandUi'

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
const owner = computed(() => demand.value && auth.isCurrentUser(demand.value.publisherId))
const activeDemand = computed(() => [demandStatus.OPEN, demandStatus.IN_PROGRESS].includes(demand.value?.status))
const remaining = computed(() => Math.max(0, (demand.value?.needPerson ?? 0) - (demand.value?.acceptedPerson ?? 0)))
const mayAccept = computed(() => !owner.value && demand.value?.status === demandStatus.OPEN && !relatedLoading.value
  && !relatedError.value && !ownAcceptance.value && remaining.value > 0 && !isPast(demand.value?.deadline))
const mayChat = computed(() => activeDemand.value && (owner.value || ownAcceptance.value?.status === STATUS.acceptance.IN_PROGRESS))

function mayPrivateChat(record) {
  return activeDemand.value && [STATUS.acceptance.PENDING, STATUS.acceptance.IN_PROGRESS].includes(record?.status)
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
    }).catch(() => { /* Demand data includes a publisher name as a fallback. */ })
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
  section.scrollIntoView({ block: 'start' })
  section.focus({ preventScroll: true })
}, { flush: 'post' })

function ask(kind) {
  const actions = {
    cancel: ['取消需求', '取消后将停止接单，待确认和进行中的接单也会被取消。'],
    accept: ['接取需求', '接取后会占用一个名额，请确认你有时间提供帮助。'],
  }
  const [label, description] = actions[kind]
  actionError.value = ''
  decision.value = { kind, label, description }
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
    notice.value = { cancel: '需求已取消。', accept: '接取成功，可在接单详情查看进度。', publish: '需求已发布。' }[kind]
    await load()
  } catch (failure) {
    actionError.value = failure.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <DemandWorkspace :section="owner ? 'manage' : ''">
    <RouterLink v-if="owner" class="dw-crumb" :to="{ name: 'myDemands' }">← 我的需求</RouterLink>
    <RouterLink v-else class="dw-crumb" :to="{ name: 'home' }">← 需求广场</RouterLink>
    <div class="dw-hero">
      <div v-if="demand" class="dw-row">
        <span class="dw-pill" :data-status="demand.status">{{ demandLabels[demand.status] }}</span>
        <span class="dw-muted">{{ demand.category }}</span>
      </div>
      <h1 :class="{ 'dw-detail-title': demand }">{{ demand?.title || '需求详情' }}</h1>
      <p v-if="demand">发布者 {{ demand.publisherName }} · 创建于 {{ formatTime(demand.createdAt) }}</p>
    </div>
    <div class="dw-stack">
      <p v-if="notice" class="dw-notice dw-success" role="status">{{ notice }}</p>
      <p v-if="actionError && !decision" class="dw-notice dw-error" role="alert">{{ actionError }}</p>
      <p v-if="loading" class="dw-card" role="status">正在加载需求…</p>
      <div v-else-if="error" class="dw-notice dw-error" role="alert">
        {{ error }} <button type="button" class="dw-btn" @click="load">重试</button>
      </div>
      <div v-else-if="demand" class="dw-layout">
        <div class="dw-stack">
          <article class="dw-card dw-stack">
            <h2>需求说明</h2>
            <p class="dw-description">{{ demand.content }}</p>
            <ul v-if="demand.picturesUrl?.length" class="dw-images">
              <li v-for="(url, index) in demand.picturesUrl" :key="index">
                <a :href="url" target="_blank" rel="noopener noreferrer" :aria-label="'在新标签打开附图 ' + (index + 1)">
                  <img :src="url" :alt="'需求附图 ' + (index + 1)" />
                </a>
              </li>
            </ul>
          </article>
          <section class="dw-card dw-stack" aria-labelledby="demand-arrangement">
            <h2 id="demand-arrangement">时间与地点</h2>
            <dl class="dw-meta">
              <div><dt>地点</dt><dd>{{ demand.location || '待定' }}</dd></div>
              <div><dt>学校 ID</dt><dd>{{ demand.schoolId }}</dd></div>
              <div><dt>需求进行时间</dt><dd>{{ formatTime(demand.scheduledTime) }}</dd></div>
              <div><dt>接单截止时间</dt><dd>{{ formatTime(demand.deadline) }}</dd></div>
            </dl>
          </section>
          <section v-if="owner && demand.status !== demandStatus.DRAFT" id="demand-acceptances"
            ref="recordsSection" class="dw-card dw-stack" tabindex="-1" aria-labelledby="acceptance-heading">
            <h2 id="acceptance-heading">接单记录</h2>
            <p v-if="relatedLoading" role="status">正在加载接单记录…</p>
            <div v-else-if="relatedError" class="dw-notice dw-error" role="alert">{{ relatedError }} <button type="button" class="dw-btn" @click="load">重试</button></div>
            <p v-else-if="!records.length" class="dw-muted">还没有接单记录。</p>
            <ul v-else class="dw-list">
              <li v-for="record in records" :key="record.id" class="dw-row dw-between">
                <div><strong>{{ record.acceptorName }}</strong> · {{ acceptanceLabels[record.status] }}
                  <p class="dw-hint">接单于 {{ formatTime(record.acceptedAt) }}</p></div>
                <div class="dw-actions">
                  <RouterLink class="dw-btn" :to="{ name: 'acceptanceDetail', params: { id: record.id } }">接单详情</RouterLink>
                  <button v-if="mayPrivateChat(record)" class="dw-btn" type="button" :disabled="busy" @click="act('private', record.acceptorId)">私聊</button>
                </div>
              </li>
            </ul>
          </section>
        </div>
        <aside class="dw-stack">
          <section class="dw-card dw-stack" aria-labelledby="progress-heading">
            <h2 id="progress-heading">接单进度</h2>
            <div class="dw-row dw-between"><strong>已接 {{ demand.acceptedPerson }} / {{ demand.needPerson }} 人</strong><span v-if="activeDemand" class="dw-hint">剩余 {{ remaining }} 人</span></div>
            <progress :value="demand.acceptedPerson" :max="demand.needPerson" aria-label="已接单人数比例" />
            <p v-if="demand.status === demandStatus.DRAFT" class="dw-hint">草稿仅你可见，发布后同学才可以接单。</p>
            <p v-else-if="!activeDemand" class="dw-hint">需求已结束，保留记录供查看。</p>
            <p v-else-if="isPast(demand.deadline)" class="dw-hint">已超过接单截止时间。</p>
            <p v-if="!owner && relatedLoading" class="dw-hint" role="status">正在查询你的接单状态…</p>
            <div v-if="!owner && relatedError" class="dw-notice dw-error" role="alert">{{ relatedError }} <button type="button" class="dw-btn" @click="load">重试</button></div>
            <p v-if="ownAcceptance" class="dw-hint">你的接单状态 · {{ acceptanceLabels[ownAcceptance.status] }}</p>
            <div class="dw-actions">
              <button v-if="mayAccept" class="dw-btn dw-primary" type="button" :disabled="busy" @click="ask('accept')">接取需求</button>
              <button v-if="owner && demand.status === demandStatus.DRAFT" class="dw-btn dw-primary" type="button" :disabled="busy || isPast(demand.deadline)" @click="act('publish')">发布需求</button>
              <span v-if="owner && demand.status === demandStatus.DRAFT && isPast(demand.deadline)" class="dw-hint">请先更新截止时间</span>
              <RouterLink v-if="owner && canEditDemand(demand)" class="dw-btn" :to="{ name: 'editDemand', params: { id: demand.id } }">编辑需求</RouterLink>
              <RouterLink v-if="ownAcceptance" class="dw-btn" :to="{ name: 'acceptanceDetail', params: { id: ownAcceptance.id } }">查看我的接单</RouterLink>
              <button v-if="mayChat" class="dw-btn" type="button" :disabled="busy" @click="act('group')">进入群聊</button>
              <button v-if="!owner && mayPrivateChat(ownAcceptance)" class="dw-btn" type="button" :disabled="busy" @click="act('private', demand.publisherId)">联系发布者</button>
              <button v-if="owner && activeDemand" class="dw-btn dw-danger" type="button" :disabled="busy" @click="ask('cancel')">取消需求</button>
            </div>
          </section>
          <section class="dw-card dw-stack" aria-labelledby="publisher-heading">
            <h2 id="publisher-heading">发布者</h2>
            <div class="dw-row">
              <img v-if="publisher?.avatarUrl" class="dw-avatar" :src="publisher.avatarUrl" alt="" />
              <span v-else class="dw-avatar" aria-hidden="true">{{ demand.publisherName?.slice(0, 1) || '校' }}</span>
              <RouterLink :to="owner ? { name: 'userProfile' } : { name: 'userInformation', params: { id: demand.publisherId } }">{{ demand.publisherName || '查看用户主页' }}</RouterLink>
            </div>
            <dl v-if="publisher" class="dw-meta">
              <div><dt>信用分</dt><dd>{{ publisher.creditScore ?? '暂无' }}</dd></div>
              <div><dt>平均评分</dt><dd>{{ publisher.ratingAvg ?? '暂无' }}</dd></div>
            </dl>
          </section>
        </aside>
      </div>
    </div>
    <DemandDecision :decision="decision" :busy="busy" :error="actionError" @dismiss="decision = null"
      @confirm="act(decision.kind, $event)" />
  </DemandWorkspace>
</template>

<style scoped>
.dw-detail-title { margin-top: 8px; }
progress { width: 100%; height: 9px; accent-color: #62055f; }
</style>
