<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'

type ApiResp<T> = { success: boolean; message: string; data: T }
type Role = 'USER' | 'MERCHANT' | 'ADMIN'
type Page = 'home' | 'cart' | 'orders' | 'merchant' | 'admin' | 'profile'
type Product = {
  id: number
  merchantId: number
  storeName: string
  name: string
  category?: string
  originalPrice: number
  discountPrice: number
  quantity: number
  conditionLevel?: string
  usageDesc?: string
  sizeDesc?: string
  status: string
  salesCount?: number
  positiveRate?: number
  imageUrls?: string[]
}

type CartItem = { id: number; productId: number; quantity: number }
type Order = { id: number; buyerId: number; merchantId: number; totalAmount: number; status: string }
type User = { id: number; username: string; realName?: string; phone?: string; role: Role; status: string; merchantLevel?: number; city?: string; gender?: string; businessLicenseImage?: string; idCardImage?: string }
type Wallet = { balance: number; frozenBalance: number }
type Points = { points: number }
type WalletTransaction = {
  id: number
  userId: number
  type: string
  nature: 'INCOME' | 'EXPENSE' | string
  amount: number
  description: string
  relatedOrderId?: number
  createdAt?: string
}

const router = useRouter()
const route = useRoute()
const base = 'http://localhost:8080/api'
const token = ref(localStorage.getItem('token') || '')
const userId = ref(Number(localStorage.getItem('userId')) || 0)
const role = ref<Role>((localStorage.getItem('role') as Role) || 'USER')
const currentPage = ref<Page>('home')
const toast = ref('')
const busy = ref(false)

const products = ref<Product[]>([])
const selectedProduct = ref<Product | null>(null)
const cart = ref<CartItem[]>([])
const orders = ref<Order[]>([])
const merchantOrders = ref<Order[]>([])
const merchantProducts = ref<Product[]>([])
const users = ref<User[]>([])
const pendingProducts = ref<Product[]>([])
const wallet = ref<Wallet | null>(null)
const points = ref<Points | null>(null)
const walletTransactions = ref<WalletTransaction[]>([])

const searchKeyword = ref('')
const sortBy = ref('')
const category = ref('')
const orderStatus = ref('')
const merchantStatus = ref('')
const quantityByProduct = ref<Record<number, number>>({})
const pointsUse = ref(0)

const auditUserForm = ref({ id: 0, status: 'APPROVED' })
const updateUserForm = ref({ id: 0, city: '', gender: '', merchantLevel: 1 })
const auditProductForm = ref({ id: 0, status: 'ON_SHELF' })
const returnAuditForm = ref({ orderId: 0, approved: true })
const reviewForm = ref({ orderId: 0, productId: 0, rating: 5, content: '' })

const categories = computed(() => {
  const names = products.value.map(p => p.category).filter(Boolean) as string[]
  return Array.from(new Set(names))
})

const filteredProducts = computed(() => {
  if (!category.value) return products.value
  return products.value.filter(p => p.category === category.value)
})

const cartTotal = computed(() => cart.value.reduce((sum, item) => {
  const product = products.value.find(p => p.id === item.productId)
  return sum + (product?.discountPrice || 0) * item.quantity
}, 0))

const pendingUsers = computed(() => users.value.filter(user => user.status === 'PENDING'))

const stats = computed(() => ({
  products: products.value.length,
  cart: cart.value.length,
  orders: orders.value.length,
  balance: wallet.value?.balance ?? 0
}))

function money(value?: number) {
  return `￥${Number(value || 0).toFixed(2)}`
}

function productStatusText(status?: string) {
  const map: Record<string, string> = {
    PENDING_REVIEW: '待审核',
    ON_SHELF: '已上架',
    SOLD_OUT: '已售罄',
    OFF_SHELF: '已下架',
    REJECTED: '审核拒绝'
  }
  return map[status || ''] || (status || '未知状态')
}

function walletTypeText(type?: string) {
  const map: Record<string, string> = {
    RECHARGE: '账户充值',
    PURCHASE: '购物消费',
    SETTLEMENT: '订单结算',
    REFUND: '退货退款'
  }
  return map[type || ''] || (type || '资金变动')
}

function walletAmountText(item: WalletTransaction) {
  const sign = item.nature === 'INCOME' ? '+' : '-'
  return `${sign}${money(item.amount)}`
}

function walletNatureClass(nature?: string) {
  return nature === 'INCOME' ? 'income' : 'expense'
}

function walletTimeText(value?: string) {
  if (!value) return '--'
  const date = new Date(value)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}

function show(message: string) {
  toast.value = message
  setTimeout(() => { if (toast.value === message) toast.value = '' }, 2600)
}

async function call<T>(url: string, method = 'GET', body?: unknown): Promise<ApiResp<T>> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' }
  if (token.value) headers.Authorization = `Bearer ${token.value}`
  const res = await fetch(base + url, { method, headers, body: body ? JSON.stringify(body) : undefined })
  return res.json()
}

async function withBusy(task: () => Promise<void>) {
  busy.value = true
  try { await task() } finally { busy.value = false }
}

function openPage(page: Page) {
  currentPage.value = page
  if (page === 'cart') loadCart()
  if (page === 'orders') loadOrders()
  if (page === 'merchant') {
    loadMerchantProducts()
    loadMerchantOrders('')
  }
  if (page === 'admin') {
    listUsers()
    listPendingProducts()
  }
  if (page === 'profile') loadWallet()
}

function goPublishPage() {
  router.push('/merchant/publish')
}

function logout() {
  localStorage.removeItem('token')
  localStorage.removeItem('userId')
  localStorage.removeItem('role')
  router.push('/login')
}

