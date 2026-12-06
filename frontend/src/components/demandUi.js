import { STATUS } from '../api'

export const demandStatus = STATUS.demand
export const demandLabels = ['草稿', '可接单', '进行中', '已完成', '已取消', '已过期']
export const acceptanceLabels = ['待确认', '进行中', '已完成', '已取消', '已过期']
export const categories = ['跑腿代办', '学习互助', '活动组队', '物品借用', '其他']

export function canEditDemand(demand) {
  return [demandStatus.DRAFT, demandStatus.OPEN].includes(demand.status)
    && demand.acceptedPerson === 0
}

export function formatTime(value, fallback = '未设置') {
  if (!value) return fallback
  return value.replace('T', ' ').slice(0, 16)
}

export function isPast(value) {
  return Boolean(value) && new Date(value).getTime() <= Date.now()
}
