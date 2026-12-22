<script setup>
import {
  AddIcon,
  AppIcon,
  CheckCircleIcon,
  ChatIcon,
  MenuIcon,
  SearchIcon,
  TaskIcon,
  UserIcon,
} from 'tdesign-icons-vue-next'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { useAuthStore } from '../stores/auth'
import { useUnreadStore } from '../stores/unread'
import BusinessTopBar from './BusinessTopBar.vue'
import BrandLogo from './BrandLogo.vue'

defineProps({
  active: { type: String, default: '' },
  wide: Boolean,
  fixedViewport: Boolean,
})

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const unread = useUnreadStore()
const keyword = ref(typeof route.query.keyword === 'string' ? route.query.keyword : '')
const drawerVisible = ref(false)
let unreadTimer

const navItems = [
  { key: 'home', label: '互助广场', to: { name: 'home' }, icon: AppIcon },
  { key: 'demands', label: '我的请求', to: { name: 'myDemands' }, icon: TaskIcon },
  { key: 'acceptances', label: '我的互助', to: { name: 'myAcceptances' }, icon: CheckCircleIcon },
  { key: 'conversations', label: '消息', to: { name: 'myConversations' }, icon: ChatIcon },
]
const userInitial = computed(() => Array.from(auth.userName || '访客')[0] || '访')
const unreadLabel = computed(() => unread.total > 99 ? '99+' : String(unread.total))
const avatarImage = computed(() => {
  const url = auth.avatarUrl || ''
  return url && !url.endsWith('/api/files/default-avatar.png') ? url : undefined
})
const currentKey = computed(() => {
  if (route.name === 'home') return 'home'
  if (['myDemands', 'createDemand', 'editDemand', 'demandDetail'].includes(route.name)) return 'demands'
  if (['myAcceptances', 'acceptanceDetail'].includes(route.name)) return 'acceptances'
  if (route.name === 'myConversations') return 'conversations'
  return ''
})
const headerRouteNames = new Set(['home', 'myDemands', 'myAcceptances', 'myConversations'])
const showHeader = computed(() => headerRouteNames.has(String(route.name)))
const businessRouteNames = new Set([
  'createDemand',
  'editDemand',
  'search',
  'demandDetail',
  'acceptanceDetail',
  'userProfile',
  'userInformation',
])
const showBusinessHeader = computed(() => businessRouteNames.has(String(route.name)))
const businessNavigation = computed(() => {
  if (route.name === 'createDemand' || route.name === 'editDemand') {
    return { backTo: { name: 'myDemands' }, backLabel: '返回我的请求' }
  }
  if (route.name === 'acceptanceDetail') {
    return { backTo: { name: 'myAcceptances' }, backLabel: '返回我的互助' }
  }
  return { backTo: { name: 'home' }, backLabel: '返回互助广场' }
})

watch(() => route.query.keyword, (value) => {
  if (route.name === 'search') keyword.value = typeof value === 'string' ? value : ''
}, { immediate: true })

function search() {
  const value = keyword.value.trim()
  router.push({ name: 'search', query: value ? { keyword: value } : {} })
}

async function goMobile(to) {
  drawerVisible.value = false
  await router.push(to)
}

function refreshUnread() {
  if (auth.isLoggedIn) unread.refresh()
  else unread.setTotal(0)
}

onMounted(() => {
  refreshUnread()
  unreadTimer = window.setInterval(refreshUnread, 12000)
})

onBeforeUnmount(() => {
  window.clearInterval(unreadTimer)
})
</script>

