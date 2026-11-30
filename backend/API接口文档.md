# CampusHub 后端 API 文档

## 1. 基本信息

| 项目 | 说明 |
|---|---|
| 基础地址 | `http://localhost:8080` |
| API 前缀 | `/api/v1` |
| 数据格式 | `application/json; charset=utf-8` |
| 日期时间 | ISO 8601，例如 `2026-11-22T20:30:00` |
| 分页页码 | 从 `0` 开始 |
| 认证方式 | 登录后由后端设置 HttpOnly HTTP Session Cookie，浏览器自动携带 |

除以下接口外，所有业务接口都需要已登录的 HTTP Session：

- `POST /api/v1/auth/register`
- `POST /api/v1/auth/login`
- `POST /api/v1/auth/logout`
- `GET /api/v1/health`

## 2. 统一响应结构

成功响应：

```json
{
  "success": true,
  "code": 200,
  "message": "操作成功",
  "data": {},
  "timestamp": "2026-11-22T20:30:00"
}
```

失败响应：

```json
{
  "success": false,
  "code": 409,
  "message": "需求名额已满",
  "timestamp": "2026-11-22T20:30:00"
}
```

字段说明：

| 字段 | 类型 | 说明 |
|---|---|---|
| success | boolean | 请求是否成功 |
| code | integer | HTTP 状态码 |
| message | string | 结果说明 |
| data | any | 业务数据，错误响应或部分无数据操作中可能不返回 |
| timestamp | string | 服务端响应时间 |

通用 HTTP 状态码：

| 状态码 | 含义 |
|---:|---|
| 200 | 查询、更新、取消、归档等操作成功 |
| 201 | 创建成功 |
| 400 | 参数格式或内容校验失败 |
| 401 | 未登录、令牌无效或令牌过期 |
| 403 | 没有操作权限 |
| 404 | 资源不存在 |
| 409 | 状态冲突、重复接单、名额已满等 |
| 500 | 服务器内部错误 |

## 3. 分页响应

