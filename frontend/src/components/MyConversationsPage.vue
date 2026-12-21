<script setup>
import {
  BrowseIcon,
  ChatIcon,
  ChevronLeftIcon,
  SearchIcon,
  SendIcon,
  UploadIcon,
  UsergroupIcon,
} from 'tdesign-icons-vue-next'
import { computed, nextTick, onMounted, onScopeDispose, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { conversationApi, demandApi, fileApi, messageApi, STATUS } from '../api'
import { useAuthStore } from '../stores/auth'
import { useUnreadStore } from '../stores/unread'
import AppFrame from './AppFrame.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const unread = useUnreadStore()

const conversations = ref([])
const demandTitles = reactive({})
const demandDetails = reactive({})
const selectedId = ref(null)
const messages = ref([])
const messagePage = ref(0)
const messageTotalPages = ref(1)
const searchKeyword = ref('')
const draft = ref('')
const listLoading = ref(true)
const messageLoading = ref(true)
const olderLoading = ref(false)
const sending = ref(false)
const imageUploading = ref(false)
const error = ref('')
const messageError = ref('')
const pictureInput = ref(null)
const messageScroller = ref(null)
const messageList = ref(null)
const imagePreviewRef = ref(null)
const previewImage = ref('')
const imageFailed = reactive(new Set())
const isMobile = ref(false)
const collapsedSections = reactive({ active: false, completed: false })

let listController
let messageController
let listTimer
let messageTimer
let mediaQuery
let messageResizeObserver
let followMessageBottom = false
const pendingReadCounts = new Map()

const activeConversation = computed(() =>
  conversations.value.find((item) => String(item.id) === String(selectedId.value)) || null,
)
const sortedConversations = computed(() => {
  const query = searchKeyword.value.trim().toLowerCase()
  const items = query
    ? conversations.value.filter((conversation) =>
      [conversationName(conversation), conversationSubtitle(conversation), previewText(conversation)]
        .join(' ')
        .toLowerCase()
        .includes(query),
    )
    : conversations.value
  return [...items].sort((left, right) => conversationTimestamp(right) - conversationTimestamp(left))
})
const activeConversations = computed(() =>
  sortedConversations.value.filter((conversation) => conversation.status === STATUS.conversationState.ACTIVE),
)
const completedConversations = computed(() =>
  sortedConversations.value.filter((conversation) => conversation.status !== STATUS.conversationState.ACTIVE),
)
const filteredConversations = computed(() => [...activeConversations.value, ...completedConversations.value])
const conversationSections = computed(() => [
  { key: 'active', label: '进行中', items: activeConversations.value },
  { key: 'completed', label: '已完成', items: completedConversations.value },
].filter((section) => section.items.length))
const totalUnread = computed(() => conversations.value.reduce((total, item) => total + (item.unreadCount || 0), 0))
const currentReadOnly = computed(() => activeConversation.value?.status !== STATUS.conversationState.ACTIVE)
const currentTitle = computed(() => activeConversation.value ? conversationName(activeConversation.value) : '')

watch(totalUnread, (value) => unread.setTotal(value), { immediate: true })

function toggleSection(key) {
  collapsedSections[key] = !collapsedSections[key]
}

function conversationState() {
  if (!activeConversation.value) return { label: '', theme: 'default' }
  if (activeConversation.value.status === STATUS.conversationState.COMPLETED) return { label: '已完成', theme: 'success' }
  if (activeConversation.value.status === STATUS.conversationState.ARCHIVED) return { label: '已归档', theme: 'default' }
  return { label: '进行中', theme: 'primary' }
}

function otherMember(conversation) {
  return conversation?.members?.find((member) => String(member.userId) !== String(auth.currentUserId))
}

function conversationName(conversation) {
  if (!conversation) return ''
  if (conversation.type === STATUS.conversation.GROUP) {
    return demandTitles[conversation.demandId] || '请求群聊'
  }
  return otherMember(conversation)?.userName || `私聊 #${conversation.id}`
}

function conversationSubtitle(conversation) {
  if (!conversation) return ''
  if (conversation.type === STATUS.conversation.GROUP) {
    return `互助群聊 · ${conversation.members?.length || 0} 人`
  }
  return demandTitles[conversation.demandId] || '未命名请求'
}

function previewText(conversation) {
  const message = conversation?.lastMessage
  if (!message) return '暂无消息'
  if (message.status === STATUS.messageState.WITHDRAWN) return '消息已撤回'
  if (message.type === STATUS.message.IMAGE) return '[图片]'
  return message.content || '暂无内容'
}

function truncateConversationTitle(value) {
  const characters = Array.from(String(value || ''))
  return characters.length > 10 ? `${characters.slice(0, 10).join('')}...` : characters.join('')
}

function conversationTimestamp(conversation) {
  const time = new Date(conversation.lastMessageAt || conversation.createdAt || 0).getTime()
  return Number.isFinite(time) ? time : 0
}

function conversationDemandState(conversation) {
  const status = demandDetails[conversation.demandId]?.status
  if (status === STATUS.demand.COMPLETED) return 'state-completed'
  if ([STATUS.demand.CANCELLED, STATUS.demand.EXPIRED].includes(status)) return 'state-ended'
  return 'state-default'
}

function avatarInitial(conversation) {
  return Array.from(conversationName(conversation))[0] || '聊'
}

function messageInitial(message) {
  return Array.from(message.senderName || '同')[0] || '同'
}

function isMine(message) {
  return String(message.senderId) === String(auth.currentUserId)
}

function canWithdraw(message) {
  return isMine(message)
    && message.status !== STATUS.messageState.WITHDRAWN
    && !currentReadOnly.value
}

function formatListTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const now = new Date()
  if (date.toDateString() === now.toDateString()) {
    return new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false }).format(date)
  }
  const yesterday = new Date(now)
  yesterday.setDate(now.getDate() - 1)
  if (date.toDateString() === yesterday.toDateString()) return '昨天'
  if (date.getFullYear() === now.getFullYear()) return `${date.getMonth() + 1}月${date.getDate()}日`
  return `${date.getFullYear()}/${date.getMonth() + 1}/${date.getDate()}`
}

function formatMessageTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit', hour12: false }).format(date)
}

function updateRouteConversation(id) {
  router.replace({
    name: 'myConversations',
    params: id ? { conversationId: id } : {},
  })
}

async function enrichDemandTitles(items) {
  const ids = [...new Set(items.map((item) => item.demandId).filter(Boolean))]
  await Promise.allSettled(ids.map(async (id) => {
    try {
      const demand = await demandApi.get(id)
      demandDetails[id] = demand
      demandTitles[id] = demand.title
    } catch {
      if (!demandTitles[id]) demandTitles[id] = '未命名请求'
    }
  }))
}

async function loadConversations({ silent = false } = {}) {
  if (!silent) {
    listController?.abort()
    listController = new AbortController()
    listLoading.value = true
    error.value = ''
  }
  try {
    const result = await conversationApi.list(
      { page: 0, size: 100 },
      silent ? {} : { signal: listController.signal },
    )
    await enrichDemandTitles(result.content || [])
    conversations.value = (result.content || []).map((item) =>
      pendingReadCounts.has(String(item.id)) ? { ...item, unreadCount: 0 } : item,
    )
    if (selectedId.value && !conversations.value.some((item) => String(item.id) === String(selectedId.value))) {
      selectedId.value = null
      updateRouteConversation(null)
    }
  } catch (cause) {
    if (cause.code !== 'REQUEST_CANCELLED' && !silent) error.value = cause.message || '暂时无法加载消息列表'
  } finally {
    if (!silent) listLoading.value = false
  }
}

function scrollToBottom(behavior = 'auto') {
  return nextTick(() => {
    const element = messageScroller.value
    if (element) element.scrollTo({ top: element.scrollHeight, behavior })
  })
}

function stopFollowingMessageBottom() {
  followMessageBottom = false
  messageResizeObserver?.disconnect()
  messageResizeObserver = undefined
}

function handleMessageScroll() {
  const element = messageScroller.value
  if (!followMessageBottom || !element) return
  const distanceToBottom = element.scrollHeight - element.scrollTop - element.clientHeight
  if (distanceToBottom > 8) stopFollowingMessageBottom()
}

async function followMessageListToBottom() {
  followMessageBottom = true
  await nextTick()
  messageResizeObserver?.disconnect()
  if (messageList.value && typeof ResizeObserver !== 'undefined') {
    messageResizeObserver = new ResizeObserver(() => {
      if (!followMessageBottom) return
      const element = messageScroller.value
      if (element) element.scrollTo({ top: element.scrollHeight, behavior: 'auto' })
    })
    messageResizeObserver.observe(messageList.value)
  }
  const element = messageScroller.value
  if (element) element.scrollTo({ top: element.scrollHeight, behavior: 'auto' })
}

function mergeMessages(incoming) {
  const map = new Map(messages.value.map((message) => [String(message.id), message]))
  incoming.forEach((message) => map.set(String(message.id), message))
  messages.value = [...map.values()].sort((left, right) =>
    new Date(left.createdAt).getTime() - new Date(right.createdAt).getTime()
    || Number(left.id) - Number(right.id),
  )
}

function syncUnreadTotal() {
  unread.setTotal(totalUnread.value)
}

async function persistConversationRead(conversationId, count) {
  const key = String(conversationId)
  try {
    await conversationApi.markRead(conversationId)
    if (pendingReadCounts.get(key) === count) pendingReadCounts.delete(key)
    syncUnreadTotal()
  } catch {
    if (pendingReadCounts.get(key) !== count) return
    pendingReadCounts.delete(key)
    const conversation = conversations.value.find((item) => String(item.id) === key)
    if (conversation) conversation.unreadCount = count
    syncUnreadTotal()
  }
}

