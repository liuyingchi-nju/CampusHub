<script setup>
import { AiImageIcon, CheckCircleIcon, DeleteIcon, ImageIcon, UploadIcon } from 'tdesign-icons-vue-next'
import { computed, nextTick, reactive, ref } from 'vue'

import { fileApi } from '../api'
import { campusOptions, isCampusId } from '../utils/campus'
import { categories, formatTime } from './demandUi'
import PublishConfirmDialog from './PublishConfirmDialog.vue'

const props = defineProps({
  initial: { type: Object, default: () => ({}) },
  mode: { type: String, required: true },
  readonly: Boolean,
  busy: Boolean,
})
const emit = defineEmits(['save', 'dirty'])

const fields = [
  { key: 'title', label: '请求标题', required: true, max: 120 },
  { key: 'content', label: '请求说明', required: true },
  { key: 'category', label: '请求类型', required: true, max: 32 },
  { key: 'needPerson', label: '需要人数', required: true, type: 'number' },
  { key: 'schoolId', label: '校区', required: true, type: 'number' },
  { key: 'location', label: '地点', max: 255 },
  { key: 'scheduledTime', label: '互助开始时间', type: 'datetime' },
  { key: 'deadline', label: '报名截止时间', type: 'datetime' },
]

function initialDate(value) {
  if (!value) return ''
  const text = String(value).replace('T', ' ').slice(0, 16)
  return `${text}:00`
}

const form = reactive(Object.fromEntries(fields.map(({ key, type }) => {
  const raw = props.initial[key]
  const value = key === 'schoolId' && !raw ? '' : raw ?? (key === 'needPerson' ? 1 : '')
  return [key, type === 'datetime' ? initialDate(value) : value]
})))
const pictures = ref([...(props.initial.picturesUrl ?? [])])
const errors = ref({})
const uploadError = ref('')
const uploading = ref(false)
const generatePicture = ref(true)
const formElement = ref(null)
const publishConfirmVisible = ref(false)
const pendingPublish = ref(null)
const blocked = computed(() => props.busy || uploading.value)

const usingCustomCategory = ref(Boolean(form.category && !categories.includes(form.category)))
const selectedCategoryLabel = computed(() => form.category || '未填写')
const previewTitle = computed(() => form.title.trim() || '你的请求标题会显示在这里')
const previewContent = computed(() => form.content.trim() || '补充清楚需要同学做什么、如何交付以及需要注意的事项。')
const completion = computed(() => {
  const required = ['title', 'content', 'category', 'needPerson', 'schoolId']
  return Math.round(required.filter((key) => String(form[key] || '').trim()).length / required.length * 100)
})

function updateField(key) {
  delete errors.value[key]
  emit('dirty')
}

function isFilled(key) {
  return Boolean(String(form[key] ?? '').trim())
}

function selectCategory(category) {
  if (props.readonly || blocked.value) return
  usingCustomCategory.value = false
  form.category = category
  updateField('category')
}

function selectCustomCategory() {
  if (props.readonly || blocked.value) return
  usingCustomCategory.value = true
  form.category = ''
  updateField('category')
}

async function upload(event) {
  const files = Array.from(event.target.files || [])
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
        if (props.mode === 'create') generatePicture.value = false
        emit('dirty')
      } catch (error) {
        uploadError.value = `${file.name} 上传失败：${error.message}`
      }
    }
  } finally {
    uploading.value = false
  }
}