async function loadProducts() {
  const q = new URLSearchParams()
  if (searchKeyword.value.trim()) q.set('keyword', searchKeyword.value.trim())
  if (sortBy.value) q.set('sortBy', sortBy.value)
  const r = await call<Product[]>(`/products${q.toString() ? `?${q}` : ''}`)
  products.value = r.data || []
}

async function addToCart(product: Product) {
  const quantity = Math.max(1, quantityByProduct.value[product.id] || 1)
  const r = await call<void>('/cart/items', 'POST', { userId: userId.value, productId: product.id, quantity })
  show(r.message)
  if (r.success) await loadCart()
}

async function loadCart() {
  const r = await call<CartItem[]>(`/cart/items?userId=${userId.value}`)
  cart.value = r.data || []
}

async function checkout() {
  const r = await call<Order[]>('/orders/checkout', 'POST', { userId: userId.value, usePoints: pointsUse.value })
  show(r.success ? `已生成 ${r.data?.length || 0} 个订单` : r.message)
  if (r.success) {
    await Promise.all([loadCart(), loadOrders(), loadWallet(), loadProducts()])
    currentPage.value = 'orders'
  }
}

async function loadOrders(status = orderStatus.value) {
  const r = await call<Order[]>(`/orders${status ? `?status=${status}` : ''}`)
  orders.value = r.data || []
}

async function confirmOrder(id: number) {
  const r = await call<void>(`/orders/${id}/confirm`, 'POST')
  show(r.message)
  await Promise.all([loadOrders(), loadWallet()])
}

async function requestReturn(id: number) {
  const r = await call<void>(`/orders/${id}/return`, 'POST')
  show(r.message)
  await loadOrders()
}

async function loadWallet() {
  const [w, p, t] = await Promise.all([
    call<Wallet>(`/wallet?userId=${userId.value}`),
    call<Points>(`/points?userId=${userId.value}`),
    call<WalletTransaction[]>(`/wallet/transactions?userId=${userId.value}`)
  ])
  wallet.value = w.data || null
  points.value = p.data || null
  walletTransactions.value = t.data || []
}


async function loadMerchantProducts() {
  const r = await call<Product[]>(`/merchant/products${merchantStatus.value ? `?status=${merchantStatus.value}` : ''}`)
  merchantProducts.value = r.data || []
}

async function loadMerchantOrders(status = '') {
  const r = await call<Order[]>(`/merchant/orders${status ? `?status=${status}` : ''}`)
  merchantOrders.value = r.data || []
}

async function auditReturn() {
  const r = await call<void>(`/merchant/orders/${returnAuditForm.value.orderId}/return-audit?approved=${returnAuditForm.value.approved}`, 'POST')
  show(r.message)
  await loadMerchantOrders('RETURN_REQUESTED')
}

async function reviewProduct() {
  const r = await call<void>(`/orders/${reviewForm.value.orderId}/product-review`, 'POST', {
    productId: reviewForm.value.productId, rating: reviewForm.value.rating, content: reviewForm.value.content
  })
  show(r.message)
}

async function reviewMerchantService() {
  const r = await call<void>(`/orders/${reviewForm.value.orderId}/merchant-service-review`, 'POST', {
    rating: reviewForm.value.rating, content: reviewForm.value.content
  })
  show(r.message)
}

async function reviewBuyer() {
  const r = await call<void>(`/merchant/orders/${reviewForm.value.orderId}/buyer-review`, 'POST', {
    rating: reviewForm.value.rating, content: reviewForm.value.content
  })
  show(r.message)
}


function selectPendingUser(user: User) {
  auditUserForm.value.id = user.id
  updateUserForm.value.id = user.id
  updateUserForm.value.city = user.city || ''
  updateUserForm.value.gender = user.gender || ''
  updateUserForm.value.merchantLevel = user.merchantLevel || 1
}

function selectPendingProduct(product: Product) {
  auditProductForm.value.id = product.id
}

async function listUsers() {
  const r = await call<User[]>('/admin/users')
  users.value = r.data || []
}

async function listPendingProducts() {
  const r = await call<Product[]>('/admin/products?status=PENDING_REVIEW')
  pendingProducts.value = r.data || []
}

async function auditUser() {
  const r = await call<void>(`/admin/users/${auditUserForm.value.id}/audit?status=${auditUserForm.value.status}`, 'POST')
  show(r.message)
  await listUsers()
}

async function updateUser() {
  const r = await call<void>(`/admin/users/${updateUserForm.value.id}`, 'PUT', {
    city: updateUserForm.value.city,
    gender: updateUserForm.value.gender,
    merchantLevel: updateUserForm.value.merchantLevel
  })
  show(r.message)
  await listUsers()
}

async function auditProduct() {
  const r = await call<void>(`/admin/products/${auditProductForm.value.id}/audit?status=${auditProductForm.value.status}`, 'POST')
  show(r.message)
  await Promise.all([loadProducts(), listPendingProducts()])
}

onMounted(() => {
  if (route.query.tab === 'merchant' && role.value === 'MERCHANT') {
    currentPage.value = 'merchant'
    loadMerchantProducts()
    loadMerchantOrders('')
  } else {
    loadProducts()
  }
  loadWallet()
})
</script>

