<!--
页面：接单详情页
路由：/acceptance/:id
定位：展示一次接单关系，并按“需求方/接单者”身份提供不同操作。

可见权限：仅该接单的需求方和接单者可以访问。

状态与按钮：
1. 待确认（0）：需求方可确认；双方可取消；可进入私聊。
2. 进行中（1）：需求方可确认完成；双方可取消；可进入需求群聊和私聊。
3. 已完成（2）：需求方可以提交一次评价；群聊和私聊转为历史只读。
4. 已取消（3）或已过期（4）：只读展示原因和时间，不允许恢复。

页面内容：
1. 需求摘要、接单双方、接单时间、确认时间、完成/取消信息。
2. 明显展示当前状态和下一步可用操作。
3. 同一需求的所有接单者共用该需求的群聊；一对一沟通进入按需求绑定的私聊。
4. 不展示“所有未完成状态都可取消”的错误规则，已完成接单不能取消。

可能依赖接口：
GET /api/v1/acceptances/{acceptanceId}
PATCH /api/v1/acceptances/{acceptanceId}/confirm
PATCH /api/v1/acceptances/{acceptanceId}/complete
PATCH /api/v1/acceptances/{acceptanceId}/cancel
POST /api/v1/acceptances/{acceptanceId}/comments
GET /api/v1/demands/{demandId}/conversations/group
POST /api/v1/demands/{demandId}/conversations/private
-->
<template>
  <div />
</template>
