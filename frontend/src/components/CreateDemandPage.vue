<script setup>
import { ref } from 'vue'
import { onBeforeRouteLeave, useRouter } from 'vue-router'

import { demandApi } from '../api'
import { useAuthStore } from '../stores/auth'
import { useFixedElementHeight } from '../utils/useFixedElementHeight'
import AppFeedbackDialog from './AppFeedbackDialog.vue'
import DemandForm from './DemandForm.vue'
import DemandWorkspace from './DemandWorkspace.vue'

const router = useRouter()
const auth = useAuthStore()
const busy = ref(false)
const dirty = ref(false)
const error = ref('')
const bannerRef = ref(null)
const bannerHeight = useFixedElementHeight(bannerRef, [])
const leaveVisible = ref(false)
const formRef = ref(null)
let pendingRoute = null
let leavingWithDraft = false

onBeforeRouteLeave((to) => {
  if (!dirty.value) return true
  pendingRoute = to
  leaveVisible.value = true
  return false
})

function cancelLeave() {
  pendingRoute = null
  leavingWithDraft = false
  leaveVisible.value = false
}

async function confirmLeave() {
  if (!pendingRoute) return
  const target = pendingRoute
  pendingRoute = null
  leavingWithDraft = false
  leaveVisible.value = false
  dirty.value = false
  await router.push(target)
}

async function saveDraftBeforeLeave() {
  if (busy.value) return
  leavingWithDraft = true
  const submitted = await formRef.value?.submit('draft')
  if (!submitted) {
    leavingWithDraft = false
    pendingRoute = null
    leaveVisible.value = false
  }
}

async function save(payload, intent) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  const navigateAfterDraft = leavingWithDraft && intent === 'draft'
  try {
    const demand = await demandApi.create({ ...payload, publishImmediately: intent === 'publish' })
    dirty.value = false
    leavingWithDraft = false
    if (navigateAfterDraft && pendingRoute) {
      const target = pendingRoute
      pendingRoute = null
      leaveVisible.value = false
      await router.push(target)
    } else {
      await router.push({
        name: 'demandDetail',
        params: { id: demand.id },
        state: { demandNotice: intent === 'publish' ? '请求已发布。' : '草稿已保存，仅你可见。' },
      })
    }
  } catch (failure) {
    leavingWithDraft = false
    pendingRoute = null
    leaveVisible.value = false
    error.value = failure.message || '暂时无法提交，请稍后重试。'
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <DemandWorkspace>
    <div class="create-banner-space" :style="{ height: `${bannerHeight}px` }">
      <section ref="bannerRef" class="create-banner" aria-label="发布请求标题">
        <div class="banner-info">
          <div class="banner-title-line">
            <h1>发布请求</h1>
          </div>
          <p>填写需求信息，发布后其他同学即可查看。</p>
        </div>
      </section>
    </div>

    <t-alert v-if="error" theme="error" :message="error" show-icon closable class="submit-error" />
    <DemandForm
      ref="formRef"
      mode="create"
      :initial="{ schoolId: auth.user?.schoolId }"
      :busy="busy"
      @dirty="dirty = true"
      @save="save"
    />
    <AppFeedbackDialog
      :visible="leaveVisible"
      title="离开发布页面"
      heading="要先将内容保存到草稿箱吗？"
      message="保存后可以在“我的请求”中继续编辑，也可以直接放弃当前内容并离开。"
      tone="success"
      confirm-text="保存到草稿箱"
      alternate-text="直接离开"
      alternate-theme="danger"
      cancel-text="继续编辑"
      :busy="busy"
      @confirm="saveDraftBeforeLeave"
      @alternate="confirmLeave"
      @cancel="cancelLeave"
    />
  </DemandWorkspace>
</template>

<style scoped>
.create-banner-space {
  width: 100%;
  height: 0;
  margin-top: -30px;
}

.create-banner {
  position: fixed;
  top: var(--app-business-header-height);
  left: 50%;
  z-index: 90;
  width: min(calc(100% - 40px), 1160px);
  min-width: 0;
  margin: 0;
  padding: 24px 0 20px;
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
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

.create-banner h1 {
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

.create-banner p {
  margin-top: 5px;
  overflow: hidden;
  color: var(--app-text-secondary);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.submit-error {
  margin-bottom: 16px;
}

@media (max-width: 760px) {
  .create-banner-space {
    margin-top: -20px;
  }

  .create-banner {
    width: calc(100% - 28px);
  }
}
</style>
