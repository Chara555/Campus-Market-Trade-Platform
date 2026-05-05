<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

type ApiResp<T> = { success: boolean; message: string; data: T }

const router = useRouter()
const busy = ref(false)
const toast = ref('')
const base = 'http://localhost:8080/api'
const token = localStorage.getItem('token') || ''
const userId = Number(localStorage.getItem('userId') || '0')
const role = localStorage.getItem('role') || ''

const publishForm = ref({
  name: '',
  category: '',
  price: 0,
  quantity: 1,
  conditionLevel: '九成新',
  usageDesc: ''
})

const productImageFiles = ref<FileList | null>(null)

const productCategories = [
  '数码',
  '书籍教材',
  '服饰鞋包',
  '美妆个护',
  '运动户外',
  '宿舍电器',
  '学习办公',
  '乐器设备',
  '游戏周边',
  '其他'
] as const

const conditionOptions = ['全新', '九成新', '八成新', '七成新', '六成新'] as const

const hasAuth = computed(() => Boolean(token) && userId > 0)
const canPublish = computed(() => role === 'MERCHANT')

function show(message: string) {
  toast.value = message
  setTimeout(() => {
    if (toast.value === message) toast.value = ''
  }, 2600)
}

async function uploadFiles(files: FileList | null, folder: string) {
  if (!files || !files.length) return [] as string[]
  const urls: string[] = []
  for (const file of Array.from(files)) {
    const body = new FormData()
    body.append('file', file)
    body.append('folder', folder)
    const headers: Record<string, string> = {}
    if (token) headers.Authorization = `Bearer ${token}`
    const res = await fetch(`${base}/files/upload`, { method: 'POST', headers, body })
    const json = (await res.json()) as ApiResp<{ url: string }>
    if (json.success && json.data?.url) {
      urls.push(json.data.url)
    } else {
      throw new Error(json.message || '图片上传失败')
    }
  }
  return urls
}

function validateForm() {
  const form = publishForm.value
  if (!form.name.trim()) return '请填写商品名'
  if (!form.category.trim()) return '请填写分类'
  if (form.price <= 0) return '价格必须大于0'
  if (form.quantity <= 0) return '数量必须大于0'
  if (!form.conditionLevel.trim()) return '请填写新旧程度'
  return ''
}

async function publishProduct() {
  if (!hasAuth.value) {
    show('请先登录')
    router.push('/login')
    return
  }
  if (!canPublish.value) {
    show('仅商家可发布商品')
    router.push('/home')
    return
  }

  const err = validateForm()
  if (err) {
    show(err)
    return
  }

  busy.value = true
  try {
    const uploaded = await uploadFiles(productImageFiles.value, 'product')
    const payload = {
      merchantId: userId,
      storeName: '默认店铺',
      name: publishForm.value.name,
      category: publishForm.value.category,
      originalPrice: publishForm.value.price,
      discountPrice: publishForm.value.price,
      usageDesc: publishForm.value.usageDesc,
      negotiable: false,
      quantity: publishForm.value.quantity,
      conditionLevel: publishForm.value.conditionLevel,
      imageUrls: uploaded
    }

    const headers: Record<string, string> = { 'Content-Type': 'application/json' }
    if (token) headers.Authorization = `Bearer ${token}`

    const res = await fetch(`${base}/merchant/products`, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload)
    })
    const data = (await res.json()) as ApiResp<void>
    show(data.message)
    if (data.success) {
      setTimeout(() => router.push('/home?tab=merchant'), 500)
    }
  } catch (e: any) {
    show(e?.message || '发布失败，请稍后重试')
  } finally {
    busy.value = false
  }
}

function goBackMerchant() {
  router.push('/home?tab=merchant')
}
</script>

<template>
  <div class="publish-page">
    <div class="publish-card">
      <div class="publish-head">
        <h1>发布商品</h1>
        <p>完善商品信息后提交，管理员审核通过即可上架。</p>
      </div>

      <div class="section-block">
        <h3>基础信息</h3>
        <div class="form-grid">
          <div class="field">
            <label>商品名</label>
            <input v-model="publishForm.name" placeholder="例如：二手机械键盘" />
          </div>
          <div class="field">
            <label>分类</label>
            <select v-model="publishForm.category">
              <option value="" disabled>请选择商品分类</option>
              <option v-for="item in productCategories" :key="item" :value="item">{{ item }}</option>
            </select>
          </div>
          <div class="field">
            <label>新旧程度</label>
            <select v-model="publishForm.conditionLevel">
              <option v-for="item in conditionOptions" :key="item" :value="item">{{ item }}</option>
            </select>
          </div>
        </div>
      </div>

      <div class="section-block">
        <h3>价格与库存</h3>
        <div class="form-grid">
          <div class="field">
            <label>价格</label>
            <input v-model.number="publishForm.price" type="number" min="0" placeholder="0" />
          </div>
          <div class="field">
            <label>库存数量</label>
            <input v-model.number="publishForm.quantity" type="number" min="1" placeholder="1" />
          </div>
        </div>
      </div>

      <div class="section-block">
        <h3>规格与说明</h3>
        <div class="form-grid">
          <div class="field full-width">
            <label>使用说明</label>
            <textarea v-model="publishForm.usageDesc" rows="4" placeholder="请填写发布商品信息：商品名称、类别、价格、照片、使用说明、是否允许议价、商品数量、新旧程度（全新、九成新、八成新等）"></textarea>
          </div>
        </div>
      </div>

      <div class="section-block">
        <h3>图片上传</h3>
        <div class="form-grid">
          <div class="field full-width">
            <label>本地上传</label>
            <input type="file" accept="image/*" @change="event => productImageFiles = (event.target as HTMLInputElement).files" />
          </div>
        </div>
      </div>

      <div class="action-row">
        <button class="btn btn-ghost" :disabled="busy" @click="goBackMerchant">返回商家中心</button>
        <button class="btn btn-primary" :disabled="busy" @click="publishProduct">{{ busy ? '发布中...' : '确认发布' }}</button>
      </div>
    </div>

    <Transition name="toast">
      <div v-if="toast" class="toast">{{ toast }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.publish-page {
  min-height: 100vh;
  padding: 28px 16px;
  background: var(--bg-secondary);
}

.publish-card {
  width: min(1040px, 100%);
  margin: 0 auto;
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-2xl);
  padding: 24px;
}

.publish-head h1 {
  margin: 0;
  font-size: 28px;
  color: var(--ink);
}

.publish-head p {
  margin: 10px 0 0;
  color: var(--muted);
}

.section-block {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px dashed var(--line);
}

.section-block h3 {
  margin: 0 0 12px;
  font-size: 17px;
  color: var(--ink);
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.field label {
  font-size: 13px;
  font-weight: 600;
  color: var(--ink);
}

.field input,
.field textarea,
.field select {
  width: 100%;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  padding: 10px 12px;
  background: #fff;
  color: var(--ink);
}

.field input:focus,
.field textarea:focus,
.field select:focus {
  outline: none;
  border-color: var(--primary-color);
  box-shadow: 0 0 0 2px rgba(15, 107, 87, 0.12);
}

.full-width {
  grid-column: 1 / -1;
}

.action-row {
  margin-top: 24px;
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}

.toast {
  position: fixed;
  right: 16px;
  bottom: 16px;
  padding: 10px 14px;
  border-radius: var(--radius);
  color: #fff;
  background: #102621;
  box-shadow: var(--shadow);
}

@media (max-width: 900px) {
  .form-grid {
    grid-template-columns: 1fr;
  }

  .checkbox-field label {
    margin-top: 0;
  }
}
</style>
