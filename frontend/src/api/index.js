import axios from 'axios'

import { emitUnauthorized } from '../auth/storage'

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL?.replace(/\/$/, '') || '/api/v1'

/**
 * 后端业务状态码。页面展示文案时应使用这里的常量，避免散落魔法数字。
 */
export const STATUS = Object.freeze({
  user: Object.freeze({
    NORMAL: 1,
    DISABLED: 2,
    CANCELLED: 3,
  }),
  demand: Object.freeze({
    DRAFT: 0,
    OPEN: 1,
    IN_PROGRESS: 2,
    COMPLETED: 3,
    CANCELLED: 4,
    EXPIRED: 5,
  }),
  acceptance: Object.freeze({
    PENDING: 0,
    IN_PROGRESS: 1,
    COMPLETED: 2,
    CANCELLED: 3,
    EXPIRED: 4,
  }),
  conversation: Object.freeze({
    GROUP: 1,
    PRIVATE: 2,
  }),
  conversationState: Object.freeze({
    ACTIVE: 1,
    COMPLETED: 2,
    ARCHIVED: 3,
  }),
  message: Object.freeze({
    TEXT: 1,
    IMAGE: 2,
  }),
  messageState: Object.freeze({
    NORMAL: 1,
    WITHDRAWN: 2,
  }),
})

/**
 * 将 Axios 和后端错误转换为稳定、可展示的错误对象。
 */
export class ApiError extends Error {
  /**
   * @param {string} message 用户可读错误信息
   * @param {object} [options]
   * @param {number} [options.status] HTTP 状态码
   * @param {number} [options.code] 后端业务码
   * @param {unknown} [options.details] 后端返回的原始数据
   * @param {unknown} [options.cause] 原始异常
   */
  constructor(message, { status = 0, code = status, details = null, cause = null } = {}) {
    super(message, { cause })
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
  }
}

/**
 * 将后端返回的提示转换为更符合前端场景的表达。
 *
 * @param {string} message 原始提示
 * @returns {string} 面向用户的提示
 */
function friendlyMessage(message) {
  const text = String(message || '').trim()
  if (!text) return text
  if (/^参数 .+ 格式不正确$/.test(text)) return '填写内容格式不正确'
  return text
    .replaceAll('服务器内部错误', '服务暂时出了点问题，请稍后重试')
    .replaceAll('请求体格式不正确', '提交内容格式不正确')
    .replaceAll('取消接单', '退出互助')
    .replaceAll('确认接单', '确认参加')
    .replaceAll('接单截止时间', '报名截止时间')
    .replaceAll('接单截止', '报名截止')
    .replaceAll('接单记录', '互助记录')
    .replaceAll('接单详情', '互助详情')
    .replaceAll('接单成功', '已参加互助')
    .replaceAll('接单', '互助')
    .replaceAll('接取', '参加')
    .replaceAll('需求发布者', '发起人')
    .replaceAll('发布者', '发起人')
    .replaceAll('需求方', '发起人')
    .replaceAll('需求', '请求')
    .replaceAll('响应', '参加')
    .replaceAll('会话', '对话')
}

const http = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  withCredentials: true,
  headers: {
    Accept: 'application/json',
  },
})

/**
 * 删除查询参数中的空值，避免把 undefined、null 和空字符串发给后端。
 *
 * @param {Record<string, unknown>} params 原始查询参数
 * @returns {Record<string, unknown>} 可发送的查询参数
 */
export function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, value]) => {
      if (value === undefined || value === null) return false
      return typeof value !== 'string' || value.trim() !== ''
    }),
  )
}

/**
 * 合并 Axios 配置与查询参数。
 *
 * @param {import('axios').AxiosRequestConfig} config 原始请求配置
 * @param {Record<string, unknown>} params 查询参数
 * @returns {import('axios').AxiosRequestConfig}
 */
function withParams(config, params) {
  return {
    ...config,
    params: cleanParams({
      ...config?.params,
      ...params,
    }),
  }
}

