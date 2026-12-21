import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

/**
 * 测量固定在视口中的元素高度，供占位区域同步高度。
 *
 * @param {import('vue').Ref<HTMLElement | null>} targetRef 固定元素引用
 * @param {import('vue').WatchSource | import('vue').WatchSource[]} sources 影响元素显示的变化来源
 * @returns {import('vue').Ref<number>}
 */
export function useFixedElementHeight(targetRef, sources) {
  const height = ref(0)
  let observer

  function measure() {
    const element = targetRef.value
    height.value = element ? Math.ceil(element.getBoundingClientRect().height) : 0
  }

  function observe() {
    observer?.disconnect()
    if (!targetRef.value) {
      height.value = 0
      return
    }
    if (typeof ResizeObserver !== 'undefined') {
      observer = new ResizeObserver(measure)
      observer.observe(targetRef.value)
    }
    measure()
  }

  onMounted(async () => {
    await nextTick()
    observe()
    window.addEventListener('resize', measure)
  })

  const watchSources = [...(Array.isArray(sources) ? sources : [sources]), targetRef]
  watch(watchSources, async () => {
    await nextTick()
    observe()
  }, { flush: 'post' })

  onBeforeUnmount(() => {
    observer?.disconnect()
    window.removeEventListener('resize', measure)
  })

  return height
}