<template>
  <div :class="['app-frame', { 'fixed-viewport': fixedViewport }]">
    <header v-if="showHeader || showBusinessHeader" class="app-frame-header">
      <div v-if="showHeader" class="app-frame-header-inner">
        <RouterLink :to="{ name: 'home' }" class="app-brand" aria-label="CampusHub 首页">
          <BrandLogo :size="42" />
        </RouterLink>

        <nav class="app-nav" aria-label="主导航">
          <RouterLink
            v-for="item in navItems"
            :key="item.key"
            :to="item.to"
            :class="['app-nav-link', { active: currentKey === item.key }]"
          >
            <component :is="item.icon" />
            <span class="nav-label-wrap">
              <span class="nav-label">{{ item.label }}</span>
              <span
                v-if="item.key === 'conversations' && unread.hasUnread"
                class="nav-unread-count"
                role="status"
                :aria-label="`${unread.total} 条未读消息`"
              >{{ unreadLabel }}</span>
            </span>
          </RouterLink>
        </nav>

        <form class="app-search" role="search" @submit.prevent="search">
          <t-input
            v-model="keyword"
            size="large"
            clearable
            placeholder="搜索请求、地点或类型"
            aria-label="搜索互助请求"
          >
            <template #prefix-icon><SearchIcon /></template>
          </t-input>
        </form>

        <div class="app-header-actions">
          <t-button size="large" theme="primary" shape="round" @click="router.push({ name: 'createDemand' })">
            <template #icon><AddIcon /></template>
            <span class="publish-label">发布请求</span>
          </t-button>
          <RouterLink :to="{ name: 'userProfile' }" class="profile-trigger" aria-label="进入个人主页">
            <t-avatar size="40px" :image="avatarImage">{{ userInitial }}</t-avatar>
            <span class="profile-name">{{ auth.userName || '校园用户' }}</span>
          </RouterLink>
          <t-button class="mobile-menu-button" variant="text" shape="square" aria-label="打开导航" @click="drawerVisible = true">
            <MenuIcon />
          </t-button>
        </div>
      </div>
      <BusinessTopBar v-else v-bind="businessNavigation" />
    </header>

    <main :class="['app-frame-main', { wide, fixed: fixedViewport }]">
      <slot />
    </main>

    <footer v-if="!fixedViewport" class="app-frame-footer">
      <div :class="['app-frame-footer-inner', { wide }]">
        <div>
          <strong>CampusHub</strong>
          <p>让校园里的每一份需要，都能被认真回应。</p>
        </div>
        <span>校园互助服务平台 · 安全、清晰、可信赖</span>
      </div>
    </footer>

    <t-drawer v-if="showHeader" v-model:visible="drawerVisible" placement="right" size="280px" header="CampusHub" :footer="false">
      <nav class="mobile-nav" aria-label="移动端导航">
        <button
          v-for="item in navItems"
          :key="item.key"
          type="button"
          :class="{ active: currentKey === item.key }"
          @click="goMobile(item.to)"
        >
          <component :is="item.icon" />
          {{ item.label }}
          <span v-if="item.key === 'conversations' && unread.hasUnread" class="mobile-unread-count" aria-hidden="true">{{ unreadLabel }}</span>
        </button>
        <button type="button" :class="{ active: route.name === 'userProfile' }" @click="goMobile({ name: 'userProfile' })">
          <UserIcon />
          个人主页
        </button>
      </nav>
    </t-drawer>
  </div>
</template>

<style scoped>
.app-frame {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  color: var(--app-text);
  background: var(--app-page);
}

.app-frame.fixed-viewport {
  height: 100dvh;
  min-height: 0;
  overflow: hidden;
}

.app-frame-header {
  position: sticky;
  top: 0;
  z-index: 100;
  background: rgba(255, 255, 255, 0.96);
  border-bottom: 1px solid var(--app-border);
  backdrop-filter: blur(14px);
}

.app-frame-main,
.app-frame-footer-inner {
  width: min(calc(100% - 40px), 1160px);
  margin-inline: auto;
}

.app-frame-header-inner {
  width: min(calc(100% - 40px), 1240px);
  margin-inline: auto;
}

.app-frame-main.wide,
.app-frame-footer-inner.wide {
  width: min(calc(100% - 40px), 1240px);
}

.app-frame-header-inner {
  height: 76px;
  display: flex;
  align-items: center;
  gap: 26px;
}

.app-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  color: var(--app-text);
}

.app-brand :deep(.brand-logo-copy strong) {
  font-size: 19px;
}

.app-brand :deep(.brand-logo-copy small) {
  font-size: 10.5px;
}

.app-nav {
  height: 76px;
  display: flex;
  align-items: stretch;
  gap: 2px;
}

.app-nav-link {
  position: relative;
  min-width: 64px;
  padding: 0 12px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  color: #5b6575;
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  transition: color 0.16s ease, background 0.16s ease;
}

.app-nav-link:hover {
  color: var(--app-primary);
  background: #f7faff;
}