async function submit(intent) {
  if (blocked.value || props.readonly) return false
  const lenient = intent === 'draft' || (props.mode === 'draft' && intent === 'save')
  const values = Object.fromEntries(fields.map(({ key }) => [key, String(form[key] ?? '').trim()]))
  errors.value = {}
  for (const field of fields) {
    const value = values[field.key]
    if (field.required && !value) {
      if (!lenient) {
        errors.value[field.key] = field.key === 'category' && !usingCustomCategory.value
          ? '请选择请求类型。'
          : `请填写${field.label}。`
      }
    } else if (field.max && value.length > field.max) {
      errors.value[field.key] = `最多输入 ${field.max} 个字符。`
    }
  }
  for (const [key, limit] of [['needPerson', 2147483647]]) {
    if (lenient && !values[key]) continue
    const value = Number(values[key])
    if (!Number.isSafeInteger(value) || value < 1 || value > limit) {
      errors.value[key] = '请输入有效的正整数。'
    }
  }
  if (values.schoolId && !isCampusId(values.schoolId)) {
    errors.value.schoolId = '请选择有效的校区。'
  }
  const deadline = values.deadline ? values.deadline.replace(' ', 'T') : ''
  const scheduledTime = values.scheduledTime ? values.scheduledTime.replace(' ', 'T') : ''
  if (!lenient && deadline && new Date(deadline).getTime() <= Date.now()) {
    errors.value.deadline = '报名截止时间必须晚于现在。'
  }
  const firstInvalid = fields.find((field) => errors.value[field.key])?.key
  if (firstInvalid) {
    const input = firstInvalid === 'category' && usingCustomCategory.value ? 'custom-category' : firstInvalid
    await nextTick()
    const target = formElement.value?.querySelector(`#demand-${input}`)
    if (target) {
      target.scrollIntoView({ behavior: 'smooth', block: 'center' })
      target.focus({ preventScroll: true })
    }
    return false
  }
  const payload = {
    ...values,
    schoolId: values.schoolId ? Number(values.schoolId) : null,
    needPerson: values.needPerson ? Number(values.needPerson) : 1,
    picturesUrl: [...pictures.value],
    location: values.location || null,
    deadline: deadline || null,
    scheduledTime: scheduledTime || null,
    ...(props.mode === 'create' ? { generatePicture: intent === 'publish' && generatePicture.value } : {}),
  }
  if (intent === 'publish') {
    pendingPublish.value = {
      payload,
      summary: {
        title: values.title,
        category: values.category,
        needPerson: payload.needPerson,
        scheduledTime: formatTime(scheduledTime, '待协商'),
        location: values.location || '待协商',
      },
    }
    publishConfirmVisible.value = true
    return true
  }
  emit('save', payload, intent)
  return true
}

function confirmPublish() {
  const pending = pendingPublish.value
  if (!pending || blocked.value) return
  publishConfirmVisible.value = false
  pendingPublish.value = null
  emit('save', pending.payload, 'publish')
}

function cancelPublish() {
  if (blocked.value) return
  publishConfirmVisible.value = false
  pendingPublish.value = null
}

defineExpose({ submit })
</script>