<template>
  <div class="app-shell">
    <!-- 侧边导航 -->
    <aside class="side-nav">
      <div class="brand-block">
        <span class="brand-mark">CM</span>
        <div class="brand-info">
          <strong>Campus Market</strong>
          <small>校园循环好物</small>
        </div>
      </div>

      <nav class="nav-list">
        <button :class="{ active: currentPage === 'home' }" @click="openPage('home')">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>
          <span>首页发现</span>
        </button>
        <button :class="{ active: currentPage === 'cart' }" @click="openPage('cart')">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="9" cy="21" r="1"/><circle cx="20" cy="21" r="1"/><path d="M1 1h4l2.68 13.39a2 2 0 0 0 2 1.61h9.72a2 2 0 0 0 2-1.61L23 6H6"/></svg>
          <span>购物车</span>
          <span v-if="stats.cart" class="badge">{{ stats.cart }}</span>
        </button>
        <button :class="{ active: currentPage === 'orders' }" @click="openPage('orders')">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
          <span>我的订单</span>
        </button>
        <button v-if="role === 'MERCHANT'" :class="{ active: currentPage === 'merchant' }" @click="openPage('merchant')">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>
          <span>商家中心</span>
        </button>
        <button v-if="role === 'MERCHANT'" :class="{ active: route.path === '/merchant/publish' }" @click="goPublishPage">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14"/><path d="M5 12h14"/><rect x="3" y="3" width="18" height="18" rx="2" ry="2"/></svg>
          <span>发布商品</span>
        </button>
        <button v-if="role === 'ADMIN'" :class="{ active: currentPage === 'admin' }" @click="openPage('admin')">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>
          <span>管理后台</span>
        </button>
        <button :class="{ active: currentPage === 'profile' }" @click="openPage('profile')">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="1" y="4" width="22" height="16" rx="2" ry="2"/><line x1="1" y1="10" x2="23" y2="10"/></svg>
          <span>钱包积分</span>
        </button>
      </nav>

      <div class="side-card">
        <span>钱包余额</span>
        <strong>{{ money(stats.balance) }}</strong>
        <small>{{ points?.points || 0 }} 积分可用</small>
      </div>
    </aside>

    <!-- 主内容区 -->
    <main class="main-panel">
      <!-- 顶部栏 -->
      <header class="topbar">
        <div class="search-wrap">
          <div class="search-input-wrap">
            <svg class="search-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
            <input v-model="searchKeyword" placeholder="搜索教材、数码、生活用品" @keyup.enter="loadProducts" />
          </div>
          <select v-model="sortBy" @change="loadProducts">
            <option value="">综合排序</option>
            <option value="price">价格最低</option>
            <option value="sales">销量最高</option>
            <option value="rate">好评优先</option>
          </select>
          <button class="btn btn-primary" @click="loadProducts">搜索</button>
        </div>

        <div class="account-area">
          <span class="role-pill">{{ role }}</span>
          <span class="user-id">#{{ userId }}</span>
          <button class="btn btn-secondary" @click="logout">退出</button>
        </div>
      </header>

      <!-- 首页内容 -->
      <section v-if="currentPage === 'home'" class="content-stack animate-fade-in">

        <div class="category-row">
          <button :class="['category-btn', { selected: !category }]" @click="category = ''">全部</button>
          <button v-for="item in categories" :key="item" :class="['category-btn', { selected: category === item }]" @click="category = item">{{ item }}</button>
        </div>

        <div class="product-grid">
          <article v-for="product in filteredProducts" :key="product.id" class="product-card">
            <button class="image-button" @click="selectedProduct = product">
              <img :src="product.imageUrls?.[0] || '/placeholder.jpg'" :alt="product.name" />
              <span v-if="product.conditionLevel" class="condition-badge">{{ product.conditionLevel }}</span>
            </button>
            <div class="product-body">
              <div class="store-line">{{ product.storeName || '校园小店' }}</div>
              <h3>{{ product.name }}</h3>
              <p>{{ product.category || '闲置好物' }} · 库存 {{ product.quantity }} · 销量 {{ product.salesCount || 0 }}</p>
              <div class="price-line">
                <strong>{{ money(product.discountPrice) }}</strong>
                <small>{{ money(product.originalPrice) }}</small>
                <span class="rate">{{ product.positiveRate || 100 }}%</span>
              </div>
              <div class="card-actions">
                <button class="btn btn-primary" @click="addToCart(product)">加入购物车</button>
              </div>
            </div>
          </article>
        </div>
      </section>

      <!-- 购物车 -->
      <section v-if="currentPage === 'cart'" class="workspace animate-fade-in">
        <div class="section-head">
          <h2>购物车</h2>
          <button class="btn btn-secondary" @click="loadCart">刷新</button>
        </div>
        <div class="cart-layout">
          <div class="table-card">
            <div v-for="item in cart" :key="item.id" class="line-item">
              <span>商品 #{{ item.productId }}</span>
              <strong>x {{ item.quantity }}</strong>
            </div>
            <div v-if="!cart.length" class="empty-state">购物车是空的</div>
          </div>
          <aside class="summary-card">
            <span>估算金额</span>
            <strong class="total">{{ money(cartTotal) }}</strong>
            <input v-model.number="pointsUse" type="number" min="0" placeholder="使用积分" />
            <button class="btn btn-primary btn-wide" @click="checkout">一键下单</button>
          </aside>
        </div>
      </section>

      <!-- 我的订单 -->
      <section v-if="currentPage === 'orders'" class="workspace animate-fade-in">
        <div class="section-head">
          <h2>我的订单</h2>
          <div class="inline-controls">
            <select v-model="orderStatus" @change="loadOrders()">
              <option value="">全部</option>
              <option value="ORDERED">待确认</option>
              <option value="RETURN_REQUESTED">退货中</option>
              <option value="RETURN_APPROVED">已退货</option>
            </select>
            <button class="btn btn-secondary" @click="loadOrders()">刷新</button>
          </div>
        </div>
        <div class="table-card">
          <div v-for="order in orders" :key="order.id" class="order-row">
            <div class="order-info">
              <strong>订单 #{{ order.id }}</strong>
              <span>商家 {{ order.merchantId }}</span>
            </div>
            <span class="order-amount">{{ money(order.totalAmount) }}</span>
            <span class="status-badge">{{ order.status }}</span>
            <div class="order-actions">
              <button class="btn btn-secondary" @click="confirmOrder(order.id)">确认收货</button>
              <button class="btn btn-ghost" @click="requestReturn(order.id)">退货</button>
            </div>
          </div>
          <div v-if="!orders.length" class="empty-state">暂无订单</div>
        </div>
        <div class="panel-card form-grid">
          <input v-model.number="reviewForm.orderId" placeholder="订单ID" />
          <input v-model.number="reviewForm.productId" placeholder="商品ID" />
          <input v-model.number="reviewForm.rating" type="number" min="1" max="5" placeholder="评分1-5" />
          <input v-model="reviewForm.content" placeholder="评价内容" />
          <button class="btn btn-primary" @click="reviewProduct">评价商品</button>
          <button class="btn btn-secondary" @click="reviewMerchantService">评价商家服务</button>
        </div>
      </section>

      <!-- 商家中心 -->
      <section v-if="currentPage === 'merchant'" class="workspace animate-fade-in">
        <div class="section-head"><h2>商家中心</h2><button class="btn btn-secondary" @click="loadMerchantProducts">刷新商品</button></div>
        <div class="merchant-grid">

          <div class="panel-card">
            <div class="inline-controls">
              <h3>我的商品</h3>
              <select v-model="merchantStatus" @change="loadMerchantProducts">
                <option value="">全部商品</option>
                <option value="PENDING_REVIEW">待审核</option>
                <option value="ON_SHELF">已上架</option>
                <option value="SOLD_OUT">已售出</option>
                <option value="OFF_SHELF">已下架</option>
              </select>
            </div>
            <div v-for="product in merchantProducts" :key="product.id" class="merchant-product-row">
              <img class="merchant-product-cover" :src="product.imageUrls?.[0] || '/placeholder.jpg'" :alt="product.name" />
              <div class="merchant-product-main">
                <strong>#{{ product.id }} {{ product.name }}</strong>
                <p>{{ product.category || '未分类' }} · {{ product.conditionLevel || '成色未知' }}</p>
                <small>{{ product.usageDesc || '暂无商品描述' }}</small>
              </div>
              <div class="merchant-product-meta">
                <span><em>状态</em>{{ productStatusText(product.status) }}</span>
                <span><em>库存</em>{{ product.quantity }}</span>
                <span><em>销量</em>{{ product.salesCount || 0 }}</span>
                <span><em>好评</em>{{ product.positiveRate || 100 }}%</span>
              </div>
            </div>
            <div v-if="!merchantProducts.length" class="empty-state">暂无商品</div>
          </div>
        </div>
        <div class="panel-card">
          <div class="section-head compact"><h3>订单与退货</h3><button class="btn btn-secondary" @click="loadMerchantOrders('RETURN_REQUESTED')">待审核退货</button></div>
          <div v-for="order in merchantOrders" :key="order.id" class="order-row">
            <strong>订单 #{{ order.id }}</strong><span>买家 {{ order.buyerId }}</span><span class="status-badge">{{ order.status }}</span>
          </div>
          <div class="form-grid small-gap">
            <input v-model.number="returnAuditForm.orderId" placeholder="退货订单ID" />
            <select v-model="returnAuditForm.approved"><option :value="true">同意退货</option><option :value="false">拒绝退货</option></select>
            <button class="btn btn-primary" @click="auditReturn">审核退货</button>
            <input v-model.number="reviewForm.orderId" placeholder="评价订单ID" />
            <input v-model.number="reviewForm.rating" type="number" min="1" max="5" placeholder="评分" />
            <input v-model="reviewForm.content" placeholder="评价买家" />
            <button class="btn btn-secondary" @click="reviewBuyer">评价买家</button>
          </div>
        </div>
      </section>

      <!-- 管理后台 -->
      <section v-if="currentPage === 'admin'" class="workspace animate-fade-in">
        <div class="section-head"><h2>管理后台</h2><button class="btn btn-secondary" @click="listUsers">刷新用户</button></div>
        <div class="admin-grid">
          <div class="panel-card">
            <h3>待审核用户</h3>
            <div v-if="pendingUsers.length === 0" class="empty-state pending-empty">暂无待审核用户</div>
            <button
              v-for="user in pendingUsers"
              :key="user.id"
              class="compact-row user-review-row pending-user-row"
              @click="selectPendingUser(user)"
            >
              <div>
                <strong>#{{ user.id }} {{ user.username }}</strong>
                <span>{{ user.role }} · {{ user.status }} · L{{ user.merchantLevel || '-' }}</span>
                <small v-if="user.phone">{{ user.realName || '未填写姓名' }} · {{ user.phone }}</small>
              </div>
              <div v-if="user.role === 'MERCHANT'" class="cert-links">
                <a v-if="user.businessLicenseImage" :href="user.businessLicenseImage" target="_blank" rel="noopener" @click.stop>查看营业执照</a>
                <a v-if="user.idCardImage" :href="user.idCardImage" target="_blank" rel="noopener" @click.stop>查看身份证</a>
                <span v-if="!user.businessLicenseImage || !user.idCardImage" class="danger-text">认证资料缺失</span>
              </div>
            </button>
          </div>
          <div class="panel-card admin-action-card">
            <h3>用户审核</h3>
            <p class="admin-tip">输入待审核用户ID，设置审核结果后提交。</p>
            <div class="admin-form-block">
              <label class="admin-label">用户ID</label>
              <input v-model.number="auditUserForm.id" type="number" min="1" placeholder="例如：12" />
            </div>
            <div class="admin-form-block">
              <label class="admin-label">审核结果</label>
              <select v-model="auditUserForm.status">
                <option value="APPROVED">通过</option>
                <option value="REJECTED">拒绝</option>
              </select>
            </div>
            <button class="btn btn-primary btn-wide" @click="auditUser">审核用户</button>

            <div class="admin-divider"></div>

            <h3>修改用户</h3>
            <p class="admin-tip">用于补充用户资料或调整商家等级（1-5级）。</p>
            <div class="form-grid admin-edit-grid">
              <div class="admin-form-block full-width">
                <label class="admin-label">用户ID</label>
                <input v-model.number="updateUserForm.id" type="number" min="1" placeholder="例如：12" />
              </div>
              <div class="admin-form-block">
                <label class="admin-label">城市</label>
                <input v-model="updateUserForm.city" placeholder="例如：北京" />
              </div>
              <div class="admin-form-block">
                <label class="admin-label">性别</label>
                <select v-model="updateUserForm.gender">
                  <option value="">不修改</option>
                  <option value="MALE">男</option>
                  <option value="FEMALE">女</option>
                  <option value="UNKNOWN">未知</option>
                </select>
              </div>
              <div class="admin-form-block full-width">
                <label class="admin-label">商家等级（仅商家）</label>
                <input v-model.number="updateUserForm.merchantLevel" type="number" min="1" max="5" placeholder="1-5" />
              </div>
            </div>
            <button class="btn btn-secondary btn-wide" @click="updateUser">修改资料</button>
          </div>
          <div class="panel-card admin-action-card">
            <h3>待审核商品</h3>
            <div v-if="pendingProducts.length === 0" class="empty-state pending-empty">暂无待审核商品</div>
            <button
              v-for="product in pendingProducts"
              :key="product.id"
              class="compact-row pending-user-row"
              @click="selectPendingProduct(product)"
            >
              <div class="pending-product-info">
                <strong>#{{ product.id }} {{ product.name }}</strong>
                <span>{{ product.storeName || '未命名店铺' }} · 库存 {{ product.quantity }} · ￥{{ Number(product.discountPrice).toFixed(2) }}</span>
              </div>
            </button>

            <div class="admin-divider"></div>

            <h3>商品审核</h3>
            <p class="admin-tip">输入商品ID并设置审核结果。</p>
            <div class="admin-form-block">
              <label class="admin-label">商品ID</label>
              <input v-model.number="auditProductForm.id" type="number" min="1" placeholder="例如：1001" />
            </div>
            <div class="admin-form-block">
              <label class="admin-label">审核结果</label>
              <select v-model="auditProductForm.status">
                <option value="ON_SHELF">上架</option>
                <option value="REJECTED">拒绝</option>
              </select>
            </div>
            <button class="btn btn-primary btn-wide" @click="auditProduct">审核商品</button>
          </div>
        </div>
      </section>

      <!-- 钱包积分 -->
      <section v-if="currentPage === 'profile'" class="workspace animate-fade-in">
        <div class="section-head"><h2>钱包与积分</h2></div>
        <div class="wallet-overview-card">
          <div class="wallet-balance-main">
            <span>账户余额</span>
            <strong>{{ money(wallet?.balance) }}</strong>
          </div>
          <div class="wallet-side-metrics">
            <div class="wallet-side-item">
              <span>冻结金额</span>
              <strong>{{ money(wallet?.frozenBalance) }}</strong>
            </div>
            <div class="wallet-side-item">
              <span>可用积分</span>
              <strong>{{ points?.points || 0 }}</strong>
            </div>
          </div>
        </div>

        <div class="panel-card wallet-bill-card">
          <div class="section-head compact">
            <h3>账单明细</h3>
            <button class="btn btn-secondary" @click="loadWallet">刷新账单</button>
          </div>

          <div v-if="!walletTransactions.length" class="empty-state">暂无账单记录</div>

          <div v-else class="wallet-bill-list">
            <div v-for="item in walletTransactions" :key="item.id" class="wallet-bill-row">
              <div class="wallet-bill-left">
                <span class="wallet-bill-type">{{ walletTypeText(item.type) }}</span>
                <small>{{ item.description }} · {{ walletTimeText(item.createdAt) }}</small>
              </div>
              <strong :class="['wallet-bill-amount', walletNatureClass(item.nature)]">{{ walletAmountText(item) }}</strong>
            </div>
          </div>
        </div>
      </section>
    </main>

    <!-- 商品详情弹窗 -->
    <Transition name="modal">
      <div v-if="selectedProduct" class="detail-mask" @click.self="selectedProduct = null">
        <article class="detail-panel">
          <button class="close-btn" @click="selectedProduct = null">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>
          </button>
          <div class="detail-gallery">
            <img :src="selectedProduct.imageUrls?.[0] || '/placeholder.jpg'" :alt="selectedProduct.name" />
          </div>
          <div class="detail-info">
            <span class="store-tag">{{ selectedProduct.storeName || '校园小店' }}</span>
            <h2>{{ selectedProduct.name }}</h2>
            <p class="desc">{{ selectedProduct.usageDesc || '成色如图，支持校园内线下交接。' }}</p>
            <div class="price-large">{{ money(selectedProduct.discountPrice) }}</div>
            <div class="detail-meta">
              <span>{{ selectedProduct.category || '闲置' }}</span>
              <span>{{ selectedProduct.conditionLevel || '成色良好' }}</span>
              <span>好评 {{ selectedProduct.positiveRate || 100 }}%</span>
            </div>
            <div class="detail-quantity">
              <label>购买数量</label>
              <input v-model.number="quantityByProduct[selectedProduct.id]" type="number" min="1" placeholder="1" />
            </div>
            <button class="btn btn-primary btn-wide btn-lg" @click="addToCart(selectedProduct)">加入购物车</button>
          </div>
        </article>
      </div>
    </Transition>

    <!-- Toast -->
    <Transition name="toast">
      <div v-if="toast" class="toast">{{ toast }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  background: var(--bg-secondary);
}

