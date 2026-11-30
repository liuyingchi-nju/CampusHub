<!--
页面：我的接单
路由：/my/acceptances
定位：同时管理“我接取的需求”和“我发布需求收到的接单”。

需要展示/交互：
1. 使用标签页区分“我接取的”和“我收到的”。
2. 支持按接单状态、页码和每页数量查询；后端当前固定按接单时间倒序。
3. 列表显示需求 ID、双方信息、接单状态、接单/确认/完成/取消时间。
4. 点击记录进入接单详情。
5. “我收到的”用于集中处理待确认、进行中和已完成的接单。

可能依赖接口：
GET /api/v1/acceptances/me
GET /api/v1/acceptances/publisher/me
GET /api/v1/acceptances/{acceptanceId}
-->
<template>
  <div />
</template>
