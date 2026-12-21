<script setup>
import { computed, ref, watch } from 'vue'

import AppFeedbackDialog from './AppFeedbackDialog.vue'

const props = defineProps({
  decision: { type: Object, default: null },
  busy: Boolean,
  error: { type: String, default: '' },
})
const emit = defineEmits(['dismiss', 'confirm'])
const reason = ref('')
const reasonError = ref('')
const destructive = computed(() => ['cancel', 'remove'].includes(props.decision?.kind))
const reasonRequired = computed(() => props.decision?.kind === 'cancel' && Boolean(props.decision?.needsReason))
const confirmText = computed(() => {
  if (props.busy) return '正在处理…'
  return {
    cancel: '确认取消请求',
    remove: '确认删除草稿',
    accept: '确认参加互助',
    publish: '确认发布请求',
  }[props.decision?.kind] || `确认${props.decision?.label || '操作'}`
})

watch(() => props.decision, () => {
  reason.value = ''
  reasonError.value = ''
}, { immediate: true })

function dismiss() {
  if (!props.busy) emit('dismiss')
}

function confirm() {
  if (props.busy) return
  const value = reason.value.trim()
  if (reasonRequired.value && !value) {
    reasonError.value = '请填写取消原因'
    return
  }
  emit('confirm', value)
}
</script>

<template>
  <AppFeedbackDialog
    :visible="Boolean(decision)"
    :title="decision?.label || '操作确认'"
    :heading="destructive ? '请确认是否继续' : '请确认本次操作'"
    :message="decision?.description || ''"
    :tone="destructive ? 'danger' : 'success'"
    :confirm-text="confirmText"
    :confirm-theme="destructive ? 'danger' : 'primary'"
    cancel-text="取消"
    :busy="busy"
    :error="error"
    @confirm="confirm"
    @cancel="dismiss"
  >
    <div v-if="reasonRequired" class="reason-field">
      <div class="reason-label">
        <label for="demand-cancel-reason">取消原因</label>
        <span>必填</span>
      </div>
      <t-textarea
        id="demand-cancel-reason"
        v-model="reason"
        :maxlength="255"
        :autosize="{ minRows: 3, maxRows: 5 }"
        :status="reasonError ? 'error' : 'default'"
        :tips="reasonError || undefined"
        placeholder="请填写取消原因，便于参与互助的同学了解情况"
        @change="reasonError = ''"
      />
      <small>这个请求已有同学参加，请说明取消原因。</small>
    </div>
  </AppFeedbackDialog>
</template>

<style scoped>
.reason-field {
  display: grid;
  gap: 8px;
}

.reason-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.reason-label label {
  color: #344054;
  font-size: 13px;
  font-weight: 600;
}

.reason-label span {
  padding: 1px 7px;
  border-radius: 999px;
  color: #b42318;
  background: #fff1ef;
  font-size: 10px;
}

.reason-field :deep(.t-textarea__inner) {
  border-radius: 10px;
  background: #f9fbfd;
}

.reason-field small {
  color: #8b98a9;
  font-size: 11px;
  line-height: 1.5;
}
</style>
