<!--
页面：需求详情页
路由：/demand/:id
定位：展示需求完整信息和发布者公开信息，并根据当前用户身份提供操作。

需要展示：
1. 标题、正文、图片、分类、地点、学校、需求时间、截止时间、人数和状态。
2. 发布者名称、头像、信用分和平均评分，以及公开主页入口。
3. 已接单人数与剩余名额。

需要交互：
1. 可接单且当前用户不是发布者时，提供“接取需求”。
2. 发布者可以查看接单列表、发布草稿、编辑或取消需求。
3. 活跃会话成员可以进入需求群聊；发布者和接单者可创建或进入私聊。
4. 草稿仅发布者可见；已完成、已取消、已过期需求只展示历史信息。

可能依赖接口：
GET /api/v1/demands/{demandId}
POST /api/v1/demands/{demandId}/acceptances
GET /api/v1/demands/{demandId}/acceptances
PATCH /api/v1/demands/{demandId}/publish
PATCH /api/v1/demands/{demandId}/cancel
GET /api/v1/demands/{demandId}/conversations/group
POST /api/v1/demands/{demandId}/conversations/private
-->
<template>
  <div />
</template>
