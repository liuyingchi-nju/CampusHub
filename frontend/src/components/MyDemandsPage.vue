<!--
页面：我的需求
路由：/my/demands
定位：管理当前用户发布的全部需求，包括草稿和已结束需求。

需要展示/交互：
1. 默认只请求 publisherId=当前用户，确保草稿可见。
2. 支持按关键词、分类、状态、截止时间和更新时间筛选，并支持分页排序。
3. 草稿显示“编辑”“发布”“删除”；可接单且无人接单时允许编辑和取消。
4. 进行中显示接单进度；已完成、已取消、已过期展示历史状态。
5. 点击需求进入详情，点击接单数量或管理入口进入需求下的接单列表。
6. 删除是软删除；一旦存在接单记录，必须禁止删除。

可能依赖接口：
GET /api/v1/demands?publisherId={currentUserId}
PUT /api/v1/demands/{demandId}
DELETE /api/v1/demands/{demandId}
PATCH /api/v1/demands/{demandId}/publish
PATCH /api/v1/demands/{demandId}/cancel
GET /api/v1/demands/{demandId}/acceptances
-->
<template>
  <div />
</template>
