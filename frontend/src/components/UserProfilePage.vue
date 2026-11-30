<!--
页面：个人主页 / 个人工作台
路由：/my/profile
定位：当前登录用户的私人工作台，与公开用户主页严格区分。

需要展示/交互：
1. 当前用户头像、用户名、学校、学号、信用分和平均评分。
2. 编辑资料、上传头像和注销账号。
3. 导航入口：我的需求、我的接单、会话中心、发布需求。
4. 可增加草稿数、进行中需求数、待确认接单数、未读会话数等总览组件。
5. 不展示“他人的公开主页”结构；注销账号需要二次确认并说明历史数据保留。

可能依赖接口：
GET /api/v1/users/me
PUT /api/v1/users/me
POST /api/v1/files/upload
DELETE /api/v1/users/me
GET /api/v1/acceptances/me
GET /api/v1/acceptances/publisher/me
GET /api/v1/conversations
-->
<template>
  <div />
</template>