function markConversationRead(conversation) {
  const key = String(conversation?.id)
  const count = Number(conversation?.unreadCount) || 0
  if (!count || pendingReadCounts.has(key)) return
  pendingReadCounts.set(key, count)
  conversation.unreadCount = 0
  syncUnreadTotal()
  persistConversationRead(conversation.id, count)
}

async function loadMessages(conversationId) {
  messageController?.abort()
  const controller = new AbortController()
  messageController = controller
  stopFollowingMessageBottom()
  messageLoading.value = true
  messageError.value = ''
  messages.value = []
  messagePage.value = 0
  messageTotalPages.value = 1
  try {
    const result = await messageApi.list(conversationId, { page: 0, size: 30 }, { signal: controller.signal })
    if (controller.signal.aborted) return
    messages.value = [...(result.content || [])].reverse()
    messagePage.value = result.page || 0
    messageTotalPages.value = result.totalPages || 1
  } catch (cause) {
    if (cause.code !== 'REQUEST_CANCELLED' && !controller.signal.aborted) messageError.value = cause.message || '暂时无法加载消息'
  } finally {
    if (!controller.signal.aborted) {
      messageLoading.value = false
      await followMessageListToBottom()
    }
  }
}

async function loadOlderMessages() {
  if (!activeConversation.value || olderLoading.value || messagePage.value + 1 >= messageTotalPages.value) return
  olderLoading.value = true
  const element = messageScroller.value
  const previousHeight = element?.scrollHeight || 0
  try {
    const nextPage = messagePage.value + 1
    const result = await messageApi.list(activeConversation.value.id, { page: nextPage, size: 30 })
    messages.value = [...[...(result.content || [])].reverse(), ...messages.value]
    messagePage.value = nextPage
    await nextTick()
    if (element) element.scrollTop = element.scrollHeight - previousHeight
  } catch (cause) {
    messageError.value = cause.message || '暂时无法加载更早的消息'
  } finally {
    olderLoading.value = false
  }
}

async function selectConversation(conversation) {
  const id = conversation.id
  markConversationRead(conversation)
  selectedId.value = id
  updateRouteConversation(id)
  draft.value = ''
  messageError.value = ''
  await loadMessages(id)
  if (!isMobile.value) await nextTick()
}

function backToList() {
  selectedId.value = null
  updateRouteConversation(null)
}

function updateConversationLastMessage(message) {
  const conversation = activeConversation.value
  if (!conversation) return
  conversation.lastMessage = message
  conversation.lastMessageAt = message.createdAt
  conversations.value = [
    conversation,
    ...conversations.value.filter((item) => item.id !== conversation.id),
  ]
}

async function sendText() {
  const content = draft.value.trim()
  if (!content || sending.value || currentReadOnly.value || !activeConversation.value) return
  sending.value = true
  messageError.value = ''
  try {
    const message = await messageApi.sendText(activeConversation.value.id, content)
    draft.value = ''
    mergeMessages([message])
    updateConversationLastMessage(message)
    scrollToBottom('smooth')
  } catch (cause) {
    messageError.value = cause.message || '消息发送失败'
  } finally {
    sending.value = false
  }
}

function chooseImage() {
  if (imageUploading.value || sending.value || currentReadOnly.value) return
  pictureInput.value?.click()
}

async function sendImage(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file || !activeConversation.value) return
  messageError.value = ''
  if (!file.type.startsWith('image/')) {
    messageError.value = '请选择图片文件'
    return
  }
  if (file.size > 10 * 1024 * 1024) {
    messageError.value = '图片大小不能超过 10 MB'
    return
  }
  imageUploading.value = true
  try {
    const uploaded = await fileApi.uploadImage(file)
    const message = await messageApi.sendImage(activeConversation.value.id, uploaded.url)
    mergeMessages([message])
    updateConversationLastMessage(message)
    scrollToBottom('smooth')
  } catch (cause) {
    messageError.value = cause.message || '图片发送失败'
  } finally {
    imageUploading.value = false
  }
}

async function withdraw(message) {
  if (!canWithdraw(message)) return
  messageError.value = ''
  try {
    const updated = await messageApi.withdraw(message.id)
    mergeMessages([updated])
    if (activeConversation.value?.lastMessage?.id === message.id) {
      activeConversation.value.lastMessage = updated
    }
  } catch (cause) {
    messageError.value = cause.message || '撤回失败'
  }
}

function markImageFailed(messageId) {
  imageFailed.add(messageId)
}

async function refreshActiveMessages() {
  if (!activeConversation.value || messageLoading.value || document.hidden) return
  try {
    const result = await messageApi.list(activeConversation.value.id, { page: 0, size: 30 })
    mergeMessages(result.content || [])
    const conversation = conversations.value.find((item) => String(item.id) === String(activeConversation.value.id))
    if (conversation) markConversationRead(conversation)
  } catch {
    // 后台轮询失败时保留下一次重试机会。
  }
}

function handleEnter(event) {
  if (event.key !== 'Enter' || event.isComposing || event.keyCode === 229) return
  if (!event.shiftKey) {
    event.preventDefault()
    sendText()
  }
}

