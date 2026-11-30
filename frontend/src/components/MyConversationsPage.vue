<!--
页面：会话中心
路由：/my/conversations 或 /my/conversations/:conversationId?
定位：集中展示需求群聊和需求内私聊，并提供聊天面板。

需要展示/交互：
1. 群聊和私聊都属于同一会话列表，不单独拆分页面。
2. 列表按最后消息时间倒序，而不是群聊固定在前；显示类型、需求、成员和最后消息。
3. 用状态色或标签区分进行中、已完成、已归档会话。
4. 进入会话时调用已读接口，把当前用户 unreadCount 清零。
5. 发送文字或图片后，更新最后消息和本地未读数；当前没有 WebSocket，
   需要通过刷新或定时查询同步其他用户的新消息。
6. 消息只允许撤回，不提供删除；已完成/已归档会话只读展示历史。
7. 移动端采用“列表→聊天”两级页面，桌面端可采用左侧列表、右侧聊天布局。

可能依赖接口：
GET /api/v1/conversations
GET /api/v1/conversations/{conversationId}
GET /api/v1/conversations/{conversationId}/messages
POST /api/v1/conversations/{conversationId}/messages
PATCH /api/v1/conversations/{conversationId}/read
PATCH /api/v1/conversations/{conversationId}/archive
PATCH /api/v1/messages/{messageId}/withdraw
-->
<template>
  <div />
</template>