/* 侧边导航 */
.side-nav {
  position: sticky;
  top: 0;
  height: 100vh;
  padding: 24px 16px;
  background: linear-gradient(180deg, #102621 0%, #1a3d35 100%);
  color: #f4fbf7;
  display: flex;
  flex-direction: column;
  gap: 24px;
  overflow-y: auto;
}

.brand-block {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px;
}

.brand-mark {
  width: 44px;
  height: 44px;
  border-radius: var(--radius-md);
  background: var(--secondary-color);
  color: #102621;
  font-weight: 800;
  font-size: 18px;
  display: grid;
  place-items: center;
  box-shadow: 0 4px 12px rgba(243, 196, 109, 0.3);
}

.brand-info strong {
  display: block;
  font-size: 17px;
  font-weight: 700;
}

.brand-info small {
  display: block;
  color: #a9bdb5;
  font-size: 12px;
  margin-top: 2px;
}

.nav-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.nav-list button {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 12px 14px;
  border-radius: var(--radius);
  color: #dce9e3;
  font-size: 15px;
  font-weight: 500;
  text-align: left;
  transition: all var(--transition-base);
}

.nav-list button svg {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
}

.nav-list button:hover {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}

.nav-list button.active {
  background: rgba(255, 255, 255, 0.12);
  color: #fff;
}

.badge {
  margin-left: auto;
  padding: 2px 8px;
  border-radius: var(--radius-full);
  background: var(--coral);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}

.side-card {
  margin-top: auto;
  padding: 16px;
  border-radius: var(--radius-md);
  background: rgba(255, 255, 255, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.1);
}

.side-card span {
  display: block;
  color: #b9cbc4;
  font-size: 13px;
}

.side-card strong {
  display: block;
  margin: 8px 0 4px;
  font-size: 26px;
  color: #fff;
}

.side-card small {
  color: #a9bdb5;
  font-size: 12px;
}

/* 主内容区 */
.main-panel {
  min-width: 0;
  padding: 24px 28px 48px;
}

/* 顶部栏 */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 24px;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--border-light);
}