<template>
  <div :class="['demand-form-layout', { 'without-aside': mode === 'create' }]">
    <form ref="formElement" class="demand-form-main" novalidate @submit.prevent="submit(mode === 'create' ? 'draft' : 'save')">
      <t-card class="form-card" :bordered="false">
        <div class="section-heading">
          <div><span>01</span><div><h2>基本信息</h2><p>用清晰的标题和说明，让同学快速判断能否提供帮助。</p></div></div>
        </div>
        <div class="field-grid">
          <div class="form-field field-wide">
            <label for="demand-title" class="field-label">
              <span v-if="isFilled('title')" class="field-complete" aria-label="请求标题已填写"><CheckCircleIcon /></span>
              <span v-else class="field-empty" aria-label="请求标题尚未填写" />
              请求标题 <em>*</em>
            </label>
            <t-input
              id="demand-title"
              v-model="form.title"
              size="large"
              clearable
              :maxlength="120"
              :readonly="readonly || busy"
              placeholder="例如：周五晚帮忙取一份快递"
              :status="errors.title ? 'error' : 'default'"
              :tips="errors.title || undefined"
              show-limit-number
              @change="updateField('title')"
            />
          </div>
          <div class="form-field field-wide">
            <label for="demand-content" class="field-label">
              <span v-if="isFilled('content')" class="field-complete" aria-label="请求说明已填写"><CheckCircleIcon /></span>
              <span v-else class="field-empty" aria-label="请求说明尚未填写" />
              请求说明 <em>*</em>
            </label>
            <t-textarea
              id="demand-content"
              v-model="form.content"
              :autosize="{ minRows: 5, maxRows: 10 }"
              :readonly="readonly || busy"
              placeholder="描述需要同学做什么、交付方式、时间要求以及需要注意的事项。"
              :status="errors.content ? 'error' : 'default'"
              :tips="errors.content || undefined"
              @change="updateField('content')"
            />
          </div>
          <div id="demand-category" class="form-field field-wide category-field" tabindex="-1">
            <label id="demand-category-label" class="field-label">
              <span v-if="isFilled('category')" class="field-complete" aria-label="请求类型已填写"><CheckCircleIcon /></span>
              <span v-else class="field-empty" aria-label="请求类型尚未填写" />
              请求类型 <em>*</em>
            </label>
            <div class="category-options" role="radiogroup" aria-labelledby="demand-category-label">
              <button
                v-for="category in categories"
                :key="category"
                type="button"
                role="radio"
                :aria-checked="!usingCustomCategory && form.category === category"
                :class="['category-option', { selected: !usingCustomCategory && form.category === category }]"
                :disabled="blocked"
                @click="selectCategory(category)"
              >
                {{ category }}
              </button>
              <button
                type="button"
                role="radio"
                :aria-checked="usingCustomCategory"
                :class="['category-option', { selected: usingCustomCategory }]"
                :disabled="blocked"
                @click="selectCustomCategory"
              >
                自定义类型
              </button>
            </div>
            <p v-if="errors.category && !usingCustomCategory" class="field-error">{{ errors.category }}</p>
            <t-input
              v-if="usingCustomCategory"
              id="demand-custom-category"
              v-model="form.category"
              size="large"
              :maxlength="32"
              :readonly="readonly || blocked"
              placeholder="输入自定义类型"
              :status="errors.category ? 'error' : 'default'"
              :tips="errors.category || undefined"
              @change="updateField('category')"
            />
          </div>
          <div class="form-field">
            <label for="demand-needPerson" class="field-label">
              <span v-if="isFilled('needPerson')" class="field-complete" aria-label="需要人数已填写"><CheckCircleIcon /></span>
              <span v-else class="field-empty" aria-label="需要人数尚未填写" />
              需要人数 <em>*</em>
            </label>
            <t-input-number
              id="demand-needPerson"
              v-model="form.needPerson"
              size="large"
              :min="1"
              :max="2147483647"
              :readonly="readonly || busy"
              :status="errors.needPerson ? 'error' : 'default'"
              :tips="errors.needPerson || undefined"
              @change="updateField('needPerson')"
            />
          </div>
        </div>
      </t-card>

      <t-card class="form-card" :bordered="false">
        <div class="section-heading">
          <div><span>02</span><div><h2>时间与地点</h2><p>写清互助何时、何地发生，以及最晚什么时候可以报名。</p></div></div>
        </div>
        <div class="field-grid">
          <div class="form-field">
            <label for="demand-schoolId" class="field-label">
              <span v-if="isFilled('schoolId')" class="field-complete" aria-label="校区已填写"><CheckCircleIcon /></span>
              <span v-else class="field-empty" aria-label="校区尚未填写" />
              校区 <em>*</em>
            </label>
            <t-select
              id="demand-schoolId"
              v-model="form.schoolId"
              :options="campusOptions"
              size="large"
              :disabled="readonly || busy"
              placeholder="请选择校区"
              :status="errors.schoolId ? 'error' : 'default'"
              :tips="errors.schoolId || undefined"
              @change="updateField('schoolId')"
            />
          </div>
          <div class="form-field">
            <label for="demand-location">地点</label>
            <t-input
              id="demand-location"
              v-model="form.location"
              size="large"
              clearable
              :maxlength="255"
              :readonly="readonly || busy"
              placeholder="例如：仙林校区一食堂"
              :status="errors.location ? 'error' : 'default'"
              :tips="errors.location || undefined"
              @change="updateField('location')"
            />
          </div>
          <div class="form-field">
            <label for="demand-scheduledTime">互助开始时间</label>
            <t-date-picker
              id="demand-scheduledTime"
              v-model="form.scheduledTime"
              size="large"
              enable-time-picker
              format="YYYY-MM-DD HH:mm"
              value-type="YYYY-MM-DD HH:mm:ss"
              :disabled="readonly || busy"
              clearable
              placeholder="选择开始时间"
              @change="updateField('scheduledTime')"
            />
          </div>
          <div class="form-field">
            <label for="demand-deadline">报名截止时间</label>
            <t-date-picker
              id="demand-deadline"
              v-model="form.deadline"
              size="large"
              enable-time-picker
              format="YYYY-MM-DD HH:mm"
              value-type="YYYY-MM-DD HH:mm:ss"
              :disabled="readonly || busy"
              clearable
              placeholder="选择截止时间"
              :status="errors.deadline ? 'error' : 'default'"
              :tips="errors.deadline || undefined"
              @change="updateField('deadline')"
            />
          </div>
        </div>
      </t-card>

      <t-card class="form-card" :bordered="false">
        <div class="section-heading">
          <div><span>03</span><div><h2>补充图片</h2><p>添加实物、位置或参考资料图片，帮助同学更准确理解请求。</p></div></div>
          <t-tag variant="outline">选填 · 每张不超过 10 MB</t-tag>
        </div>
        <div v-if="mode === 'create' && !readonly" class="ai-picture-option" :class="{ enabled: generatePicture }">
          <span class="ai-option-icon"><AiImageIcon /></span>
          <div class="ai-option-copy">
            <t-checkbox v-model="generatePicture" :disabled="blocked" @change="emit('dirty')">根据请求内容自动生成配图</t-checkbox>
            <p>系统会根据标题、类型和请求说明生成一张配图，并随请求一起保存。</p>
          </div>
          <span class="ai-option-badge">智能配图</span>
        </div>
        <div v-if="!readonly" class="upload-area">
          <input id="demand-pictures" class="file-input" type="file" accept="image/*" multiple :disabled="blocked" @change="upload" />
          <label for="demand-pictures" :class="['upload-trigger', { disabled: blocked }]">
            <UploadIcon />
            <span><strong>{{ uploading ? '正在上传…' : '选择补充图片' }}</strong><small>支持 JPG、PNG、WebP，可一次选择多张</small></span>
          </label>
        </div>
        <t-alert v-if="uploadError" theme="error" :message="uploadError" show-icon />
        <div v-if="pictures.length" class="picture-list">
          <div v-for="(url, index) in pictures" :key="url + index" class="picture-item">
            <img :src="url" :alt="`请求附图 ${index + 1}`" />
            <t-button v-if="!readonly" theme="danger" variant="text" shape="circle" size="small" :disabled="blocked" aria-label="移除图片" @click="pictures.splice(index, 1); emit('dirty')"><DeleteIcon /></t-button>
          </div>
        </div>
        <div v-else-if="readonly" class="no-pictures">未上传补充图片</div>
      </t-card>

      <div v-if="!readonly" class="form-actions">
        <t-button v-if="mode === 'create' || mode === 'draft'" size="large" variant="outline" :disabled="blocked" @click="submit(mode === 'create' ? 'draft' : 'save')">
          {{ mode === 'create' ? '保存草稿' : '保存修改' }}
        </t-button>
        <t-button size="large" theme="primary" :loading="busy || uploading" :disabled="blocked" @click="submit(mode === 'edit' ? 'save' : 'publish')">
          {{ busy ? (mode === 'create' && generatePicture ? '正在生成图片并提交…' : '正在提交…') : { create: '立即发布', draft: '保存并发布', edit: '保存修改' }[mode] }}
        </t-button>
      </div>
    </form>

    <aside v-if="mode !== 'create'" class="demand-form-aside">
      <t-card class="preview-card" :bordered="false">
        <div class="preview-label"><span>实时预览</span><small>{{ selectedCategoryLabel }}</small></div>
        <div class="preview-image"><ImageIcon /></div>
        <h3>{{ previewTitle }}</h3>
        <p>{{ previewContent }}</p>
        <div class="preview-meta">
          <span><strong>地点</strong>{{ form.location || '待协商' }}</span>
          <span><strong>截止</strong>{{ formatTime(form.deadline, '未设置') }}</span>
        </div>
        <div class="preview-footer"><span>还需 {{ form.needPerson || 1 }} 人</span><span><CheckCircleIcon /> 发布后公开显示</span></div>
      </t-card>
      <t-card class="tips-card" :bordered="false">
        <h3>发布建议</h3>
        <ul>
          <li>标题简洁明确，直接说明需要什么帮助。</li>
          <li>写清交付方式、时间限制和费用约定。</li>
          <li>不要在公开描述中填写验证码、密码等敏感信息。</li>
          <li>草稿仅自己可见，可稍后在“我的请求”继续编辑。</li>
        </ul>
      </t-card>
    </aside>
    <PublishConfirmDialog
      :visible="publishConfirmVisible"
      :summary="pendingPublish?.summary || {}"
      :busy="busy"
      @confirm="confirmPublish"
      @cancel="cancelPublish"
    />
  </div>
