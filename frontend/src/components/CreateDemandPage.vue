<script setup>
import { ref } from 'vue'
import { onBeforeRouteLeave, useRouter } from 'vue-router'
import { demandApi } from '../api'
import { useAuthStore } from '../stores/auth'
import DemandWorkspace from './DemandWorkspace.vue'
import DemandForm from './DemandForm.vue'

const router = useRouter()
const auth = useAuthStore()
const busy = ref(false)
const dirty = ref(false)
const error = ref('')
onBeforeRouteLeave(() => !dirty.value || window.confirm('要离开吗？尚未保存的填写内容将丢失。'))

async function save(payload, intent) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    const demand = await demandApi.create({ ...payload, publishImmediately: intent === 'publish' })
    dirty.value = false
    await router.push({
      name: 'demandDetail', params: { id: demand.id },
      state: { demandNotice: intent === 'publish' ? '需求已发布。' : '草稿已保存，仅你可见。' },
    })
  } catch (failure) {
    error.value = failure.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <DemandWorkspace>
    <RouterLink class="dw-crumb" :to="{ name: 'myDemands' }">← 我的需求</RouterLink>
    <div class="dw-hero"><h1>发布需求</h1><p>写清你需要的帮助，方便同学判断是否可以接单。</p></div>
    <div class="dw-stack">
      <p v-if="error" role="alert" class="dw-notice dw-error">{{ error }}</p>
      <DemandForm mode="create" :initial="{ schoolId: auth.user?.schoolId }" :busy="busy"
        @dirty="dirty = true" @save="save" />
    </div>
  </DemandWorkspace>
</template>