function openImagePreview(url) {
  previewImage.value = url
  nextTick(() => {
    const dialog = imagePreviewRef.value
    if (dialog && !dialog.open) dialog.showModal()
  })
}

function closeImagePreview() {
  const dialog = imagePreviewRef.value
  if (dialog?.open) dialog.close()
  previewImage.value = ''
}

watch(() => route.params.conversationId, (id) => {
  if (id && conversations.value.some((item) => String(item.id) === String(id))) {
    if (String(selectedId.value) !== String(id)) {
      selectedId.value = Number(id) || id
      loadMessages(id)
    }
  }
})

onMounted(async () => {
  mediaQuery = window.matchMedia('(max-width: 760px)')
  isMobile.value = mediaQuery.matches
  mediaQuery.addEventListener('change', (event) => { isMobile.value = event.matches })
  await loadConversations()
  const routeId = route.params.conversationId
  if (routeId && conversations.value.some((item) => String(item.id) === String(routeId))) {
    selectedId.value = routeId
    await loadMessages(routeId)
  } else if (!isMobile.value && filteredConversations.value.length) {
    await selectConversation(filteredConversations.value[0])
  }
  listTimer = window.setInterval(() => loadConversations({ silent: true }), 12000)
  messageTimer = window.setInterval(refreshActiveMessages, 5000)
})

onScopeDispose(() => {
  listController?.abort()
  messageController?.abort()
  stopFollowingMessageBottom()
  window.clearInterval(listTimer)
  window.clearInterval(messageTimer)
})
</script>