http.interceptors.response.use(
  (response) => {
    const payload = response.data

    if (payload && payload.success === false) {
      return Promise.reject(
        new ApiError(friendlyMessage(payload.message) || '操作没有成功，请稍后重试', {
          status: response.status,
          code: payload.code,
          details: payload,
        }),
      )
    }

    // 所有业务接口统一返回 ApiResponse，页面层只接收 data。
    return payload && 'data' in payload ? payload.data : payload
  },
  (error) => {
    if (axios.isCancel(error)) {
      return Promise.reject(
        new ApiError('请求已取消', {
          status: 0,
          code: 'REQUEST_CANCELLED',
          cause: error,
        }),
      )
    }

    const status = error.response?.status || 0
    const payload = error.response?.data
    let message = payload?.message

    if (!message && error.code === 'ECONNABORTED') {
      message = '网络响应超时，请稍后重试'
    }
    if (!message && !error.response) {
      message = '暂时无法连接服务，请检查网络后重试'
    }
    if (!message) {
      message = '操作没有成功，请稍后重试'
    }
    if (status === 401) {
      emitUnauthorized()
    }

    return Promise.reject(
      new ApiError(friendlyMessage(message), {
        status,
        code: payload?.code ?? status,
        details: payload,
        cause: error,
      }),
    )
  },
)

/**
 * 底层 Axios 实例。业务页面通常应使用下方分组 API。
 */
export { http as apiClient }

/**
 * 认证接口。
 */
