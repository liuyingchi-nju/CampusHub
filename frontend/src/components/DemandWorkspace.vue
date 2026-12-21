<script setup>
import AppFrame from './AppFrame.vue'

defineProps({
  section: { type: String, default: '' },
  wide: Boolean,
})
</script>

<template>
  <AppFrame :active="section === 'manage' ? 'demands' : ''" :wide="wide">
    <slot />
  </AppFrame>
</template>
