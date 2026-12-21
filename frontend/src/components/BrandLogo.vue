<script setup>
import logoUrl from '../assets/campushub-logo.svg'

defineProps({
  inverse: Boolean,
  compact: Boolean,
  showSubtitle: {
    type: Boolean,
    default: true,
  },
  size: {
    type: Number,
    default: 40,
  },
})
</script>

<template>
  <span :class="['brand-logo', { inverse, compact }]">
    <img :src="logoUrl" :width="size" :height="size" alt="" />
    <span v-if="!compact" class="brand-logo-copy">
      <strong>CampusHub</strong>
      <small v-if="showSubtitle">校园互助</small>
    </span>
  </span>
</template>

<style scoped>
.brand-logo {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  color: #1d2939;
}

.brand-logo img {
  display: block;
  flex: none;
  object-fit: contain;
}

.brand-logo.inverse img {
  padding: 2px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.96);
}

.brand-logo-copy {
  display: grid;
  gap: 1px;
}

.brand-logo-copy strong {
  color: inherit;
  font-size: 18px;
  font-weight: 700;
  line-height: 1.1;
  letter-spacing: -0.025em;
}

.brand-logo-copy small {
  color: #667085;
  font-size: 10px;
  line-height: 1.2;
}

.brand-logo.inverse {
  color: #fff;
}

.brand-logo.inverse .brand-logo-copy small {
  color: rgba(255, 255, 255, 0.72);
}

.brand-logo.compact .brand-logo-copy strong {
  font-size: 16px;
}

@media (max-width: 760px) {
  .brand-logo-copy small {
    display: none;
  }
}
</style>