export const authApi = Object.freeze({
  /**
   * @param {{name: string, phone: string, password: string, schoolId?: number, studentId?: string}} payload
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  register(payload, config = {}) {
    return http.post('/auth/register', payload, config)
  },

  /**
   * @param {{phone: string, password: string}} payload
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  login(payload, config = {}) {
    return http.post('/auth/login', payload, config)
  },

  /**
   * 注销后端当前 HTTP Session。
   *
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  logout(config = {}) {
    return http.post('/auth/logout', null, config)
  },
})

/**
 * 用户资料接口。
 */
export const userApi = Object.freeze({
  /**
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  me(config = {}) {
    return http.get('/users/me', config)
  },

  /**
   * @param {number|string} userId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  get(userId, config = {}) {
    return http.get(`/users/${userId}`, config)
  },

  /**
   * @param {{name?: string, avatarUrl?: string, schoolId?: number, studentId?: string}} payload
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  updateProfile(payload, config = {}) {
    return http.put('/users/me', payload, config)
  },

  /**
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  cancelAccount(config = {}) {
    return http.delete('/users/me', config)
  },
})

/**
 * 需求接口。
 */
export const demandApi = Object.freeze({
  /**
   * @param {Record<string, unknown>} [query] 支持 publisherId、schoolId、category、status、keyword、page、size、sortBy、direction
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  list(query = {}, config = {}) {
    return http.get('/demands', withParams(config, query))
  },

  /**
   * @param {number|string} demandId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  get(demandId, config = {}) {
    return http.get(`/demands/${demandId}`, config)
  },

  /**
   * @param {object} payload 与后端 DemandRequest 对齐
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  create(payload, config = {}) {
    return http.post('/demands', payload, config)
  },

  /**
   * @param {number|string} demandId
   * @param {object} payload 与后端 DemandRequest 对齐
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  update(demandId, payload, config = {}) {
    return http.put(`/demands/${demandId}`, payload, config)
  },

  /**
   * @param {number|string} demandId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  remove(demandId, config = {}) {
    return http.delete(`/demands/${demandId}`, config)
  },

  /**
   * @param {number|string} demandId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  publish(demandId, config = {}) {
    return http.patch(`/demands/${demandId}/publish`, null, config)
  },

  /**
   * @param {number|string} demandId
   * @param {string} [reason]
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  cancel(demandId, reason, config = {}) {
    return http.patch(`/demands/${demandId}/cancel`, { reason }, config)
  },

  /**
   * @param {number|string} demandId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  accept(demandId, config = {}) {
    return http.post(`/demands/${demandId}/acceptances`, null, config)
  },

  /**
   * @param {number|string} demandId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  listAcceptances(demandId, config = {}) {
    return http.get(`/demands/${demandId}/acceptances`, config)
  },

  /**
   * @param {number|string} demandId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  getGroupConversation(demandId, config = {}) {
    return http.get(`/demands/${demandId}/conversations/group`, config)
  },

  /**
   * @param {number|string} demandId
   * @param {number|string} otherUserId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  createPrivateConversation(demandId, otherUserId, config = {}) {
    return http.post(
      `/demands/${demandId}/conversations/private`,
      { otherUserId },
      config,
    )
  },
})

/**
 * 接单接口。
 */
export const acceptanceApi = Object.freeze({
  /**
   * @param {Record<string, unknown>} [query] 支持 page、size
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  mine(query = {}, config = {}) {
    return http.get('/acceptances/me', withParams(config, query))
  },

  /**
   * @param {Record<string, unknown>} [query] 支持 page、size
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  published(query = {}, config = {}) {
    return http.get('/acceptances/publisher/me', withParams(config, query))
  },

  /**
   * @param {number|string} acceptanceId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  get(acceptanceId, config = {}) {
    return http.get(`/acceptances/${acceptanceId}`, config)
  },

  /**
   * @param {number|string} acceptanceId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  confirm(acceptanceId, config = {}) {
    return http.patch(`/acceptances/${acceptanceId}/confirm`, null, config)
  },

  /**
   * @param {number|string} acceptanceId
   * @param {string} [reason]
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  cancel(acceptanceId, reason, config = {}) {
    return http.patch(`/acceptances/${acceptanceId}/cancel`, { reason }, config)
  },

  /**
   * @param {number|string} acceptanceId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  complete(acceptanceId, config = {}) {
    return http.patch(`/acceptances/${acceptanceId}/complete`, null, config)
  },
})

/**
 * 会话接口。
 */
export const conversationApi = Object.freeze({
  /**
   * @param {Record<string, unknown>} [query] 支持 page、size
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  list(query = {}, config = {}) {
    return http.get('/conversations', withParams(config, query))
  },

  /**
   * @param {number|string} conversationId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  get(conversationId, config = {}) {
    return http.get(`/conversations/${conversationId}`, config)
  },

  /**
   * @param {number|string} conversationId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  markRead(conversationId, config = {}) {
    return http.patch(`/conversations/${conversationId}/read`, null, config)
  },

  /**
   * @param {number|string} conversationId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  archive(conversationId, config = {}) {
    return http.patch(`/conversations/${conversationId}/archive`, null, config)
  },
})

/**
 * 消息接口。
 */
export const messageApi = Object.freeze({
  /**
   * @param {number|string} conversationId
   * @param {Record<string, unknown>} [query] 支持 page、size
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  list(conversationId, query = {}, config = {}) {
    return http.get(
      `/conversations/${conversationId}/messages`,
      withParams(config, query),
    )
  },

  /**
   * @param {number|string} conversationId
   * @param {{type: number, content?: string, pictureUrl?: string}} payload
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  send(conversationId, payload, config = {}) {
    return http.post(
      `/conversations/${conversationId}/messages`,
      payload,
      config,
    )
  },

  /**
   * 发送文字消息。
   *
   * @param {number|string} conversationId
   * @param {string} content
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  sendText(conversationId, content, config = {}) {
    return http.post(
      `/conversations/${conversationId}/messages`,
      { type: STATUS.message.TEXT, content },
      config,
    )
  },

  /**
   * 发送图片消息。
   *
   * @param {number|string} conversationId
   * @param {string} pictureUrl
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  sendImage(conversationId, pictureUrl, config = {}) {
    return http.post(
      `/conversations/${conversationId}/messages`,
      { type: STATUS.message.IMAGE, pictureUrl },
      config,
    )
  },

  /**
   * @param {number|string} messageId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  withdraw(messageId, config = {}) {
    return http.patch(`/messages/${messageId}/withdraw`, null, config)
  },
})

/**
 * 评价接口。
 */
export const commentApi = Object.freeze({
  /**
   * @param {number|string} acceptanceId
   * @param {{score: number, content: string, picturesUrl?: string[]}} payload
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  create(acceptanceId, payload, config = {}) {
    return http.post(`/acceptances/${acceptanceId}/comments`, payload, config)
  },

  /**
   * @param {number|string} userId
   * @param {Record<string, unknown>} [query] 支持 page、size
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  received(userId, query = {}, config = {}) {
    return http.get(`/users/${userId}/comments`, withParams(config, query))
  },

  /**
   * @param {number|string} commentId
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  get(commentId, config = {}) {
    return http.get(`/comments/${commentId}`, config)
  },
})

/**
 * 文件接口。
 */
export const fileApi = Object.freeze({
  /**
   * @param {File|Blob} file
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  uploadImage(file, config = {}) {
    const formData = new FormData()
    formData.append('file', file)
    return http.post('/files/upload', formData, config)
  },
})

/**
 * 健康检查接口。
 */
export const healthApi = Object.freeze({
  /**
   * @param {import('axios').AxiosRequestConfig} [config]
   */
  check(config = {}) {
    return http.get('/health', config)
  },
})

const api = Object.freeze({
  auth: authApi,
  users: userApi,
  demands: demandApi,
  acceptances: acceptanceApi,
  conversations: conversationApi,
  messages: messageApi,
  comments: commentApi,
  files: fileApi,
  health: healthApi,
})

export default api
