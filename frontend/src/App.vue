<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const scrollbarRef = ref(null)
const scrollbar = reactive({ visible: false, height: 36, top: 0 })
let resizeObserver
let mutationObserver
let frame
let dragging = false
let dragStartY = 0
let dragStartScroll = 0
let dragRange = 1

function measureScrollbar() {
  const root = document.documentElement
  const viewportHeight = root.clientHeight
  const pageHeight = Math.max(root.scrollHeight, document.body.scrollHeight)
  const overflow = Math.max(0, pageHeight - viewportHeight)
  scrollbar.visible = overflow > 1
  if (!scrollbar.visible) return
  const trackHeight = Math.max(0, viewportHeight - 8)
  scrollbar.height = Math.min(trackHeight, Math.max(38, Math.round(trackHeight * viewportHeight / pageHeight)))
  dragRange = Math.max(1, trackHeight - scrollbar.height)
  scrollbar.top = Math.min(dragRange, Math.max(0, Math.round(window.scrollY / overflow * dragRange)))
}

function scheduleMeasure() {
  if (frame) return
  frame = window.requestAnimationFrame(() => {
    frame = null
    measureScrollbar()
  })
}

function onThumbPointerDown(event) {
  if (!scrollbar.visible) return
  dragging = true
  dragStartY = event.clientY
  dragStartScroll = window.scrollY
  scrollbarRef.value?.classList.add('dragging')
  scrollbarRef.value?.setPointerCapture?.(event.pointerId)
  event.preventDefault()
}

function onThumbPointerMove(event) {
  if (!dragging) return
  const root = document.documentElement
  const overflow = Math.max(0, Math.max(root.scrollHeight, document.body.scrollHeight) - root.clientHeight)
  const delta = (event.clientY - dragStartY) / dragRange * overflow
  window.scrollTo({ top: dragStartScroll + delta, behavior: 'auto' })
}

function onThumbPointerUp(event) {
  if (!dragging) return
  dragging = false
  scrollbarRef.value?.classList.remove('dragging')
  scrollbarRef.value?.releasePointerCapture?.(event.pointerId)
}

watch(() => route.path, (newPath) => {
  console.info('route changed:', newPath)
  nextTick(scheduleMeasure)
})

onMounted(() => {
  window.addEventListener('scroll', scheduleMeasure, { passive: true })
  window.addEventListener('resize', scheduleMeasure)
  resizeObserver = new ResizeObserver(scheduleMeasure)
  resizeObserver.observe(document.body)
  mutationObserver = new MutationObserver(scheduleMeasure)
  mutationObserver.observe(document.body, { childList: true, subtree: true })
  measureScrollbar()
})

onBeforeUnmount(() => {
  window.removeEventListener('scroll', scheduleMeasure)
  window.removeEventListener('resize', scheduleMeasure)
  resizeObserver?.disconnect()
  mutationObserver?.disconnect()
  if (frame) window.cancelAnimationFrame(frame)
})
</script>

<template>
  <div id="app">
    <router-view />
    <div v-show="scrollbar.visible" class="page-overlay-scrollbar" aria-hidden="true">
      <button
        ref="scrollbarRef"
        type="button"
        class="page-overlay-thumb"
        tabindex="-1"
        :style="{ height: `${scrollbar.height}px`, transform: `translateY(${scrollbar.top}px)` }"
        @pointerdown="onThumbPointerDown"
        @pointermove="onThumbPointerMove"
        @pointerup="onThumbPointerUp"
        @pointercancel="onThumbPointerUp"
      />
    </div>
  </div>
</template>

<style scoped>
#app {
  min-height: 100vh;
  width: 100%;
  max-width: 100%;
}

.page-overlay-scrollbar {
  position: fixed;
  z-index: 9999;
  top: 4px;
  right: 2px;
  bottom: 4px;
  width: 10px;
  pointer-events: none;
}

.page-overlay-thumb {
  position: absolute;
  top: 0;
  right: 1px;
  width: 6px;
  padding: 0;
  border: 0;
  border-radius: 999px;
  background: rgba(72, 92, 116, 0.46);
  cursor: pointer;
  opacity: 1;
  pointer-events: auto;
  transition: width 0.15s ease, right 0.15s ease, background 0.15s ease;
  touch-action: none;
}

.page-overlay-thumb:hover,
.page-overlay-thumb.dragging {
  right: 0;
  width: 8px;
  background: rgba(58, 78, 104, 0.68);
}
</style>