<template>
  <AppFrame active="conversations" fixed-viewport wide>
    <div :class="['chat-shell', { 'has-chat': selectedId }]">
      <aside class="conversation-sidebar" aria-label="消息列表">
        <div class="sidebar-head">
          <div>
            <h2>消息</h2>
            <span v-if="totalUnread">{{ totalUnread }} 条未读</span>
          </div>
          <t-input v-model="searchKeyword" size="small" clearable placeholder="搜索消息">
            <template #prefix-icon><SearchIcon /></template>
          </t-input>
        </div>

        <div v-if="listLoading" class="sidebar-loading">
          <t-skeleton v-for="index in 5" :key="index" animation="gradient" :row-col="[[{ width: '44px', height: '44px', marginRight: '10px' }, { width: '130px', height: '14px' }], [{ width: '180px', height: '11px', marginTop: '8px', marginLeft: '54px' }]]" />
        </div>
        <t-alert v-else-if="error" theme="error" :message="error" show-icon />
        <t-empty v-else-if="!filteredConversations.length" :description="searchKeyword ? '没有找到匹配的消息' : '还没有消息'" size="small" />
        <div v-else class="conversation-list">
          <section v-for="section in conversationSections" :key="section.key" class="conversation-section">
            <button
              type="button"
              class="conversation-section-title"
              :aria-expanded="!collapsedSections[section.key]"
              @click="toggleSection(section.key)"
            >
              <span class="section-title-label">
                <span :class="['section-caret', { expanded: !collapsedSections[section.key] }]" aria-hidden="true" />
                {{ section.label }}
              </span>
              <small>{{ section.items.length }}</small>
            </button>
            <template v-if="!collapsedSections[section.key]">
              <button
                v-for="conversation in section.items"
                :key="conversation.id"
                type="button"
                :class="['conversation-item', conversationDemandState(conversation), { active: String(conversation.id) === String(selectedId) }]"
                @click="selectConversation(conversation)"
              >
                <span :class="['conversation-avatar', { group: conversation.type === STATUS.conversation.GROUP }]">
                  <UsergroupIcon v-if="conversation.type === STATUS.conversation.GROUP" />
                  <template v-else>{{ avatarInitial(conversation) }}</template>
                </span>
                <span class="conversation-copy">
                  <span class="conversation-line"><strong :title="conversationName(conversation)">{{ truncateConversationTitle(conversationName(conversation)) }}</strong></span>
                  <span class="conversation-preview">{{ previewText(conversation) }}</span>
                </span>
                <span class="conversation-meta">
                  <time>{{ formatListTime(conversation.lastMessageAt || conversation.createdAt) }}</time>
                  <span v-if="conversation.unreadCount" class="conversation-unread" :aria-label="`${conversation.unreadCount} 条未读消息`">
                    {{ conversation.unreadCount > 99 ? '99+' : conversation.unreadCount }}
                  </span>
                </span>
              </button>
            </template>
          </section>
        </div>
      </aside>

      <section class="chat-panel" aria-label="聊天窗口">
        <template v-if="activeConversation">
          <header class="chat-header">
            <t-button class="mobile-back" variant="text" shape="square" aria-label="返回消息列表" @click="backToList"><ChevronLeftIcon /></t-button>
            <span :class="['chat-avatar', { group: activeConversation.type === STATUS.conversation.GROUP }]">
              <UsergroupIcon v-if="activeConversation.type === STATUS.conversation.GROUP" />
              <template v-else>{{ avatarInitial(activeConversation) }}</template>
            </span>
            <div class="chat-title">
              <div><strong>{{ currentTitle }}</strong><t-tag :theme="conversationState().theme" variant="light" size="small">{{ conversationState().label }}</t-tag></div>
              <span>{{ conversationSubtitle(activeConversation) }}</span>
            </div>
            <div class="chat-header-actions">
              <t-button variant="text" @click="router.push({ name: 'demandDetail', params: { id: activeConversation.demandId } })"><BrowseIcon /> 查看请求</t-button>
            </div>
          </header>

          <div ref="messageScroller" class="message-scroller" aria-live="polite" @scroll.passive="handleMessageScroll">
            <div v-if="messageLoading" class="message-loading"><t-loading text="正在加载消息…" /></div>
            <t-alert v-else-if="messageError && !messages.length" theme="error" :message="messageError" show-icon />
            <div v-else ref="messageList" class="message-list">
              <div v-if="messagePage + 1 < messageTotalPages" class="load-older">
                <t-button variant="text" size="small" :loading="olderLoading" @click="loadOlderMessages">加载更早消息</t-button>
              </div>
              <div v-if="!messages.length" class="message-empty">
                <ChatIcon />
                <span>暂无数据</span>
              </div>
              <div v-for="message in messages" :key="message.id" :class="['message-row', { mine: isMine(message) }]">
                <template v-if="message.status === STATUS.messageState.WITHDRAWN">
                  <div class="withdrawn-message">{{ isMine(message) ? '你撤回了一条消息' : `${message.senderName} 撤回了一条消息` }}</div>
                </template>
                <template v-else>
                    <t-avatar size="40px" class="message-avatar">{{ messageInitial(message) }}</t-avatar>
                  <div class="message-content">
                    <span class="message-sender">{{ isMine(message) ? '我' : message.senderName }}</span>
                    <div class="message-line">
                      <button
                        v-if="message.type === STATUS.message.IMAGE && !imageFailed.has(message.id)"
                        type="button"
                        class="message-image-button"
                        aria-label="放大查看图片"
                        @click="openImagePreview(message.pictureUrl)"
                      >
                        <img :src="message.pictureUrl" alt="聊天图片" loading="lazy" @error="markImageFailed(message.id)" />
                      </button>
                      <div v-else-if="message.type === STATUS.message.IMAGE" class="message-image-failed">图片暂时无法显示</div>
                      <div v-else class="message-bubble">{{ message.content }}</div>
                      <t-button v-if="canWithdraw(message)" class="withdraw-button" variant="text" size="small" @click="withdraw(message)">撤回</t-button>
                    </div>
                    <time class="message-time">{{ formatMessageTime(message.createdAt) }}</time>
                  </div>
                </template>
              </div>
            </div>
          </div>

          <div class="composer">
            <t-alert v-if="messageError && messages.length" theme="error" :message="messageError" show-icon closable @close="messageError = ''" />
            <t-alert v-if="currentReadOnly" theme="info" :message="currentReadOnly ? '这段聊天已结束，历史消息仅支持查看。' : ''" show-icon />
            <div class="composer-toolbar">
              <t-button variant="text" shape="square" :disabled="currentReadOnly || imageUploading" :loading="imageUploading" aria-label="发送图片" @click="chooseImage"><UploadIcon /></t-button>
              <input ref="pictureInput" class="hidden-file" type="file" accept="image/*" @change="sendImage" />
              <span>{{ currentReadOnly ? '当前对话不能继续发送消息' : 'Enter 发送，Shift + Enter 换行' }}</span>
            </div>
            <div class="composer-input">
              <textarea
                v-model="draft"
                rows="2"
                maxlength="10000"
                :disabled="currentReadOnly || sending"
                :placeholder="currentReadOnly ? '对话已结束' : '输入消息…'"
                @keydown="handleEnter"
              />
              <t-button theme="primary" shape="round" :disabled="!draft.trim() || currentReadOnly" :loading="sending" @click="sendText"><SendIcon /> 发送</t-button>
            </div>
          </div>
        </template>

        <div v-else class="chat-placeholder">
          <span><ChatIcon /></span>
          <h2>选择一个对话开始聊天</h2>
          <p>从左侧选择群聊或私聊，查看历史消息并继续沟通。</p>
        </div>
      </section>
    </div>

    <dialog ref="imagePreviewRef" class="image-preview-dialog" aria-label="图片预览" @cancel.prevent="closeImagePreview" @click.self="closeImagePreview">
      <button type="button" class="image-preview-close" aria-label="关闭图片预览" @click="closeImagePreview">×</button>
      <img :src="previewImage" alt="聊天图片大图预览" @click.stop />
    </dialog>
  </AppFrame>
</template>