</template>

<style scoped>
.demand-form-layout{display:grid;grid-template-columns:minmax(0,1.45fr) minmax(280px,.65fr);align-items:start;gap:20px}.demand-form-main,.demand-form-aside{min-width:0;display:grid;gap:18px}.demand-form-aside{position:sticky;top:88px}.form-card{padding:24px;border:1px solid var(--app-border);border-radius:17px;box-shadow:0 5px 22px rgba(18,56,105,.035)}.section-heading{margin-bottom:22px;padding-bottom:16px;display:flex;align-items:flex-start;justify-content:space-between;gap:16px;border-bottom:1px solid var(--app-border)}.section-heading>div{display:flex;gap:12px}.section-heading>div>span{width:28px;height:28px;display:grid;place-items:center;flex:none;border-radius:8px;color:var(--app-primary);background:var(--app-primary-soft);font-size:10px;font-weight:700}.section-heading h2{color:#20364f;font-size:18px;font-weight:650}.section-heading p{margin-top:3px;color:var(--app-text-secondary);font-size:11px}.field-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:18px}.form-field{min-width:0;display:grid;align-content:start;gap:7px}.field-wide{grid-column:1/-1}.form-field label{color:#344054;font-size:12px;font-weight:550}.form-field em{color:#d92d20;font-style:normal}.form-field :deep(.t-input-number),.form-field :deep(.t-select),.form-field :deep(.t-date-picker){width:100%}.upload-area{position:relative}.file-input{position:absolute;width:1px;height:1px;overflow:hidden;opacity:0}.upload-trigger{min-height:112px;padding:20px;display:flex;align-items:center;justify-content:center;gap:12px;border:1px dashed #a9c3e8;border-radius:12px;color:var(--app-primary);background:#f8fbff;cursor:pointer;transition:all .16s ease}.upload-trigger:hover{border-color:var(--app-primary);background:var(--app-primary-soft)}.upload-trigger.disabled{pointer-events:none;opacity:.55}.upload-trigger>svg{font-size:27px}.upload-trigger span{display:grid}.upload-trigger strong{font-size:13px}.upload-trigger small{margin-top:2px;color:#7b8da2;font-size:10px}.picture-list{margin-top:16px;display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:10px}.picture-item{position:relative;aspect-ratio:4/3;overflow:hidden;border-radius:10px;background:#edf3fa}.picture-item img{width:100%;height:100%;display:block;object-fit:cover}.picture-item .t-button{position:absolute;top:5px;right:5px;background:rgba(255,255,255,.9)!important}.no-pictures{padding:20px;color:var(--app-text-secondary);font-size:12px;text-align:center}.form-actions{padding:18px 22px;display:flex;justify-content:flex-end;gap:10px;border:1px solid var(--app-border);border-radius:15px;background:white;box-shadow:0 5px 22px rgba(18,56,105,.035)}.preview-card{padding:22px;border:1px solid #d9e6f7;border-radius:17px;box-shadow:0 14px 36px rgba(18,64,120,.08)}.preview-label{display:flex;align-items:center;justify-content:space-between}.preview-label span{color:#243c57;font-size:13px;font-weight:650}.preview-label small{padding:3px 8px;border-radius:999px;color:var(--app-primary);background:var(--app-primary-soft);font-size:9px}.preview-image{height:128px;margin-top:15px;display:grid;place-items:center;border-radius:11px;color:#9ab8e2;background:linear-gradient(135deg,#edf5ff,#f8fbff);font-size:36px}.preview-card h3{margin-top:14px;color:#253a53;font-size:15px;line-height:1.45}.preview-card>p{display:-webkit-box;margin-top:7px;overflow:hidden;color:var(--app-text-secondary);font-size:11px;line-height:1.65;-webkit-box-orient:vertical;-webkit-line-clamp:3}.preview-meta{margin-top:15px;padding:10px 11px;display:grid;grid-template-columns:1fr 1fr;gap:9px;border-radius:9px;background:#f6f9fd}.preview-meta span{min-width:0;display:grid;gap:2px;overflow:hidden;color:#3d536c;font-size:10px;text-overflow:ellipsis;white-space:nowrap}.preview-meta strong{color:#8b97a7;font-size:9px;font-weight:500}.preview-footer{margin-top:13px;display:flex;align-items:center;justify-content:space-between;color:var(--app-text-secondary);font-size:9px}.preview-footer span{display:inline-flex;align-items:center;gap:4px}.preview-footer svg{color:var(--app-primary)}.tips-card{padding:20px;border:1px solid var(--app-border);border-radius:15px}.tips-card h3{color:#30465f;font-size:13px}.tips-card ul{margin:11px 0 0;padding-left:17px;color:var(--app-text-secondary);font-size:11px;line-height:1.8}@media(max-width:900px){.demand-form-layout{grid-template-columns:1fr}.demand-form-aside{position:static;grid-template-columns:1fr 1fr}.preview-card{grid-column:auto}.tips-card{align-self:start}}@media(max-width:650px){.demand-form-aside{grid-template-columns:1fr}.form-card{padding:18px}.field-grid{grid-template-columns:1fr}.field-wide{grid-column:auto}.section-heading{flex-direction:column}.picture-list{grid-template-columns:repeat(2,1fr)}.form-actions{padding:14px}.form-actions .t-button{flex:1}}
.upload-trigger {
  transition: background-color 0.16s ease, color 0.16s ease, box-shadow 0.16s ease;
}

.upload-trigger:hover {
  border-color: #a9c3e8 !important;
  background: var(--app-primary-soft);
}

.upload-trigger > svg {
  display: block;
  flex: none;
}

.ai-picture-option {
  margin-bottom: 14px;
  padding: 14px 15px;
  display: flex;
  align-items: flex-start;
  gap: 12px;
  border: 1px solid #d7e4f5;
  border-radius: 12px;
  background: #f8fbff;
  transition: background-color 0.16s ease;
}

.ai-picture-option.enabled {
  background: #edf5ff;
}

.ai-option-icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  flex: none;
  border-radius: 10px;
  color: var(--app-primary);
  background: white;
  font-size: 19px;
}

