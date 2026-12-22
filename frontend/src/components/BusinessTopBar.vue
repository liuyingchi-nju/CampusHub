<script setup>
import { ChevronLeftIcon } from 'tdesign-icons-vue-next'
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'

import AppFeedbackDialog from './AppFeedbackDialog.vue'
import BrandLogo from './BrandLogo.vue'

defineProps({
  backTo: { type: [Object, String], required: true },
  backLabel: { type: String, default: '返回' },
})

const route = useRoute()
const helpVisible = ref(false)

const guides = {
  createDemand: {
    heading: '发布请求指引',
    intro: '信息越清楚，其他同学越容易判断自己是否适合提供帮助。',
    items: [
      '标题直接说明需要什么帮助，说明中写清交付方式和时间要求。',
      '请求类型、需要人数和校区为必填项，时间和地点可以协商。',
      '填写中的请求可以先保存到草稿箱，之后继续编辑。',
    ],
  },
  editDemand: {
    heading: '编辑请求指引',
    intro: '尚未进入互助流程的请求可以继续修改。',
    items: [
      '草稿可以分次填写，正式发布前需要补齐全部必填项。',
      '已公开的请求修改后会保留当前状态，已进入互助流程后不能编辑。',
      '修改完成后可以直接保存，草稿也可以选择保存并发布。',
    ],
  },
  search: {
    heading: '搜索请求帮助',
    intro: '这里展示与搜索关键词相关的公开互助请求。',
    items: [
      '可以通过顶部搜索或首页搜索查找请求标题、说明和地点。',
      '搜索结果只包含已经公开且未进入草稿状态的请求。',
      '打开请求卡片可以查看完整说明并决定是否参加互助。',
    ],
  },
  demandDetail: {
    heading: '请求详情帮助',
    intro: '在这里查看请求信息、互助进度和参与同学。',
    items: [
      '具有参加名额且尚未截止的公开请求可以申请参加互助。',
      '发起人可以在请求尚未结束时编辑或取消请求。',
      '与参与同学的沟通和进度会在互助详情及站内消息中同步。',
    ],
  },
  acceptanceDetail: {
    heading: '互助详情帮助',
    intro: '这里展示一次互助从参与、确认到完成的进度。',
    items: [
      '待确认的互助由发起人确认参加，双方都可以取消。',
      '进行中的互助由发起人确认完成，完成后可以查看评价。',
      '互助结束后历史记录仍会保留，但不能继续操作。',
    ],
  },
  userProfile: {
    heading: '个人主页帮助',
    intro: '这里集中管理个人资料、常用入口和账号操作。',
    items: [
      '可以修改昵称、校区、学号并上传头像。',
      '信用积分和平均评分由平台记录每日更新。',
      '退出登录和注销账号入口位于页面最下方。',
    ],
  },
  userInformation: {
    heading: '用户主页帮助',
    intro: '这里展示同学的公开资料、近期评价和正在发布的请求。',
    items: [
      '公开主页只展示校园身份、信用与评价等公开信息。',
      '可以通过正在发布的请求继续查看详情。',
      '评价由完成互助的同学提交，评分每日更新。',
    ],
  },
}

const fallbackGuide = {
  heading: '使用帮助',
  intro: 'CampusHub 帮助同学发布请求、参加互助并完成评价。',
  items: ['按页面提示填写信息，必要时返回上一级继续操作。'],
}
const guide = computed(() => guides[route.name] || fallbackGuide)
</script>

<template>
  <div class="business-topbar">
    <RouterLink :to="{ name: 'home' }" class="business-brand" aria-label="CampusHub 互助广场">
      <BrandLogo :size="42" />
    </RouterLink>
    <div class="business-actions">
      <button type="button" class="business-help" @click="helpVisible = true">帮助中心</button>
      <RouterLink :to="backTo" class="business-back">
        <ChevronLeftIcon />
        {{ backLabel }}
      </RouterLink>
    </div>
    <AppFeedbackDialog
      :visible="helpVisible"
      title="帮助中心"
      :heading="guide.heading"
      :message="guide.intro"
      confirm-text="我知道了"
      :show-cancel="false"
      @confirm="helpVisible = false"
    >
      <ul class="help-list">
        <li v-for="item in guide.items" :key="item">{{ item }}</li>
      </ul>
    </AppFeedbackDialog>
  </div>
</template>

<style scoped>
.business-topbar {
  width: min(calc(100% - 40px), 1240px);
  height: 76px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 26px;
}

.business-brand {
  min-width: 0;
  display: inline-flex;
  align-items: center;
  color: var(--app-text);
}

.business-brand :deep(.brand-logo-copy strong) {
  font-size: 19px;
}

.business-actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
}

.business-help,
.business-back {
  min-height: 36px;
  padding: 6px 11px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  border-radius: 8px;
  color: #526174;
  background: transparent;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
  line-height: 1.3;
  white-space: nowrap;
  transition: color 0.16s ease, background-color 0.16s ease;
}

.business-help:hover {
  color: var(--app-primary);
  background: var(--app-primary-soft);
}

.business-back {
  color: var(--app-primary);
}

.business-back:hover {
  background: var(--app-primary-soft);
}

.business-back svg {
  width: 15px;
  height: 15px;
  display: block;
  flex: none;
}

.help-list {
  margin: 0;
  padding-left: 18px;
  display: grid;
  gap: 7px;
  color: #52647a;
  font-size: 13px;
  line-height: 1.65;
}

@media (max-width: 520px) {
  .business-topbar {
    gap: 8px;
  }

  .business-brand :deep(.brand-logo) {
    gap: 6px;
  }

  .business-brand :deep(.brand-logo-copy strong) {
    font-size: 15px;
  }

  .business-actions {
    gap: 2px;
  }

  .business-help,
  .business-back {
    padding-inline: 6px;
    font-size: 12px;
  }
}

@media (max-width: 760px) {
  .business-topbar {
    width: calc(100% - 28px);
    height: 68px;
    gap: 10px;
  }

  .business-brand :deep(.brand-logo img) {
    width: 36px;
    height: 36px;
  }
}
</style>
