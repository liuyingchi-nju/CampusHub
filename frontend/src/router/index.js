import { createRouter, createWebHistory } from 'vue-router'

import { AUTH_UNAUTHORIZED_EVENT } from '../auth/storage'
import { pinia } from '../stores'
import { useAuthStore } from '../stores/auth'

const routes = [
  {
    path: '/welcome',
    name: 'welcome',
    component: () => import('../components/WelcomePage.vue'),
    meta: { title: '欢迎使用 CampusHub', public: true },
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('../components/LogInPage.vue'),
    meta: { title: '登录', public: true, guestOnly: true },
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('../components/RegisterPage.vue'),
    meta: { title: '注册', public: true, guestOnly: true },
  },
  {
    path: '/',
    name: 'home',
    component: () => import('../components/HomePage.vue'),
    meta: { title: '需求广场', requiresAuth: true },
  },
  {
    path: '/search',
    name: 'search',
    component: () => import('../components/SearchPage.vue'),
    meta: { title: '搜索需求', requiresAuth: true },
  },
  {
    path: '/demand/:id',
    name: 'demandDetail',
    component: () => import('../components/DemandDetailPage.vue'),
    meta: { title: '需求详情', requiresAuth: true },
  },
  {
    path: '/create/demand',
    name: 'createDemand',
    component: () => import('../components/CreateDemandPage.vue'),
    meta: { title: '发布需求', requiresAuth: true },
  },
  {
    path: '/edit/demand/:id',
    name: 'editDemand',
    component: () => import('../components/EditDemandPage.vue'),
    meta: { title: '编辑需求', requiresAuth: true },
  },
  {
    path: '/my/demands',
    name: 'myDemands',
    component: () => import('../components/MyDemandsPage.vue'),
    meta: { title: '我的需求', requiresAuth: true },
  },
  {
    path: '/my/acceptances',
    name: 'myAcceptances',
    component: () => import('../components/MyAcceptancePage.vue'),
    meta: { title: '我的接单', requiresAuth: true },
  },
  {
    path: '/acceptance/:id',
    name: 'acceptanceDetail',
    component: () => import('../components/AcceptanceDetailPage.vue'),
    meta: { title: '接单详情', requiresAuth: true },
  },
  {
    path: '/my/conversations/:conversationId?',
    name: 'myConversations',
    component: () => import('../components/MyConversationsPage.vue'),
    meta: { title: '会话中心', requiresAuth: true },
  },
  {
    path: '/my/profile',
    name: 'userProfile',
    component: () => import('../components/UserProfilePage.vue'),
    meta: { title: '个人主页', requiresAuth: true },
  },
  {
    path: '/user/:id',
    name: 'userInformation',
    component: () => import('../components/UserInformationPage.vue'),
    meta: { title: '用户主页', requiresAuth: true },
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'notFound',
    component: () => import('../components/NotFoundPage.vue'),
    meta: { title: '页面不存在', public: true },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior() {
    return { top: 0, behavior: 'auto' }
  },
})

router.beforeEach(async (to) => {
  const auth = useAuthStore(pinia)

  if (to.meta.requiresAuth || to.meta.guestOnly) {
    await auth.initialize()
  }

  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return {
      name: 'login',
      query: { redirect: to.fullPath },
    }
  }

  if (to.meta.guestOnly && auth.isLoggedIn) {
    return { name: 'home' }
  }

  return true
})

router.afterEach((to) => {
  document.title = to.meta.title
    ? `${to.meta.title} | CampusHub`
    : 'CampusHub'
})

if (typeof window !== 'undefined') {
  window.addEventListener(AUTH_UNAUTHORIZED_EVENT, () => {
    const currentRoute = router.currentRoute.value
    if (!currentRoute.meta.requiresAuth) return

    router.replace({
      name: 'login',
      query: { redirect: currentRoute.fullPath },
    })
  })
}

export default router
