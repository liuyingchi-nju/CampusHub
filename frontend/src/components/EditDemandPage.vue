<!--
页面：编辑需求页
路由：/edit/demand/:id
定位：修改尚未进入接单流程的需求。

可编辑条件：
1. 当前用户是发布者。
2. 需求状态为草稿（0）或可接单（1）。
3. acceptedPerson 必须为 0；一旦有人接单就禁止修改。

需要展示/交互：
1. 表单字段与创建页保持一致并回填原数据。
2. 草稿可在保存后单独执行“发布”。
3. 已进入接单、完成、取消或过期的需求应只读并给出原因。
4. 保存和发布成功后刷新详情与列表缓存。

可能依赖接口：
GET /api/v1/demands/{demandId}
PUT /api/v1/demands/{demandId}
PATCH /api/v1/demands/{demandId}/publish
-->
<template>
  <div />
</template>
