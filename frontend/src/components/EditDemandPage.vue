<script setup>
import { computed, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { demandApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
import AppFeedbackDialog from './AppFeedbackDialog.vue'
import DemandForm from './DemandForm.vue'
import DemandWorkspace from './DemandWorkspace.vue'
import { canEditDemand, demandStatus } from './demandUi'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const demand = ref(null)
const loading = ref(true)
const busy = ref(false)
const dirty = ref(false)
const error = ref('')
const notice = ref('')
const leaveVisible = ref(false)
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [() => demand.value?.id])
let pendingRoute = null
const editable = computed(() => demand.value && auth.isCurrentUser(demand.value.publisherId) && canEditDemand(demand.value))

function requestLeave(to) {
  pendingRoute = to
  leaveVisible.value = true
  return false
}

function cancelLeave() {
  pendingRoute = null
  leaveVisible.value = false
}

async function confirmLeave() {
  if (!pendingRoute) return
  const target = pendingRoute
  pendingRoute = null
  leaveVisible.value = false
  dirty.value = false
  await router.push(target)
}

onBeforeRouteLeave((to) => (!dirty.value ? true : requestLeave(to)))
onBeforeRouteUpdate((to, from) => (to.params.id === from.params.id || !dirty.value ? true : requestLeave(to)))

let request = 0
async function load() {
  const current = ++request
  loading.value = true
  demand.value = null
  error.value = ''
  notice.value = ''
  dirty.value = false
  try {
    const result = await demandApi.get(route.params.id)
    if (current === request) demand.value = result
  } catch (failure) {
    if (current === request) error.value = failure.message
  } finally {
    if (current === request) loading.value = false
  }
}
watch(() => route.params.id, load, { immediate: true })

async function save(payload, intent) {
  if (busy.value || !editable.value) return
  const id = demand.value.id
  busy.value = true
  error.value = ''
  notice.value = ''
  let saved = false
  try {
    await demandApi.update(id, payload)
    saved = true
    dirty.value = false
    if (intent === 'publish') await demandApi.publish(id)
    await router.push({ name: 'demandDetail', params: { id }, state: {
      demandNotice: intent === 'publish' ? '修改已保存，请求已发布。' : '修改已保存。',
    } })
  } catch (failure) {
    if (saved) notice.value = '修改已保存，可以再次尝试发布。'
    error.value = failure.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <DemandWorkspace section="manage">
    <div class="edit-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="edit-banner" aria-label="编辑请求标题">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1>编辑请求</h1>
          </div>
          <p>{{ loading ? '正在加载请求…' : demand?.title || '未命名草稿' }}</p>
        </div>
      </section>
    </div>
    <div class="dw-stack">
      <p v-if="loading" class="dw-card" role="status">正在加载请求…</p>
      <p v-if="notice" class="dw-notice dw-success" role="status">{{ notice }}</p>
      <div v-if="error" class="dw-notice dw-error" role="alert">
        {{ error }} <button v-if="!demand && !loading" class="dw-btn" type="button" @click="load">重试</button>
      </div>
      <template v-if="demand">
        <p v-if="!editable" class="dw-notice" role="status">
          {{ !auth.isCurrentUser(demand.publisherId) ? '只有发起人可以编辑这个请求。' : '当前状态或互助记录限制了编辑，以下内容仅供查看。' }}
        </p>
        <DemandForm :initial="demand" :mode="demand.status === demandStatus.DRAFT ? 'draft' : 'edit'"
          :readonly="!editable" :busy="busy" @dirty="dirty = true" @save="save" />
      </template>
    </div>
    <AppFeedbackDialog
      :visible="leaveVisible"
      title="离开页面"
      heading="放弃未保存的修改？"
      message="离开后，尚未保存的修改将丢失。"
      tone="danger"
      confirm-text="确认离开"
      confirm-theme="danger"
      cancel-text="继续编辑"
      @confirm="confirmLeave"
      @cancel="cancelLeave"
    />
  </DemandWorkspace>
</template>

<style scoped>
.edit-banner-space {
  width: 100%;
  height: 0;
  margin-top: -30px;
}

.edit-banner {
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

.edit-banner h1 {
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

.edit-banner p {
  margin-top: 5px;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dw-stack {
  display: grid;
  gap: 18px;
}

.dw-card,
.dw-notice {
  margin: 0;
  padding: 16px 20px;
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius);
  background: white;
  box-shadow: var(--app-card-shadow);
}

.dw-notice {
  color: #526174;
  background: #f8fbff;
  box-shadow: none;
}

.dw-success {
  border-color: #bce5d2;
  color: #146c43;
  background: #effaf4;
}

.dw-error {
  border-color: #f0cbc6;
  color: #b42318;
  background: #fff5f3;
}

.dw-btn {
  margin-left: 8px;
  padding: 4px 10px;
  border-radius: 7px;
  color: var(--app-primary);
  background: var(--app-primary-soft);
  cursor: pointer;
}

@media (max-width: 760px) {
  .edit-banner-space {
    margin-top: -20px;
  }

  .edit-banner {
    width: calc(100% - 28px);
  }
}
</style>
