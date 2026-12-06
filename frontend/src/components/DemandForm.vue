<script setup>
import { computed, nextTick, reactive, ref } from 'vue'
import { categories, formatTime } from './demandUi'
import { fileApi } from '../api'

const props = defineProps({
  initial: { type: Object, default: () => ({}) },
  mode: { type: String, required: true },
  readonly: Boolean,
  busy: Boolean,
})
const emit = defineEmits(['save', 'dirty'])
const fields = [
  { key: 'title', label: '需求标题', required: true, max: 120, wide: true, placeholder: '例如：周五晚帮忙取一份快递' },
  { key: 'content', label: '需求说明', required: true, wide: true, placeholder: '描述需要对方做什么，以及约定的完成方式。' },
  { key: 'category', label: '需求分类', required: true, max: 32 },
  { key: 'needPerson', label: '需求人数', required: true, type: 'number' },
  { key: 'schoolId', label: '学校 ID', required: true, type: 'number' },
  { key: 'location', label: '地点', max: 255, placeholder: '例如：仙林校区一食堂' },
  { key: 'scheduledTime', label: '需求进行时间', type: 'datetime-local' },
  { key: 'deadline', label: '接单截止时间', type: 'datetime-local' },
]
const form = reactive(Object.fromEntries(fields.map(({ key, type }) => {
  const value = props.initial[key] ?? (key === 'needPerson' ? 1 : '')
  return [key, type === 'datetime-local' && value ? value.slice(0, 16) : value]
})))
const pictures = ref([...(props.initial.picturesUrl ?? [])])
const errors = ref({})
const uploadError = ref('')
const uploading = ref(false)
const formElement = ref(null)
const blocked = computed(() => props.busy || uploading.value)
const categoryOptions = computed(() => [...new Set([...categories, props.initial.category].filter(Boolean))])
const customCategoryOption = {}
const usingCustomCategory = ref(false)
const categoryChoice = computed({
  get: () => usingCustomCategory.value ? customCategoryOption : form.category,
  set: (choice) => {
    usingCustomCategory.value = choice === customCategoryOption
    form.category = usingCustomCategory.value ? '' : choice
    updateField('category')
  },
})

function updateField(key) {
  delete errors.value[key]
  emit('dirty')
}

async function upload(event) {
  const files = Array.from(event.target.files)
  event.target.value = ''
  uploadError.value = ''
  uploading.value = true
  try {
    for (const file of files) {
      if (!file.type.startsWith('image/') || file.size > 10 * 1024 * 1024) {
        uploadError.value = '请选择 10 MB 以内的图片。'
        continue
      }
      try {
        const result = await fileApi.uploadImage(file)
        pictures.value.push(result.url)
        emit('dirty')
      } catch (error) {
        uploadError.value = `${file.name} 上传失败。 ${error.message}`
      }
    }
  } finally {
    uploading.value = false
  }
}

async function submit(intent) {
  if (blocked.value || props.readonly) return
  const values = Object.fromEntries(fields.map(({ key }) => [key, String(form[key]).trim()]))
  errors.value = {}
  for (const field of fields) {
    const value = values[field.key]
    if (field.required && !value) {
      errors.value[field.key] = field.key === 'category' && !usingCustomCategory.value
        ? '请选择需求分类。'
        : `请填写${field.label}。`
    } else if (field.max && value.length > field.max) {
      errors.value[field.key] = `最多输入 ${field.max} 个字符。`
    }
  }
  for (const [key, limit] of [['schoolId', Number.MAX_SAFE_INTEGER], ['needPerson', 2147483647]]) {
    const value = Number(values[key])
    if (!Number.isSafeInteger(value) || value < 1 || value > limit) {
      errors.value[key] = '请输入有效的正整数。'
    }
  }
  if (values.deadline && new Date(values.deadline).getTime() <= Date.now()) {
    errors.value.deadline = '接单截止时间必须晚于现在。'
  }
  const firstInvalid = Object.keys(errors.value)[0]
  if (firstInvalid) {
    const input = firstInvalid === 'category' && usingCustomCategory.value ? 'custom-category' : firstInvalid
    await nextTick()
    formElement.value?.querySelector(`#demand-${input}`)?.focus()
    return
  }
  emit('save', {
    ...values,
    schoolId: Number(values.schoolId),
    needPerson: Number(values.needPerson),
    picturesUrl: [...pictures.value],
    location: values.location || null,
    deadline: values.deadline || null,
    scheduledTime: values.scheduledTime || null,
  }, intent)
}
</script>

