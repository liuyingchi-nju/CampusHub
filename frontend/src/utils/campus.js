export const campusOptions = Object.freeze([
  { value: 1, label: '鼓楼校区' },
  { value: 2, label: '仙林校区' },
  { value: 3, label: '苏州校区' },
  { value: 4, label: '浦口校区' },
])

export function campusLabel(value) {
  return campusOptions.find((campus) => campus.value === Number(value))?.label || '未选择校区'
}

export function isCampusId(value) {
  return campusOptions.some((campus) => campus.value === Number(value))
}