.search-wrap {
  flex: 1;
  display: flex;
  gap: 12px;
  max-width: 700px;
}

.search-input-wrap {
  flex: 1;
  position: relative;
}

.search-icon {
  position: absolute;
  left: 14px;
  top: 50%;
  transform: translateY(-50%);
  width: 18px;
  height: 18px;
  color: var(--muted);
}

.search-input-wrap input {
  padding-left: 42px;
}

.search-wrap select {
  width: 140px;
}

.account-area {
  display: flex;
  align-items: center;
  gap: 12px;
}

.role-pill {
  padding: 6px 12px;
  border-radius: var(--radius-full);
  background: var(--green-soft);
  color: var(--primary-color);
  font-weight: 700;
  font-size: 12px;
}

.user-id {
  color: var(--muted);
  font-size: 14px;
}

/* 内容区通用 */
.content-stack, .workspace {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

/* 首页 Hero */
.market-hero {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 24px;
  padding: 32px;
  border-radius: var(--radius-xl);
  background: linear-gradient(135deg, #fbfaf5 0%, #f6f8f5 100%);
  border: 1px solid #e6dfcf;
  box-shadow: var(--shadow-lg);
}

.eyebrow {
  color: var(--coral);
  font-weight: 800;
  font-size: 13px;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.market-hero h1 {
  margin: 10px 0;
  font-size: 32px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.2;
}

.market-hero p {
  margin: 0;
  color: var(--muted);
  font-size: 15px;
  line-height: 1.6;
  max-width: 500px;
}

.hero-metrics {
  display: flex;
  gap: 24px;
}

.metric {
  text-align: center;
  padding: 16px 24px;
  background: var(--paper);
  border-radius: var(--radius-md);
  border: 1px solid var(--line);
}

.metric strong {
  display: block;
  font-size: 32px;
  font-weight: 700;
  color: var(--primary-color);
}

.metric span {
  color: var(--muted);
  font-size: 13px;
}

/* 分类行 */
.category-row {
  display: flex;
  gap: 10px;
  overflow-x: auto;
  padding-bottom: 4px;
}

.category-btn {
  padding: 10px 18px;
  border-radius: var(--radius);
  background: var(--wash);
  border: 1px solid var(--line);
  color: var(--ink);
  font-weight: 500;
  font-size: 14px;
  white-space: nowrap;
  transition: all var(--transition-base);
}

.category-btn:hover {
  border-color: var(--primary-light);
  background: var(--green-soft);
}

.category-btn.selected {
  background: var(--primary-color);
  border-color: var(--primary-color);
  color: #fff;
}

/* 商品网格 */
.product-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 20px;
}

.product-card {
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  overflow: hidden;
  box-shadow: var(--shadow);
  transition: all var(--transition-base);
}

.product-card:hover {
  box-shadow: var(--shadow-lg);
  transform: translateY(-4px);
}

.image-button {
  display: block;
  width: 100%;
  position: relative;
  overflow: hidden;
}

.image-button img {
  width: 100%;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  background: var(--wash);
  transition: transform var(--transition-slow);
}

.product-card:hover .image-button img {
  transform: scale(1.05);
}

.condition-badge {
  position: absolute;
  top: 12px;
  left: 12px;
  padding: 4px 10px;
  border-radius: var(--radius-full);
  background: rgba(0, 0, 0, 0.6);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
}

.product-body {
  padding: 16px;
}

.store-line {
  color: var(--primary-color);
  font-weight: 700;
  font-size: 12px;
  margin-bottom: 6px;
}

.product-body h3 {
  margin: 0 0 8px;
  font-size: 16px;
  font-weight: 600;
  color: var(--ink);
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.product-body p {
  margin: 0 0 12px;
  color: var(--muted);
  font-size: 13px;
}

.price-line {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 14px;
}

.price-line strong {
  color: var(--coral);
  font-size: 22px;
  font-weight: 800;
}

.price-line small {
  text-decoration: line-through;
  color: var(--text-tertiary);
  font-size: 14px;
}

.price-line .rate {
  margin-left: auto;
  color: var(--gold);
  font-weight: 700;
  font-size: 12px;
}

.card-actions {
  display: block;
}

.card-actions .btn {
  width: 100%;
}

/* 表格卡片 */
.table-card, .panel-card, .summary-card {
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  padding: 20px;
  box-shadow: var(--shadow);
}

.line-item, .compact-row, .order-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 0;
  border-bottom: 1px solid var(--border-light);
}

.line-item:last-child, .compact-row:last-child, .order-row:last-child {
  border-bottom: none;
}

.user-review-row {
  align-items: flex-start;
}

.user-review-row > div:first-child {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.user-review-row small {
  color: var(--muted);
  font-size: 12px;
}

.cert-links {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: flex-end;
}

.cert-links a {
  color: var(--primary-color);
  font-size: 13px;
  font-weight: 600;
}

.danger-text {
  color: var(--danger-color);
  font-size: 13px;
  font-weight: 600;
}

.pending-user-row {
  width: 100%;
  border: none;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background var(--transition-fast);
}

.pending-user-row:hover {
  background: rgba(15, 107, 87, 0.06);
}

.pending-user-row:focus-visible {
  outline: 2px solid rgba(15, 107, 87, 0.4);
  outline-offset: 2px;
}

.pending-product-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.pending-product-info span {
  color: var(--muted);
  font-size: 12px;
}

.order-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.order-info span {
  color: var(--muted);
  font-size: 13px;
}

.order-amount {
  font-weight: 600;
  color: var(--ink);
}

.status-badge {
  padding: 6px 12px;
  border-radius: var(--radius-full);
  background: var(--green-soft);
  color: var(--primary-color);
  font-weight: 700;
  font-size: 12px;
}

.order-actions {
  display: flex;
  gap: 8px;
}

.empty-state {
  text-align: center;
  padding: 40px;
  color: var(--muted);
}

/* 购物车布局 */
.cart-layout {
  display: grid;
  grid-template-columns: 1fr 320px;
  gap: 20px;
  align-items: start;
}

.summary-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.summary-card span {
  color: var(--muted);
}

.summary-card .total {
  font-size: 32px;
  color: var(--coral);
}

/* 表单网格 */
.form-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;
}

.form-grid .full-width {
  grid-column: 1 / -1;
}

.small-gap {
  margin-top: 16px;
}

/* 商家/管理员网格 */
.merchant-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px;
}

.admin-grid {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 20px;
}

.merchant-product-row {
  display: grid;
  grid-template-columns: 92px minmax(0, 1fr) 220px;
  gap: 14px;
  align-items: center;
  padding: 14px 0;
  border-bottom: 1px solid var(--border-light);
}

.merchant-product-row:last-of-type {
  border-bottom: none;
}

.merchant-product-cover {
  width: 92px;
  height: 92px;
  border-radius: var(--radius);
  object-fit: cover;
  background: var(--wash);
  border: 1px solid var(--line);
}

.merchant-product-main {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.merchant-product-main strong {
  color: var(--ink);
  font-size: 15px;
}

.merchant-product-main p {
  margin: 0;
  color: var(--muted);
  font-size: 13px;
}

.merchant-product-main small {
  color: var(--text-tertiary);
  font-size: 12px;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.merchant-product-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 10px;
}

.merchant-product-meta span {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 10px;
  border-radius: var(--radius);
  background: var(--wash);
  color: var(--ink);
  font-size: 13px;
  font-weight: 600;
}

.merchant-product-meta em {
  font-style: normal;
  color: var(--muted);
  font-size: 11px;
  font-weight: 500;
}


.panel-card h3 {
  margin: 0 0 16px;
  font-size: 16px;
  color: var(--ink);
}


.publish-entry-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.publish-feature-list {
  margin: 0;
  padding-left: 18px;
  color: var(--muted);
  display: grid;
  gap: 6px;
}
.admin-tip {
  margin: -6px 0 2px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.45;
}

.admin-form-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.admin-label {
  color: var(--ink);
  font-size: 13px;
  font-weight: 600;
}

.admin-edit-grid {
  gap: 12px;
}

.admin-divider {
  height: 1px;
  background: var(--line);
  margin: 6px 0;
}

.wallet-overview-card {
  background: linear-gradient(135deg, #fbfaf5 0%, #f6f8f5 100%);
  border: 1px solid #e6dfcf;
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-lg);
  padding: 22px;
  display: grid;
  grid-template-columns: 1.2fr 1fr;
  gap: 18px;
}

.wallet-balance-main {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 8px;
}

.wallet-balance-main span {
  color: var(--muted);
  font-size: 14px;
}

.wallet-balance-main strong {
  color: var(--primary-color);
  font-size: 38px;
  font-weight: 800;
}

.wallet-side-metrics {
  display: grid;
  grid-template-columns: 1fr;
  gap: 10px;
}

.wallet-side-item {
  background: var(--paper);
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.wallet-side-item span {
  color: var(--muted);
  font-size: 13px;
}

.wallet-side-item strong {
  color: var(--ink);
  font-size: 24px;
  font-weight: 700;
}

.wallet-bill-card {
  padding-top: 16px;
}

.wallet-bill-list {
  display: flex;
  flex-direction: column;
}

.wallet-bill-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 14px 0;
  border-bottom: 1px solid var(--border-light);
}

.wallet-bill-row:last-child {
  border-bottom: none;
}

.wallet-bill-left {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.wallet-bill-type {
  color: var(--ink);
  font-weight: 700;
  font-size: 14px;
}

.wallet-bill-left small {
  color: var(--muted);
  font-size: 12px;
}

.wallet-bill-amount {
  font-size: 18px;
  font-weight: 800;
}

.wallet-bill-amount.income {
  color: #2f8f59;
}

.wallet-bill-amount.expense {
  color: #cf3f4f;
}

/* Section 头部 */
.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.section-head h2 {
  margin: 0;
  font-size: 22px;
  color: var(--ink);
}

.section-head.compact {
  margin-bottom: 16px;
}

.inline-controls {
  display: flex;
  align-items: center;
  gap: 12px;
}

.inline-controls h3 {
  margin: 0;
}

/* 商品详情弹窗 */
.detail-mask {
  position: fixed;
  inset: 0;
  z-index: 100;
  background: rgba(5, 24, 21, 0.6);
  backdrop-filter: blur(4px);
  display: grid;
  place-items: center;
  padding: 24px;
}

.detail-panel {
  width: min(960px, 100%);
  max-height: calc(100vh - 48px);
  overflow: auto;
  display: grid;
  grid-template-columns: 1fr 400px;
  position: relative;
  border-radius: var(--radius-xl);
  background: var(--paper);
  box-shadow: var(--shadow-2xl);
}

.close-btn {
  position: absolute;
  right: 16px;
  top: 16px;
  z-index: 1;
  width: 40px;
  height: 40px;
  border-radius: var(--radius-full);
  background: rgba(255, 255, 255, 0.9);
  display: grid;
  place-items: center;
  transition: all var(--transition-base);
}

.close-btn svg {
  width: 20px;
  height: 20px;
  color: var(--ink);
}

.close-btn:hover {
  background: var(--wash);
  transform: rotate(90deg);
}

.detail-gallery img {
  width: 100%;
  height: 100%;
  min-height: 480px;
  object-fit: cover;
  background: var(--wash);
}

.detail-info {
  padding: 32px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.store-tag {
  color: var(--primary-color);
  font-weight: 700;
  font-size: 13px;
}

.detail-info h2 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  color: var(--ink);
  line-height: 1.3;
}

.detail-info .desc {
  margin: 0;
  color: var(--muted);
  line-height: 1.7;
}

.price-large {
  font-size: 36px;
  font-weight: 800;
  color: var(--coral);
}

.detail-meta {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.detail-meta span {
  padding: 8px 14px;
  border-radius: var(--radius-full);
  background: var(--wash);
  color: var(--muted);
  font-weight: 600;
  font-size: 13px;
}

.detail-quantity {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.detail-quantity label {
  color: var(--ink);
  font-size: 13px;
  font-weight: 600;
}

.detail-quantity input {
  width: 120px;
  text-align: center;
}

/* 动画 */
.modal-enter-active,
.modal-leave-active {
  transition: all 0.3s ease;
}

.modal-enter-from,
.modal-leave-to {
  opacity: 0;
}

.modal-enter-from .detail-panel,
.modal-leave-to .detail-panel {
  transform: scale(0.95);
}

.toast-enter-active,
.toast-leave-active {
  transition: all 0.3s ease;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateX(20px);
}

/* 响应式 */
@media (max-width: 1200px) {
  .app-shell {
    grid-template-columns: 80px minmax(0, 1fr);
  }

  .brand-info, .side-card span, .side-card strong, .side-card small {
    display: none;
  }

  .nav-list button span {
    display: none;
  }

  .nav-list button {
    justify-content: center;
    padding: 14px;
  }

  .merchant-grid, .admin-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 900px) {
  .app-shell {
    grid-template-columns: 1fr;
  }

  .side-nav {
    position: static;
    height: auto;
    flex-direction: row;
    padding: 12px 16px;
    overflow-x: auto;
    gap: 12px;
  }

  .brand-block {
    display: none;
  }

  .nav-list {
    flex-direction: row;
  }

  .nav-list button {
    padding: 10px 14px;
  }

  .nav-list button span {
    display: inline;
  }

  .side-card {
    display: none;
  }

  .main-panel {
    padding: 16px;
  }

  .topbar {
    flex-direction: column;
    align-items: stretch;
  }

  .search-wrap {
    max-width: none;
    flex-wrap: wrap;
  }

  .account-area {
    justify-content: flex-end;
  }

  .market-hero {
    flex-direction: column;
    align-items: stretch;
  }

  .hero-metrics {
    justify-content: center;
  }

  .cart-layout {
    grid-template-columns: 1fr;
  }

  .detail-panel {
    grid-template-columns: 1fr;
  }

  .detail-gallery img {
    min-height: 300px;
  }

  .wallet-overview-card {
    grid-template-columns: 1fr;
  }

  .wallet-balance-main strong {
    font-size: 30px;
  }

  .wallet-side-item strong {
    font-size: 22px;
  }

}

@media (max-width: 600px) {
  .form-grid {
    grid-template-columns: 1fr;
  }

  .market-hero h1 {
    font-size: 24px;
  }

  .product-grid {
    grid-template-columns: 1fr;
  }
}
</style>
