<script setup>
defineProps({
  visible: Boolean,
  summary: { type: Object, default: () => ({}) },
  busy: Boolean,
})

const emit = defineEmits(['confirm', 'cancel'])
</script>

<template>
  <t-dialog
    :visible="visible"
    header="确认发布请求"
    placement="center"
    dialog-class-name="publish-confirm-modal"
    width="min(520px, calc(100vw - 32px))"
    :footer="false"
    :close-btn="false"
    :close-on-overlay-click="false"
    :close-on-esc-keydown="false"
  >
    <p class="confirm-message">请确认以下信息无误，提交后请求将进入平台处理流程。</p>
    <dl class="confirm-summary">
      <div>
        <dt>请求标题</dt>
        <dd>{{ summary.title }}</dd>
      </div>
      <div>
        <dt>请求类型</dt>
        <dd>{{ summary.category }}</dd>
      </div>
      <div>
        <dt>需要人数</dt>
        <dd>{{ summary.needPerson }} 人</dd>
      </div>
      <div>
        <dt>需求时间</dt>
        <dd>{{ summary.scheduledTime }}</dd>
      </div>
      <div>
        <dt>需求地点</dt>
        <dd>{{ summary.location }}</dd>
      </div>
    </dl>
    <div class="confirm-actions">
      <t-button size="large" theme="primary" block :loading="busy" @click="emit('confirm')">确认发布</t-button>
      <t-button size="large" variant="outline" block :disabled="busy" @click="emit('cancel')">返回修改</t-button>
    </div>
  </t-dialog>
</template>

<style scoped>
.confirm-message {
  margin: 0;
  color: var(--app-text-secondary);
  font-size: 13px;
  line-height: 1.7;
}

.confirm-summary {
  margin: 20px 0 0;
  border-top: 1px solid #e5ebf2;
}

.confirm-summary > div {
  padding: 12px 0;
  display: grid;
  grid-template-columns: 88px minmax(0, 1fr);
  align-items: start;
  gap: 16px;
  border-bottom: 1px solid #edf1f6;
}

.confirm-summary dt {
  color: #7b8a9e;
  font-size: 12px;
  line-height: 1.6;
}

.confirm-summary dd {
  margin: 0;
  color: #20364f;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.6;
  text-align: right;
  overflow-wrap: anywhere;
}

.confirm-actions {
  margin-top: 24px;
  display: grid;
  gap: 10px;
}

.confirm-actions :deep(.t-button) {
  width: 100%;
  height: 42px;
  margin: 0;
}

:global(.publish-confirm-modal) {
  padding: 0;
  overflow: hidden;
  border: 1px solid #dfe7f1;
  border-radius: 14px;
  background: #fff;
  box-shadow: 0 24px 70px rgba(15, 38, 63, 0.24);
}

:global(.publish-confirm-modal .t-dialog__header) {
  padding: 20px 26px 17px;
  border-bottom: 1px solid #e5ebf2;
  color: #1d2e44;
  font-size: 18px;
  font-weight: 650;
  text-align: left;
}

:global(.publish-confirm-modal .t-dialog__body) {
  padding: 22px 26px 26px;
}
</style>