<style scoped>
.chat-shell{width:100%;height:100%;min-height:0;display:grid;grid-template-columns:330px minmax(0,1fr);overflow:hidden;background:white}.conversation-sidebar{min-width:0;min-height:0;display:flex;flex-direction:column;overflow:hidden;border-right:1px solid var(--app-border);background:#fff}.sidebar-head{padding:15px 16px 12px;flex:none;border-bottom:1px solid var(--app-border)}.sidebar-head>div{display:flex;align-items:center;gap:8px;margin-bottom:10px}.sidebar-head h2{margin-right:auto;color:#20364f;font-size:17px;font-weight:650}.sidebar-head span{color:var(--app-primary);font-size:10px}.conversation-list{min-height:0;flex:1;overflow-y:auto;overscroll-behavior:contain;padding:5px 7px 10px;scrollbar-width:thin}.conversation-item{width:100%;padding:11px 10px;display:grid;grid-template-columns:44px minmax(0,1fr) auto;align-items:center;gap:10px;border-radius:10px;color:#344054;background:transparent;cursor:pointer;text-align:left;transition:background .14s ease}.conversation-item:hover{background:#f5f8fc}.conversation-item.active{background:#eaf3ff}.conversation-avatar,.chat-avatar{width:44px;height:44px;display:grid;place-items:center;flex:none;border-radius:50%;color:white;background:linear-gradient(145deg,#4d91ed,#0052d9);font-size:15px;font-weight:650}.conversation-avatar.group,.chat-avatar.group{color:#0052d9;background:#e8f2ff;font-size:20px}.conversation-copy{min-width:0;display:grid;gap:4px}.conversation-line{display:flex;align-items:center;justify-content:space-between;gap:8px}.conversation-line strong{min-width:0;overflow:hidden;color:#263b54;font-size:13px;font-weight:600;text-overflow:ellipsis;white-space:nowrap}.conversation-line time{color:#9aa6b5;font-size:9px;white-space:nowrap}.conversation-preview{overflow:hidden;color:#7a8a9d;font-size:10px;text-overflow:ellipsis;white-space:nowrap}.sidebar-loading{padding:15px 12px;display:grid;gap:14px;overflow:hidden}.chat-panel{min-width:0;min-height:0;display:flex;flex-direction:column;overflow:hidden;background:#f7f9fc}.chat-header{min-height:68px;padding:0 18px;display:flex;align-items:center;gap:10px;flex:none;border-bottom:1px solid var(--app-border);background:white}.chat-avatar{width:40px;height:40px;font-size:14px}.chat-title{min-width:0;flex:1}.chat-title>div{display:flex;align-items:center;gap:7px}.chat-title strong{overflow:hidden;color:#20364f;font-size:14px;font-weight:650;text-overflow:ellipsis;white-space:nowrap}.chat-title>span{display:block;margin-top:2px;overflow:hidden;color:#8b97a6;font-size:10px;text-overflow:ellipsis;white-space:nowrap}.chat-header-actions{display:flex;align-items:center;gap:2px}.mobile-back{display:none}.message-scroller{min-height:0;flex:1;overflow-y:auto;overscroll-behavior:contain;padding:18px 20px 12px;scroll-behavior:smooth;scrollbar-width:thin}.message-loading{height:100%;display:grid;place-items:center}.load-older{padding-bottom:12px;text-align:center}.message-row{padding:7px 0;display:flex;align-items:flex-start;gap:9px}.message-row.mine{flex-direction:row-reverse}.message-avatar{flex:none}.message-content{max-width:min(72%,620px);display:flex;flex-direction:column;align-items:flex-start}.message-row.mine .message-content{align-items:flex-end}.message-sender{margin:0 4px 4px;color:#8290a1;font-size:9px}.message-line{display:flex;align-items:flex-end;gap:7px}.message-row.mine .message-line{flex-direction:row-reverse}.message-bubble{max-width:100%;padding:9px 12px;border-radius:4px 12px 12px 12px;color:#32465d;background:white;box-shadow:0 1px 3px rgba(20,46,80,.06);font-size:13px;line-height:1.65;white-space:pre-wrap;overflow-wrap:anywhere}.message-row.mine .message-bubble{border-radius:12px 4px 12px 12px;color:white;background:#1769e0}.message-bubble.image{padding:3px;overflow:hidden;background:white}.message-row.mine .message-bubble.image{background:#1769e0}.message-bubble.image img{max-width:260px;max-height:300px;display:block;border-radius:9px;object-fit:contain;cursor:zoom-in}.message-bubble.image span{padding:30px 20px;display:block;color:#7e8b9b}.withdraw-button{opacity:0;transition:opacity .14s ease}.message-row:hover .withdraw-button{opacity:1}.message-time{margin-top:3px;color:#a0abb7;font-size:8px}.withdrawn-message{width:100%;padding:8px 0;color:#98a3b0;font-size:10px;text-align:center}.composer{padding:10px 14px 14px;flex:none;border-top:1px solid var(--app-border);background:white}.composer-toolbar{min-height:34px;display:flex;align-items:center;justify-content:space-between;color:#98a3b0;font-size:9px}.hidden-file{display:none}.composer-input{padding:8px 9px 8px 12px;display:flex;align-items:flex-end;gap:10px;border:1px solid #cfdae8;border-radius:12px;background:#f8fafc;transition:border-color .16s ease,box-shadow .16s ease}.composer-input:focus-within{border-color:var(--app-primary);box-shadow:0 0 0 3px rgba(0,82,217,.1);background:white}.composer-input textarea{min-width:0;min-height:40px;max-height:120px;padding:7px 0;flex:1;border:0;outline:0;resize:none;color:#293c52;background:transparent;font:inherit;font-size:13px;line-height:1.65}.chat-placeholder{height:100%;display:flex;flex-direction:column;align-items:center;justify-content:center;color:#8392a4;text-align:center}.chat-placeholder>span{width:68px;height:68px;display:grid;place-items:center;border-radius:20px;color:var(--app-primary);background:var(--app-primary-soft);font-size:31px}.chat-placeholder h2{margin-top:16px;color:#38516d;font-size:17px}.chat-placeholder p{margin-top:6px;font-size:11px}@media(max-width:760px){.chat-shell{height:100%;min-height:0;grid-template-columns:1fr}.conversation-sidebar{border-right:0}.chat-panel{display:none}.chat-shell.has-chat .conversation-sidebar{display:none}.chat-shell.has-chat .chat-panel{display:flex}.mobile-back{display:inline-flex}.chat-header{padding-inline:9px}.chat-header-actions .t-button:first-child{font-size:0}.chat-header-actions .t-button:first-child svg{font-size:16px}.message-scroller{padding:14px 12px 10px}.message-content{max-width:78%}.message-bubble{font-size:13px}.withdraw-button{opacity:1}.composer{padding:8px}.composer-toolbar>span{display:none}.composer-input .t-button{height:34px;padding-inline:11px}.chat-avatar{display:none}}@media(max-width:420px){.message-avatar{display:none}.message-content{max-width:88%}}
.conversation-item {
  border-left: 0;
  border-radius: 0;
  border-bottom: 1px solid #edf1f5;
}

.conversation-list {
  padding: 0;
  scrollbar-width: auto;
  scrollbar-color: auto;
}

.conversation-meta {
  min-width: 28px;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  justify-content: center;
  gap: 6px;
}

.conversation-meta time {
  color: #9aa6b5;
  font-size: 9px;
  line-height: 1.2;
  white-space: nowrap;
}

.conversation-unread {
  width: 15px;
  height: 15px;
  padding: 0 5px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  color: #fff;
  background: #f04438;
  font-size: 10px;
  font-weight: 650;
  line-height: 1;
  white-space: nowrap;
}

.conversation-item.active .conversation-meta time {
  color: #fff;
}

.message-scroller {
  display: flex;
  flex-direction: column;
  scroll-behavior: auto;
  scrollbar-width: auto;
  scrollbar-color: auto;
}

.message-list {
  min-height: 100%;
  display: flex;
  flex: 1;
  flex-direction: column;
}

.message-empty {
  min-height: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: #98a3b0;
  font-size: 13px;
}

.message-empty > svg {
  width: 64px;
  height: 64px;
  color: #a7b7c9;
}

.conversation-sidebar :deep(.t-empty) {
  min-height: 220px;
  padding: 32px 14px;
}

.message-image-button {
  padding: 0;
  border: 0;
  display: block;
  overflow: hidden;
  border-radius: 4px;
  background: transparent;
  cursor: zoom-in;
  line-height: 0;
  box-shadow: none;
}

.message-image-button img {
  max-width: 260px;
  max-height: 300px;
  display: block;
  border: 0;
  border-radius: 4px;
  object-fit: contain;
}

.message-image-failed {
  padding: 10px 12px;
  border-radius: 8px;
  color: #7e8b9b;
  background: #e9edf2;
  font-size: 12px;
}

.image-preview-dialog {
  width: 100vw;
  height: 100vh;
  max-width: none;
  max-height: none;
  margin: 0;
  padding: 40px;
  border: 0;
  color: white;
  background: rgba(7, 18, 32, 0.92);
}

.image-preview-dialog[open] {
  display: grid;
  place-items: center;
}

.image-preview-dialog::backdrop {
  background: rgba(7, 18, 32, 0.82);
}

.image-preview-dialog img {
  max-width: min(92vw, 1440px);
  max-height: 88vh;
  display: block;
  border: 0;
  border-radius: 4px;
  object-fit: contain;
  box-shadow: 0 18px 60px rgba(0, 0, 0, 0.36);
}

.image-preview-close {
  position: fixed;
  top: 18px;
  right: 22px;
  width: 40px;
  height: 40px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 50%;
  color: white;
  background: rgba(255, 255, 255, 0.14);
  cursor: pointer;
  font-size: 28px;
  line-height: 1;
}

.image-preview-close:hover {
  background: rgba(255, 255, 255, 0.24);
}

.conversation-list::-webkit-scrollbar-button,
.message-scroller::-webkit-scrollbar-button {
  width: 0;
  height: 0;
  display: none;
}

.conversation-section + .conversation-section {
  border-top: 6px solid #eef2f7;
}

.conversation-section-title {
  padding: 9px 12px 7px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  color: #64748b;
  background: #f7f9fc;
  border: 0;
  border-bottom: 1px solid #e7edf4;
  cursor: pointer;
  font-size: 11px;
  font-weight: 600;
  text-align: left;
  transition: background-color 0.16s ease;
}

.conversation-section-title:hover {
  background: #edf4fc;
}

.section-title-label {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.section-caret {
  width: 6px;
  height: 6px;
  flex: none;
  border-right: 1.5px solid currentColor;
  border-bottom: 1.5px solid currentColor;
  transform: rotate(-45deg);
  transition: transform 0.16s ease;
}

.section-caret.expanded {
  transform: rotate(45deg) translateY(-2px);
}

.conversation-section-title small {
  min-width: 20px;
  padding: 1px 6px;
  border-radius: 999px;
  color: #7b8ca0;
  background: #e9eef5;
  font-size: 10px;
  font-weight: 500;
  text-align: center;
}

.conversation-item:last-child {
  border-bottom: 0;
}

.conversation-item.state-completed {
  background: #eff1f4;
}

.conversation-item.state-completed:hover {
  background: #e7eaee;
}

.conversation-item.state-ended {
  background: #f5f5f6;
}

.conversation-item.state-ended:hover {
  background: #eceeef;
}

.conversation-item.state-completed .conversation-line strong,
.conversation-item.state-ended .conversation-line strong {
  color: #66717f;
}

.conversation-item.state-completed .conversation-preview,
.conversation-item.state-ended .conversation-preview {
  color: #9099a5;
}

.conversation-item.state-completed .conversation-avatar,
.conversation-item.state-ended .conversation-avatar {
  filter: grayscale(0.5);
  opacity: 0.78;
}

.conversation-item.active,
.conversation-item.state-completed.active,
.conversation-item.state-ended.active {
  border-left: 0;
  color: #fff;
  background: #0052d9;
  box-shadow: none;
}

.conversation-item.active:hover {
  background: #0049c2;
}

.conversation-item.active .conversation-line strong,
.conversation-item.active .conversation-preview,
.conversation-item.active .conversation-line time {
  color: #fff;
}

.conversation-item.active .conversation-preview,
.conversation-item.active .conversation-line time {
  opacity: 0.78;
}

.conversation-item.active .conversation-avatar {
  filter: none;
  opacity: 1;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.55);
}

.conversation-item.active .conversation-avatar.group {
  color: #fff;
  background: rgba(255, 255, 255, 0.18);
}

@media (min-width: 761px) {
  .chat-shell {
    grid-template-columns: 380px minmax(0, 1fr);
  }

  .chat-header {
    min-height: 78px;
    padding: 0 22px;
    gap: 12px;
  }

  .chat-avatar {
    width: 44px;
    height: 44px;
    font-size: 21px;
  }

  .chat-title > div {
    gap: 8px;
  }

  .chat-title strong {
    font-size: 16px;
  }

  .chat-title > span {
    margin-top: 3px;
    font-size: 12px;
  }

  .chat-title :deep(.t-tag) {
    padding-inline: 7px;
    font-size: 12px;
  }

  .chat-header-actions {
    gap: 4px;
  }

  .chat-header-actions :deep(.t-button) {
    height: 38px;
    padding: 0 10px;
    font-size: 14px;
  }

  .chat-header-actions :deep(svg) {
    width: 18px;
    height: 18px;
  }

  .message-scroller {
    padding: 20px 22px 14px;
  }

  .message-row {
    padding: 9px 0;
    gap: 11px;
  }

  .message-sender {
    margin: 0 4px 5px;
    font-size: 11px;
  }

  .message-bubble {
    padding: 10px 13px;
    font-size: 14px;
    line-height: 1.7;
  }

  .message-time {
    margin-top: 4px;
    font-size: 10px;
  }

  .withdraw-button {
    font-size: 12px;
  }

  .composer {
    padding: 12px 16px 16px;
  }

  .composer-toolbar {
    min-height: 38px;
    font-size: 11px;
  }

  .composer-toolbar :deep(.t-button) {
    font-size: 19px;
  }

  .composer-input {
    padding: 9px 10px 9px 14px;
    gap: 12px;
  }

  .composer-input textarea {
    min-height: 44px;
    font-size: 14px;
  }

  .composer-input :deep(.t-button) {
    height: 40px;
    padding-inline: 16px;
    font-size: 14px;
  }

  .chat-placeholder > span {
    width: 74px;
    height: 74px;
    border-radius: 22px;
    font-size: 34px;
  }

  .chat-placeholder h2 {
    margin-top: 18px;
    font-size: 19px;
  }

  .chat-placeholder p {
    margin-top: 8px;
    font-size: 13px;
  }
}
</style>
