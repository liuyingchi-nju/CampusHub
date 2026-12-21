<script setup>
import { CheckCircleIcon, ErrorCircleFilledIcon } from 'tdesign-icons-vue-next'
import { computed } from 'vue'

const props = defineProps({
  visible: Boolean,
  title: { type: String, default: '操作提示' },
  heading: { type: String, required: true },
  message: { type: String, default: '' },
  tone: { type: String, default: 'success' },
  confirmText: { type: String, default: '确认' },
  confirmTheme: { type: String, default: 'primary' },
  alternateText: { type: String, default: '' },
  alternateTheme: { type: String, default: 'default' },
  cancelText: { type: String, default: '取消' },
  showCancel: { type: Boolean, default: true },
  busy: Boolean,
  error: { type: String, default: '' },
})

const emit = defineEmits(['confirm', 'alternate', 'cancel'])
const danger = computed(() => props.tone === 'danger')
</script>

<template>
  <t-dialog
    :visible="visible"
    :header="title"
    placement="center"
    dialog-class-name="app-feedback-modal"
    width="440px"
    :footer="false"
    :close-btn="false"
    :close-on-overlay-click="false"
    :close-on-esc-keydown="false"
  >
    <div :class="['feedback-dialog', { danger }]">
      <span class="feedback-icon">
        <component :is="danger ? ErrorCircleFilledIcon : CheckCircleIcon" />
      </span>
      <div class="feedback-copy">
        <h3>{{ heading }}</h3>
        <p v-if="message">{{ message }}</p>
      </div>
      <div v-if="$slots.default || error" class="feedback-extra">
        <slot />
        <t-alert v-if="error" theme="error" :message="error" show-icon />
      </div>
      <div class="feedback-actions">
        <t-button size="large" :theme="confirmTheme" block :loading="busy" @click="emit('confirm')">
          {{ confirmText }}
        </t-button>
        <t-button
          v-if="alternateText"
          size="large"
          variant="outline"
          :theme="alternateTheme"
          block
          :disabled="busy"
          @click="emit('alternate')"
        >
          {{ alternateText }}
        </t-button>
        <t-button v-if="showCancel" size="large" variant="outline" block :disabled="busy" @click="emit('cancel')">
          {{ cancelText }}
        </t-button>
      </div>
    </div>
  </t-dialog>
</template>

<style scoped>
.feedback-dialog {
  display: grid;
  grid-template-columns: 46px minmax(0, 1fr);
  align-items: center;
  gap: 0 14px;
  text-align: left;
}

.feedback-icon {
  width: 46px;
  height: 46px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  color: #0f7a55;
  background: #eaf8f1;
  font-size: 24px;
}

.danger .feedback-icon {
  color: #c43228;
  background: #fff1ef;
}

.feedback-copy {
  min-width: 0;
}

.feedback-copy h3 {
  margin: 0;
  color: #20364f;
  font-size: 16px;
  font-weight: 650;
  line-height: 1.4;
}

.feedback-copy p {
  margin: 5px 0 0;
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.65;
}

.feedback-extra {
  grid-column: 1 / -1;
  margin-top: 20px;
  display: grid;
  gap: 14px;
}

.feedback-actions {
  grid-column: 1 / -1;
  margin-top: 24px;
  display: grid;
  gap: 10px;
}

.feedback-actions :deep(.t-button) {
  width: 100%;
  height: 42px;
  margin: 0;
}

:global(.app-feedback-modal) {
  padding: 0;
  overflow: hidden;
  border: 1px solid #dfe7f1;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 24px 70px rgba(15, 38, 63, 0.24);
}

:global(.app-feedback-modal .t-dialog__header) {
  padding: 20px 26px 17px;
  border-bottom: 1px solid #e5ebf2;
  color: #1d2e44;
  font-size: 18px;
  font-weight: 650;
  text-align: left;
}

:global(.app-feedback-modal .t-dialog__body) {
  padding: 24px 26px 26px;
}
</style>
