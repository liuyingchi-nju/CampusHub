<script setup>
import { computed, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { demandApi } from '../api'
import { useAuthStore } from '../stores/auth'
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
    <div class="dw-hero"><h1>编辑请求</h1><p v-if="demand">{{ demand.title }}</p></div>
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