<template>
  <div class="dw-layout">
    <form ref="formElement" class="dw-card dw-stack" novalidate @submit.prevent="submit(mode === 'create' ? 'draft' : 'save')">
      <div class="dw-section-title">
        <h2>需求信息</h2>
        <p v-if="!readonly">标有「必填」的项目需要填写。</p>
      </div>
      <div class="dw-fields">
        <div v-for="field in fields" :key="field.key" class="dw-field" :class="{ 'dw-wide': field.wide }">
          <label :for="'demand-' + field.key">
            {{ field.label }} <span v-if="field.required && !readonly" class="dw-hint">必填</span>
          </label>
          <textarea v-if="field.key === 'content'"
            :id="'demand-' + field.key" v-model="form.content" class="dw-control"
            :placeholder="field.placeholder" required :readonly="readonly || busy"
            :aria-invalid="errors.content ? 'true' : undefined"
            :aria-describedby="errors.content ? 'demand-error-content' : undefined"
            @input="updateField('content')" />
          <template v-else-if="field.key === 'category'">
            <select id="demand-category" v-model="categoryChoice" class="dw-control"
              required :disabled="readonly || busy"
              :aria-invalid="errors.category && !usingCustomCategory ? 'true' : undefined"
              :aria-describedby="errors.category && !usingCustomCategory ? 'demand-error-category' : undefined">
              <option value="" disabled>请选择分类</option>
              <option v-for="category in categoryOptions" :key="category" :value="category">{{ category }}</option>
              <option :value="customCategoryOption">自定义分类…</option>
            </select>
            <template v-if="usingCustomCategory">
              <label for="demand-custom-category">自定义分类</label>
              <input id="demand-custom-category" v-model="form.category" class="dw-control"
                :maxlength="field.max" :readonly="readonly || busy" required
                :aria-invalid="errors.category ? 'true' : undefined"
                :aria-describedby="errors.category ? 'demand-error-category' : undefined"
                @input="updateField('category')" />
            </template>
          </template>
          <input v-else
            :id="'demand-' + field.key" v-model="form[field.key]" class="dw-control"
            :type="field.type || 'text'"
            :placeholder="field.placeholder" :min="field.type === 'number' ? 1 : undefined"
            :maxlength="field.max" :required="field.required" :readonly="readonly || busy"
            :aria-invalid="errors[field.key] ? 'true' : undefined"
            :aria-describedby="errors[field.key] ? 'demand-error-' + field.key : undefined"
            @input="updateField(field.key)"
          />
          <span v-if="errors[field.key]" :id="'demand-error-' + field.key" class="dw-error dw-hint">{{ errors[field.key] }}</span>
        </div>
      </div>
      <div class="dw-field">
        <label v-if="!readonly" for="demand-pictures">补充图片 <span class="dw-hint">选填</span></label>
        <input v-if="!readonly" id="demand-pictures" class="dw-control" type="file" accept="image/*" multiple
          :disabled="blocked" aria-describedby="demand-picture-help" @change="upload" />
        <p v-if="!readonly" id="demand-picture-help" class="dw-hint">每张图片最多 10 MB。</p>
        <p v-if="uploading" role="status">正在上传图片…</p>
        <p v-if="uploadError" role="alert" class="dw-error">{{ uploadError }}</p>
        <p v-if="readonly && pictures.length">补充图片</p>
        <ul v-if="pictures.length" class="dw-images">
          <li v-for="(url, index) in pictures" :key="index">
            <img :src="url" :alt="'需求附图 ' + (index + 1)" />
            <button v-if="!readonly" type="button" class="dw-btn" :disabled="blocked"
              :aria-label="'移除附图 ' + (index + 1)" @click="pictures.splice(index, 1); emit('dirty')">移除</button>
          </li>
        </ul>
      </div>
      <div v-if="!readonly" class="dw-actions">
        <button v-if="mode === 'create' || mode === 'draft'" type="button" class="dw-btn" :disabled="blocked"
          @click="submit(mode === 'create' ? 'draft' : 'save')">{{ mode === 'create' ? '保存草稿' : '保存修改' }}</button>
        <button type="button" class="dw-btn dw-primary" :disabled="blocked"
          @click="submit(mode === 'edit' ? 'save' : 'publish')">
          {{ busy ? '正在提交…' : { create: '立即发布', draft: '保存并发布', edit: '保存修改' }[mode] }}
        </button>
      </div>
    </form>
    <aside class="dw-card">
      <h2>需求摘要</h2>
      <div class="dw-preview dw-stack">
        <h3>{{ form.title.trim() || '需求标题' }}</h3>
        <dl class="dw-meta">
          <div><dt>分类</dt><dd>{{ form.category || '未填写' }}</dd></div>
          <div><dt>需求人数</dt><dd>{{ form.needPerson || '未填写' }} 人</dd></div>
          <div class="dw-wide"><dt>接单截止</dt><dd>{{ formatTime(form.deadline, '未设置') }}</dd></div>
        </dl>
      </div>
      <p v-if="mode === 'create'" class="dw-hint">草稿仅自己可见，之后可在「我的需求」里继续编辑。</p>
    </aside>
  </div>
</template>