```json
{
  "content": [],
  "page": 0,
  "size": 10,
  "totalElements": 0,
  "totalPages": 0,
  "first": true,
  "last": true
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| content | array | 当前页数据 |
| page | integer | 当前页码，从 0 开始 |
| size | integer | 每页数量，最大 100 |
| totalElements | integer | 总记录数 |
| totalPages | integer | 总页数 |
| first | boolean | 是否第一页 |
| last | boolean | 是否最后一页 |

## 4. 状态枚举

### 4.1 用户状态

| 值 | 含义 |
|---:|---|
| 1 | 正常 |
| 2 | 禁用 |
| 3 | 注销 |

### 4.2 需求状态

| 值 | 含义 |
|---:|---|
| 0 | 草稿 |
| 1 | 可接单 |
| 2 | 进行中，不再接受新接单 |
| 3 | 已完成 |
| 4 | 已取消 |
| 5 | 已过期 |

### 4.3 接单状态

| 值 | 含义 |
|---:|---|
| 0 | 待确认 |
| 1 | 进行中 |
| 2 | 已完成 |
| 3 | 已取消 |
| 4 | 已过期 |

### 4.4 会话状态

| 枚举 | 值 | 含义 |
|---|---:|---|
| type | 1 | 需求群聊 |
| type | 2 | 需求内私聊 |
| status | 1 | 进行中 |
| status | 2 | 已完成 |
| status | 3 | 已归档 |

### 4.5 消息状态

| 枚举 | 值 | 含义 |
|---|---:|---|
| type | 1 | 文字消息 |
| type | 2 | 图片消息 |
| status | 1 | 正常 |
| status | 2 | 已撤回 |

消息不支持删除，撤回后记录、发送者和时间仍然保留，文字和图片内容不再返回。

## 5. 通用数据结构

### 5.1 UserResponse

| 字段 | 类型 | 说明 |
|---|---|---|
| id | long | 用户 ID |
| name | string | 用户名 |
| phone | string | 手机号 |
| schoolId | long/null | 学校 ID |
| studentId | string/null | 全局唯一学号 |
| creditScore | integer | 信用分 |
| ratingAvg | decimal | 平均评分，每日定时重算 |
| avatarUrl | string/null | 头像地址 |
| status | integer | 用户状态 |
| createdAt | datetime | 注册时间 |

### 5.2 DemandResponse

| 字段 | 类型 | 说明 |
|---|---|---|
| id | long | 需求 ID |
| publisherId | long | 发布者 ID |
| publisherName | string | 发布者名称 |
| status | integer | 需求状态 |
| title | string | 标题 |
| content | string | 正文 |
| picturesUrl | string[] | 图片地址列表 |
| scheduledTime | datetime/null | 需求进行时间 |
| schoolId | long | 学校 ID |
| category | string | 分类 |
| location | string/null | 地点 |
| deadline | datetime/null | 接取截止时间 |
| needPerson | integer | 需求人数 |
| acceptedPerson | integer | 已占用名额 |
| createdAt | datetime | 创建时间 |
| updatedAt | datetime | 更新时间 |

### 5.3 AcceptanceResponse

| 字段 | 类型 | 说明 |
|---|---|---|
| id | long | 接单 ID |
| demandId | long | 需求 ID |
| publisherId | long | 需求方 ID |
| acceptorId | long | 接单者 ID |
| acceptorName | string | 接单者名称 |
| status | integer | 接单状态 |
| acceptedAt | datetime | 接单时间 |
| confirmedAt | datetime/null | 需求方确认时间 |
| completedAt | datetime/null | 完成时间 |
| cancelledBy | long/null | 取消人 ID |
| cancelledAt | datetime/null | 取消时间 |
| cancelReason | string/null | 取消原因 |

### 5.4 MessageResponse

| 字段 | 类型 | 说明 |
|---|---|---|
| id | long | 消息 ID |
| conversationId | long | 会话 ID |
| senderId | long | 发送者 ID |
| senderName | string | 发送者名称 |
| type | integer | 消息类型 |
| content | string/null | 文字内容，撤回后为 null |
| pictureUrl | string/null | 图片地址，撤回后为 null |
| status | integer | 消息状态 |
| createdAt | datetime | 发送时间 |

### 5.5 ConversationResponse

| 字段 | 类型 | 说明 |
|---|---|---|
| id | long | 会话 ID |
| type | integer | 群聊或私聊 |
| demandId | long | 所属需求 ID |
| conversationKey | string | 会话唯一键 |
| status | integer | 会话状态 |
| lastMessage | MessageResponse/null | 最后一条消息 |
| lastMessageAt | datetime/null | 最后消息时间 |
| unreadCount | integer | 当前用户未读数 |
| createdAt | datetime | 创建时间 |
| members | array | 活跃成员列表 |

成员对象：

| 字段 | 类型 | 说明 |
|---|---|---|
| userId | long | 用户 ID |
| userName | string | 用户名 |
| role | integer | 1需求方，2接单者 |
| status | integer | 1活跃，2已退出 |
| unreadCount | integer/null | 仅返回当前用户自己的未读数 |

### 5.6 CommentResponse

| 字段 | 类型 | 说明 |
|---|---|---|
| id | long | 评价 ID |
| acceptanceId | long | 接单 ID |
| publisherId | long | 需求方评价人 ID |
| acceptorId | long | 接单者被评价人 ID |
| score | integer | 1 至 5 分 |
| content | string | 评价内容 |
| picturesUrl | string[] | 评价图片 |
| createdAt | datetime | 评价时间 |

## 6. API 接口

## 6.1 健康检查

### GET `/api/v1/health`

功能：检查服务是否已经启动。

认证：不需要。

输入：无。

返回值：

| 字段 | 类型 | 说明 |
|---|---|---|
| status | string | 固定为 `UP` |
| service | string | 服务名称 |
| time | datetime | 当前服务器时间 |

## 6.2 认证

### POST `/api/v1/auth/register`

功能：注册普通用户。

认证：不需要。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| name | string | 是 | 用户名，最长 64 |
| phone | string | 是 | 手机号，最长 20，全局唯一 |
| password | string | 是 | 6 至 64 位 |
| schoolId | long | 否 | 学校 ID |
| studentId | string | 否 | 全局唯一学号 |

返回：`UserResponse`，HTTP 201。

### POST `/api/v1/auth/login`

功能：登录并获取访问令牌。

认证：不需要。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| phone | string | 是 | 手机号 |
| password | string | 是 | 密码 |

返回：

| 字段 | 类型 | 说明 |
|---|---|---|
| user | UserResponse | 当前登录用户信息 |

登录成功后，后端写入 HttpOnly Session Cookie。前端不需要读取或手动发送 Cookie。

### POST `/api/v1/auth/logout`

功能：注销后端当前 Session 并删除登录状态。

认证：不需要；没有有效 Session 时同样可以调用。

输入：无。

返回：无 `data`，`message` 为“已退出登录”。

## 6.3 用户

### GET `/api/v1/users/me`

功能：获取当前登录用户资料。

输入：无。

返回：`UserResponse`。

### GET `/api/v1/users/{userId}`

功能：获取指定用户资料。

路径参数：

| 字段 | 类型 | 说明 |
|---|---|---|
| userId | long | 用户 ID |

返回：`UserResponse`。

### PUT `/api/v1/users/me`

功能：修改当前用户资料。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| name | string | 否 | 用户名 |
| avatarUrl | string | 否 | 头像地址 |
| schoolId | long | 否 | 学校 ID |
| studentId | string | 否 | 新的全局唯一学号 |

返回：更新后的 `UserResponse`。

### DELETE `/api/v1/users/me`

功能：注销当前账号。账号使用软删除，历史接单、消息和评价保留。

输入：无。

返回：无 `data`，`message` 为“账号已注销”。

## 6.4 需求

### GET `/api/v1/demands`

功能：分页查询和筛选需求。

查询参数：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| publisherId | long | 否 | 发布者 ID |
| schoolId | long | 否 | 学校 ID |
| category | string | 否 | 分类 |
| status | integer | 否 | 需求状态 |
| keyword | string | 否 | 标题或正文关键词 |
| page | integer | 否 | 页码，默认 0 |
| size | integer | 否 | 每页数量，默认 10，最大 100 |
| sortBy | string | 否 | `createdAt`、`updatedAt`、`deadline` |
| direction | string | 否 | `asc` 或 `desc` |

返回：`PageResponse<DemandResponse>`。

可见性规则：

- 他人发布的草稿不会出现在列表中。
- 查询自己的草稿时传入自己的 `publisherId`。

### GET `/api/v1/demands/{demandId}`

功能：获取需求详情。

路径参数：`demandId`。

返回：`DemandResponse`。

草稿仅发布者本人可以查看；其他用户访问他人的草稿时返回 404。

### POST `/api/v1/demands`

功能：创建需求。可创建草稿或直接发布。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| title | string | 是 | 标题，最长 120 |
| content | string | 是 | 正文 |
| picturesUrl | string[] | 否 | 图片地址 |
| scheduledTime | datetime | 否 | 需求进行时间 |
| schoolId | long | 是 | 学校 ID |
| category | string | 是 | 分类，最长 32 |
| location | string | 否 | 地点，最长 255 |
| deadline | datetime | 否 | 接取截止时间，必须晚于当前时间 |
| needPerson | integer | 是 | 需求人数，至少 1 |
| publishImmediately | boolean | 否 | 是否立即发布，默认 `true` |

返回：`DemandResponse`，HTTP 201。

### PUT `/api/v1/demands/{demandId}`

功能：修改草稿或尚未产生接单的可接单需求。

权限：需求发布者。

路径参数：`demandId`。

请求体：与 `POST /api/v1/demands` 相同。

返回：更新后的 `DemandResponse`。

### DELETE `/api/v1/demands/{demandId}`

功能：软删除没有接单记录的需求。

权限：需求发布者。

返回：无 `data`。

### PATCH `/api/v1/demands/{demandId}/publish`

功能：将草稿需求发布为可接单状态，并创建需求群聊。

权限：需求发布者。

输入：无请求体。

返回：发布后的 `DemandResponse`。

### PATCH `/api/v1/demands/{demandId}/cancel`

功能：取消需求。待确认和进行中的接单会同步取消，接单者可保留历史会话；该需求全部会话会归档。

权限：需求发布者。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| reason | string | 否 | 取消原因，最长 255 |

返回：取消后的 `DemandResponse`。

## 6.5 接单

### POST `/api/v1/demands/{demandId}/acceptances`

功能：当前用户接取需求。创建后状态为“待确认”，立即占用需求名额。

权限：任何可用用户，不能接取自己发布的需求。

限制：

- 需求必须为可接单状态。
- 不得超过接取截止时间。
- 不得超出需求人数。
- 同一用户对同一需求不能重复接单。

输入：无请求体。

返回：`AcceptanceResponse`，HTTP 201。

### GET `/api/v1/demands/{demandId}/acceptances`

功能：查看某个需求下的全部接单。

权限：该需求发布者。

返回：`AcceptanceResponse[]`。

### GET `/api/v1/acceptances/me`

功能：分页查看当前用户作为接单者的记录。

查询参数：`page`、`size`。

返回：`PageResponse<AcceptanceResponse>`。

### GET `/api/v1/acceptances/publisher/me`

功能：分页查看当前用户发布需求收到的全部接单。

查询参数：`page`、`size`。

返回：`PageResponse<AcceptanceResponse>`。

### GET `/api/v1/acceptances/{acceptanceId}`

功能：获取单条接单详情。

权限：该接单对应的需求发布者或接单者。

路径参数：`acceptanceId`。

返回：`AcceptanceResponse`。

### PATCH `/api/v1/acceptances/{acceptanceId}/confirm`

功能：需求方确认待确认接单。

权限：需求发布者。

输入：无请求体。

效果：

- 接单状态从 0 变为 1。
- 写入确认时间。
- 接单者加入需求群聊。

返回：确认后的 `AcceptanceResponse`。

### PATCH `/api/v1/acceptances/{acceptanceId}/cancel`

功能：需求方或接单者取消待确认/进行中的接单。

权限：该接单的需求方或接单者。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| reason | string | 否 | 取消原因，最长 255 |

效果：

- 接单状态变为 3。
- `accepted_person` 减 1。
- 未过截止时间时，需求在人数不足后恢复为可接单。
- 接单者退出需求群聊。

返回：取消后的 `AcceptanceResponse`。

### PATCH `/api/v1/acceptances/{acceptanceId}/complete`

功能：需求方确认接单完成。

权限：需求发布者。

输入：无请求体。

效果：

- 接单状态从 1 变为 2。
- 所有有效接单完成后，需求进入已完成状态。
- 需求下的群聊和私聊进入已完成状态，不能再发送新消息。

返回：完成后的 `AcceptanceResponse`。

## 6.6 会话

### GET `/api/v1/demands/{demandId}/conversations/group`

功能：获取当前用户参与的需求群聊。

权限：该需求的活跃会话成员。

路径参数：`demandId`。

返回：`ConversationResponse`。

### POST `/api/v1/demands/{demandId}/conversations/private`

功能：创建或获取需求内私聊。

规则：

- 私聊同时绑定需求和两个用户。
- 双方必须包含需求发布者。
- 另一位用户必须是该需求未取消、未过期的接单者。
- 同一用户对在同一需求下只有一个私聊。
- 同一用户对在不同需求下会创建不同私聊。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| otherUserId | long | 是 | 另一位参与用户 ID |

返回：`ConversationResponse`，HTTP 201。

### GET `/api/v1/conversations`

功能：分页获取当前用户作为活跃成员参与的会话。

查询参数：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| page | integer | 否 | 默认 0 |
| size | integer | 否 | 默认 10，最大 100 |

返回：`PageResponse<ConversationResponse>`。

### GET `/api/v1/conversations/{conversationId}`

功能：获取会话详情与活跃成员。

权限：会话活跃成员。

返回：`ConversationResponse`。

### PATCH `/api/v1/conversations/{conversationId}/read`

功能：把当前用户在该会话中的未读数清零。

权限：会话活跃成员。

输入：无请求体。

返回：

| 字段 | 类型 | 说明 |
|---|---|---|
| userId | long | 当前用户 ID |
| userName | string | 用户名 |
| role | integer | 成员角色 |
| status | integer | 成员状态 |
| unreadCount | integer | 固定为 0 |

### PATCH `/api/v1/conversations/{conversationId}/archive`

功能：归档会话。

权限：

- 需求群聊：仅需求发布者。
- 私聊：任一私聊参与方。

输入：无请求体。

返回：归档后的 `ConversationResponse`。

## 6.7 消息

### GET `/api/v1/conversations/{conversationId}/messages`

功能：分页获取会话消息，按发送时间倒序。

权限：会话活跃成员。

查询参数：`page`、`size`。

返回：`PageResponse<MessageResponse>`。

### POST `/api/v1/conversations/{conversationId}/messages`

功能：发送文字或图片消息。

权限：会话活跃成员，会话必须为进行中状态。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| type | integer | 是 | 1文字，2图片 |
| content | string | 条件必填 | 文字消息必填 |
| pictureUrl | string | 条件必填 | 图片消息必填 |

效果：

- 更新会话的 `last_msg_id` 和 `last_msg_at`。
- 其他活跃成员的 `unread_count` 增加 1。
- 发送者自己的未读数不变。

返回：`MessageResponse`，HTTP 201。

### PATCH `/api/v1/messages/{messageId}/withdraw`

功能：撤回自己发送的消息。

权限：消息发送者。

输入：无请求体。

返回：`MessageResponse`，`status` 为 2，文字和图片内容为 `null`。

系统中不存在消息删除接口。

## 6.8 评价

### POST `/api/v1/acceptances/{acceptanceId}/comments`

功能：需求方评价已完成的接单者。

权限：该接单对应需求的发布者。

限制：

- 接单状态必须为已完成。
- 每条接单只能评价一次。
- 只支持需求方评价接单者，不支持反向评价。

请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| score | integer | 是 | 1 至 5 分 |
| content | string | 是 | 评价内容 |
| picturesUrl | string[] | 否 | 评价图片 |

返回：`CommentResponse`，HTTP 201。

### GET `/api/v1/users/{userId}/comments`

功能：分页获取用户作为接单者收到的评价。

查询参数：`page`、`size`。

返回：`PageResponse<CommentResponse>`。

### GET `/api/v1/comments/{commentId}`

功能：获取单条评价。

返回：`CommentResponse`。

评分更新：

- `user.rating_avg` 每天定时根据已完成接单对应的评价重新计算。
- 没有有效评价时更新为 `0.00`。

## 6.9 文件上传

### POST `/api/v1/files/upload`

功能：上传一张图片。

请求格式：`multipart/form-data`。

参数：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| file | file | 是 | jpg、jpeg、png、gif 或 webp 图片 |

限制：

- 单文件最大 10 MB。
- 请求总大小最大 50 MB。
- 仅允许 `image/*` 类型。

返回：

| 字段 | 类型 | 说明 |
|---|---|---|
| url | string | 图片访问地址，例如 `/api/files/xxx.png` |

HTTP 状态码：201。
