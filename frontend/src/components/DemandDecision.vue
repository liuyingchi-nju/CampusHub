<script setup>
import { nextTick, ref, watch } from 'vue'

const props = defineProps({
  decision: { type: Object, default: null },
  busy: Boolean,
  error: { type: String, default: '' },
})
const emit = defineEmits(['dismiss', 'confirm'])
const dialog = ref(null)
const reason = ref('')
watch(() => props.decision, async (value) => {
  reason.value = ''
  await nextTick()
  if (value && !dialog.value.open) dialog.value.showModal()
  else if (!value && dialog.value.open) dialog.value.close()
})
</script>

<template>
  <dialog ref="dialog" class="dw-dialog" aria-label="确认操作"
    @cancel.prevent="!busy && emit('dismiss')">
    <form v-if="decision" @submit.prevent="emit('confirm', reason.trim())">
      <h2>{{ decision.label }}？</h2>
      <p>{{ decision.description }}</p>
      <div v-if="decision.kind === 'cancel'" class="dw-field">
        <label for="demand-cancel-reason">取消原因 <span class="dw-hint">选填</span></label>
        <textarea id="demand-cancel-reason" v-model="reason" maxlength="255" class="dw-control" />
      </div>
      <p v-if="error" role="alert" class="dw-error">{{ error }}</p>
      <div class="dw-actions">
        <button autofocus type="button" class="dw-btn" :disabled="busy" @click="emit('dismiss')">返回</button>
        <button type="submit" class="dw-btn dw-primary" :disabled="busy">
          {{ busy ? '正在处理…' : '确认' + decision.label }}
        </button>
      </div>
    </form>
  </dialog>
</template>