.ai-option-copy {
  min-width: 0;
  flex: 1;
}

.ai-option-copy :deep(.t-checkbox__label) {
  color: #243c57;
  font-size: 13px;
  font-weight: 600;
}

.ai-option-copy p {
  margin-top: 3px;
  color: var(--app-text-secondary);
  font-size: 11px;
  line-height: 1.65;
}

.ai-option-badge {
  padding: 2px 7px;
  flex: none;
  border-radius: 999px;
  color: var(--app-primary);
  background: white;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.05em;
}

.demand-form-layout.without-aside {
  grid-template-columns: minmax(0, 1fr);
}

.field-label {
  width: fit-content;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.field-complete {
  display: inline-flex;
  align-items: center;
  color: #12b76a;
  font-size: 15px;
  line-height: 1;
}

.field-complete svg {
  display: block;
}

.field-empty {
  width: 9px;
  height: 9px;
  margin: 0 3px;
  flex: none;
  border: 1.5px solid #b8c4d3;
  border-radius: 50%;
  background: transparent;
}

.category-field:focus {
  outline: none;
}

.category-options {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.category-option {
  min-height: 38px;
  padding: 0 16px;
  border: 1px solid #d5deea;
  border-radius: 10px;
  color: #4b5d72;
  background: #fff;
  cursor: pointer;
  font-size: 13px;
  font-weight: 500;
  transition: color 0.16s ease, background-color 0.16s ease, border-color 0.16s ease;
}

.category-option:hover:not(:disabled) {
  color: var(--app-primary);
  background: #f5f9ff;
}

.category-option.selected {
  border-color: var(--app-primary);
  color: var(--app-primary);
  background: var(--app-primary-soft);
  font-weight: 600;
}

.category-option:focus-visible {
  outline: 2px solid var(--app-primary);
  outline-offset: 2px;
}

.category-option:disabled {
  cursor: not-allowed;
  opacity: 0.58;
}

.field-error {
  margin: 0;
  color: #d92d20;
  font-size: 11px;
  line-height: 1.4;
}

.demand-form-main {
  gap: var(--app-section-gap);
}

.form-card {
  padding: var(--app-card-padding);
  border: 1px solid var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.section-heading {
  margin-bottom: 24px;
  padding-bottom: 18px;
  border-bottom-color: var(--app-border);
}

.section-heading h2 {
  margin: 0;
  line-height: 1.4;
}

.field-grid {
  gap: 20px 18px;
}

.form-actions {
  padding: 18px 24px;
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius);
  box-shadow: none;
}

.preview-card {
  padding: var(--app-card-padding);
  border-color: var(--app-card-border);
  border-radius: var(--app-card-radius) !important;
  box-shadow: var(--app-card-shadow);
}

.preview-meta {
  margin-top: 16px;
  padding: 12px 0;
  border-top: 1px solid var(--app-border);
  border-bottom: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
}

.tips-card {
  padding: 20px 0 0;
  border: 0;
  border-top: 1px solid var(--app-border);
  border-radius: 0;
  background: transparent;
  box-shadow: none;
}

.ai-picture-option {
  padding: 16px;
  border: 0;
  border-radius: 10px;
  background: #f6f8fb;
}

.ai-picture-option.enabled {
  background: #edf5ff;
}

.upload-trigger {
  border-radius: 10px;
}
</style>
