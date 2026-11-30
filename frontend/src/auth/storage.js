export const AUTH_USER_STORAGE_KEY = 'campushub.auth.user'
export const AUTH_UNAUTHORIZED_EVENT = 'auth:unauthorized'

/**
 * 获取浏览器本地存储，兼容非浏览器测试环境。
 *
 * @returns {Storage|null}
 */
function getStorage() {
  if (typeof window === 'undefined') return null

  try {
    return window.localStorage
  } catch {
    return null
  }
}

/**
 * 读取缓存的登录用户资料。该缓存只用于页面快速恢复展示，真实登录状态仍需通过
 * GET /users/me 校验。
 *
 * @returns {object|null}
 */
export function readCachedUser() {
  const storage = getStorage()
  if (!storage) return null

  try {
    const value = JSON.parse(storage.getItem(AUTH_USER_STORAGE_KEY) || 'null')
    return value && typeof value === 'object' ? value : null
  } catch {
    storage.removeItem(AUTH_USER_STORAGE_KEY)
    return null
  }
}

/**
 * 保存当前用户资料快照。
 *
 * @param {object|null} user
 */
export function writeCachedUser(user) {
  const storage = getStorage()
  if (!storage) return

  if (user) {
    storage.setItem(AUTH_USER_STORAGE_KEY, JSON.stringify(user))
  } else {
    storage.removeItem(AUTH_USER_STORAGE_KEY)
  }
}

/**
 * 删除本地用户缓存。不会影响服务端 Session。
 */
export function clearCachedUser() {
  getStorage()?.removeItem(AUTH_USER_STORAGE_KEY)
}

/**
 * 广播登录失效事件，由 Auth Store 和 Router 响应。
 */
export function emitUnauthorized() {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent(AUTH_UNAUTHORIZED_EVENT))
  }
}
