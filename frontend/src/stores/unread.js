import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { conversationApi } from '../api'
import { useAuthStore } from './auth'

export const useUnreadStore = defineStore('unread', () => {
  const auth = useAuthStore()
  const total = ref(0)
  const hasUnread = computed(() => total.value > 0)
  let controller
  let revision = 0

  function setTotal(value) {
    revision += 1
    total.value = Math.max(0, Number(value) || 0)
  }

  function setFromConversations(conversations) {
    setTotal((conversations || []).reduce((sum, item) => sum + (Number(item.unreadCount) || 0), 0))
  }

  async function refresh() {
    if (!auth.isLoggedIn) {
      controller?.abort()
      setTotal(0)
      return
    }
    controller?.abort()
    const current = new AbortController()
    controller = current
    const currentRevision = ++revision
    try {
      const result = await conversationApi.list({ page: 0, size: 100 }, { signal: current.signal })
      if (!current.signal.aborted && currentRevision === revision) setFromConversations(result.content || [])
    } catch (cause) {
      // 未读数同步失败或请求被取消时保留上次结果，由下一次轮询自动重试。
      if (cause.code === 'REQUEST_CANCELLED' || current.signal.aborted) return
    }
  }

  return { total, hasUnread, refresh, setTotal, setFromConversations }
})
