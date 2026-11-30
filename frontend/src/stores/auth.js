import { computed, ref } from 'vue'
import { defineStore } from 'pinia'

import { authApi, userApi } from '../api'
import {
  AUTH_UNAUTHORIZED_EVENT,
  AUTH_USER_STORAGE_KEY,
  clearCachedUser,
  readCachedUser,
  writeCachedUser,
} from '../auth/storage'

/**
 * 当前前端认证状态：
 * - idle：尚未校验会话
 * - initializing：正在通过 /users/me 校验
 * - authenticating：正在登录
 * - authenticated：已有有效用户会话
 * - guest：未登录或会话已失效
 * - error：校验会话时发生非认证异常
 */
export const useAuthStore = defineStore('auth', () => {
  const user = ref(readCachedUser())
  const status = ref(user.value ? 'authenticated' : 'guest')
  const initialized = ref(false)
  const error = ref(null)

  let initializationPromise = null

  const isLoggedIn = computed(() => Boolean(user.value?.id))
  const isInitialized = computed(() => initialized.value)
  const isLoading = computed(
    () => status.value === 'initializing' || status.value === 'authenticating',
  )
  const currentUserId = computed(() => user.value?.id ?? null)
  const userName = computed(() => user.value?.name ?? '')
  const avatarUrl = computed(() => user.value?.avatarUrl ?? '')

  /**
   * 写入用户快照，并同步内存状态与本地缓存。
   *
   * @param {object} nextUser
   */
  function setUser(nextUser) {
    user.value = nextUser || null
    writeCachedUser(user.value)
    status.value = user.value?.id ? 'authenticated' : 'guest'
    error.value = null
  }

  /**
   * 清理当前用户状态。服务端 Session 是否失效由 logout 单独处理。
   */
  function clearAuth() {
    user.value = null
    status.value = 'guest'
    error.value = null
    initialized.value = true
    clearCachedUser()
  }

  /**
   * 判断给定 ID 是否为当前用户。
   *
   * @param {number|string|null|undefined} userId
   * @returns {boolean}
   */
  function isCurrentUser(userId) {
    return userId != null
      && currentUserId.value != null
      && String(userId) === String(currentUserId.value)
  }

  /**
   * 使用手机号和密码登录。Session Cookie 由浏览器自动保存。
   *
   * @param {{phone: string, password: string}} credentials
   * @returns {Promise<object>} 当前用户
   */
  async function login(credentials) {
    status.value = 'authenticating'
    error.value = null

    try {
      const response = await authApi.login(credentials)
      setUser(response.user)
      initialized.value = true
      return response.user
    } catch (loginError) {
      status.value = user.value ? 'authenticated' : 'guest'
      error.value = loginError
      throw loginError
    }
  }

  /**
   * 注册用户。后端注册成功只创建用户，不会自动建立 Session。
   *
   * @param {object} payload 注册参数
   * @returns {Promise<object>} 新用户
   */
  async function register(payload) {
    return authApi.register(payload)
  }

  /**
   * 校验或恢复当前服务端 Session。
   *
   * 路由守卫、应用启动和刷新页面时都应调用该方法。多个并发调用会复用同一个请求。
   *
   * @param {{force?: boolean}} [options]
   * @returns {Promise<boolean>}
   */
  async function initialize({ force = false } = {}) {
    if (initialized.value && !force) {
      return isLoggedIn.value
    }
    if (initializationPromise) {
      return initializationPromise
    }

    status.value = 'initializing'
    error.value = null

    initializationPromise = (async () => {
      try {
        const currentUser = await userApi.me()
        setUser(currentUser)
        initialized.value = true
        return true
      } catch (sessionError) {
        if (sessionError?.status === 401 || sessionError?.status === 403) {
          clearAuth()
          return false
        }

        // 后端不可达时保留缓存用于展示，但不把未知状态标记为已验证。
        status.value = user.value ? 'error' : 'guest'
        error.value = sessionError
        initialized.value = true
        return false
      } finally {
        initializationPromise = null
      }
    })()

    return initializationPromise
  }

  /**
   * 从后端刷新当前用户资料。
   *
   * @returns {Promise<object>}
   */
  async function refreshUser() {
    const currentUser = await userApi.me()
    setUser(currentUser)
    initialized.value = true
    return currentUser
  }

  /**
   * 更新当前用户资料。
   *
   * @param {{name?: string, avatarUrl?: string, schoolId?: number, studentId?: string}} payload
   * @returns {Promise<object>}
   */
  async function updateProfile(payload) {
    const updatedUser = await userApi.updateProfile(payload)
    setUser(updatedUser)
    return updatedUser
  }

  /**
   * 注销服务端 Session 并清理前端状态。即使请求失败，也保证本地退出。
   *
   * @returns {Promise<void>}
   */
  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // 网络异常或 Session 已失效时，仍然必须允许用户退出本地界面。
    } finally {
      clearAuth()
    }
  }

  /**
   * 注销账号并清理前端状态。
   *
   * @returns {Promise<void>}
   */
  async function cancelAccount() {
    await userApi.cancelAccount()
    clearAuth()
  }

  if (typeof window !== 'undefined') {
    window.addEventListener(AUTH_UNAUTHORIZED_EVENT, clearAuth)

    window.addEventListener('storage', (event) => {
      if (event.key !== AUTH_USER_STORAGE_KEY) return

      if (!event.newValue) {
        user.value = null
        status.value = 'guest'
        initialized.value = true
        return
      }

      user.value = readCachedUser()
      status.value = user.value ? 'authenticated' : 'guest'
      initialized.value = true
    })
  }

  return {
    user,
    status,
    initialized,
    error,
    isLoggedIn,
    isInitialized,
    isLoading,
    currentUserId,
    userName,
    avatarUrl,
    isCurrentUser,
    login,
    register,
    initialize,
    refreshUser,
    updateProfile,
    logout,
    cancelAccount,
    clearAuth,
    setUser,
  }
})