.app-nav-link.active {
  color: var(--app-primary);
  font-weight: 600;
  background: var(--app-primary-soft);
}

.app-nav-link.active::after {
  content: "";
  position: absolute;
  right: 12px;
  bottom: 0;
  left: 12px;
  height: 3px;
  border-radius: 3px 3px 0 0;
  background: var(--app-primary);
}

.app-nav-link svg {
  width: 17px;
  height: 17px;
}

.nav-label-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.nav-unread-count {
  position: absolute;
  top: -10px;
  left: calc(100% - 5px);
  z-index: 1;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  color: #fff;
  background: #f04438;
  box-shadow: 0 0 0 2px #fff;
  font-size: 10px;
  font-weight: 700;
  line-height: 1;
  white-space: nowrap;
}

.app-search {
  width: min(360px, 30vw);
  margin-left: 0;
}

.app-search :deep(.t-input) {
  border-radius: 999px;
  background: #f5f8fc;
  box-shadow: none;
}

.app-search :deep(.t-input:hover),
.app-search :deep(.t-input.t-is-focused) {
  background: white;
  box-shadow: 0 0 0 1px var(--app-primary), 0 5px 18px rgba(0, 82, 217, 0.08);
}

.app-header-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  flex-shrink: 0;
}

.profile-trigger {
  padding: 3px 7px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border-radius: 999px;
  color: var(--app-text);
  background: transparent;
  cursor: pointer;
  line-height: 1.2;
}

.profile-trigger:hover {
  background: #f4f7fb;
}

.profile-name {
  max-width: 70px;
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mobile-menu-button {
  display: none;
}

.app-frame-main {
  flex: 1;
  padding: 30px 0 64px;
}

.app-frame-main.wide {
  padding: 0 0 56px;
}

.app-frame-main.fixed {
  width: 100%;
  min-height: 0;
  margin: 0;
  padding: 0;
  display: flex;
  flex: 1;
  overflow: hidden;
}

.app-frame-footer {
  border-top: 1px solid var(--app-border);
  background: white;
}

.app-frame-footer-inner {
  padding: 28px 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  color: var(--app-text-secondary);
  font-size: 12px;
}

.app-frame-footer-inner strong {
  display: block;
  margin-bottom: 4px;
  color: var(--app-text);
  font-size: 15px;
}

.mobile-nav {
  display: grid;
  gap: 6px;
}

.mobile-nav button {
  min-height: 46px;
  padding: 0 14px;
  display: flex;
  align-items: center;
  gap: 10px;
  border-radius: 10px;
  color: #4b5565;
  background: transparent;
  cursor: pointer;
  line-height: 1.2;
  text-align: left;
}

.mobile-nav button:hover,
.mobile-nav button.active {
  color: var(--app-primary);
  background: var(--app-primary-soft);
}

.mobile-nav svg {
  width: 18px;
  height: 18px;
  display: block;
  flex: none;
}

.mobile-unread-count {
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  margin-left: auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 999px;
  color: #fff;
  background: #f04438;
  font-size: 11px;
  font-weight: 700;
  line-height: 1;
}

@media (max-width: 1080px) {
  .app-nav-link {
    min-width: 46px;
    padding-inline: 9px;
  }

  .app-nav-link .nav-label,
  .profile-name {
    display: none;
  }

  .app-search {
    width: min(280px, 30vw);
  }
}

@media (max-width: 760px) {
  .app-frame-header-inner,
  .app-frame-main,
  .app-frame-footer-inner,
  .app-frame-main.wide,
  .app-frame-footer-inner.wide {
    width: calc(100% - 28px);
  }

  .app-frame-header-inner {
    height: 68px;
    gap: 10px;
  }

  .app-nav,
  .app-search,
  .profile-trigger,
  .publish-label {
    display: none;
  }

  .app-header-actions {
    margin-left: auto;
  }

  .app-header-actions :deep(.t-button) {
    width: 42px;
    height: 42px;
    padding: 0;
  }

  .mobile-menu-button {
    display: inline-flex;
  }

  .app-frame-main {
    padding: 20px 0 44px;
  }

  .app-frame-main.fixed {
    width: 100%;
    padding: 0;
  }

  .app-frame-footer-inner {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
