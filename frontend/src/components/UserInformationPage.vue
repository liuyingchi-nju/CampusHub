<!--
页面：用户公开主页
路由：/user/:id
定位：展示其他用户时可见的公开信息和履约记录。

需要展示：
1. 用户名称、头像、学校、信用分、平均评分和注册时间。
2. 该用户作为接单者收到的评价列表、评分分布和近期履约情况。
3. 该用户的公开需求列表入口。
4. 不展示手机号、学号、账号状态、注销入口等敏感或私人信息。

注意：
1. 当前后端 UserResponse 仍包含手机号和学号，页面层不得直接展示这些字段。
2. 上传头像和注销账号只在 /my/profile 中提供。
3. 平均评分每天更新，因此页面需要注明“评分每日更新”。

可能依赖接口：
GET /api/v1/users/{userId}
GET /api/v1/users/{userId}/comments
GET /api/v1/demands?publisherId={userId}
-->
<template>
  <div />
</template>
