<script setup lang="ts">
import { ref, computed } from "vue";
import { useRouter } from "vue-router";

const router = useRouter();
const busy = ref(false);
const toast = ref("");
const captchaImage = ref("");

type Role = "USER" | "MERCHANT";

const registerForm = ref({
  username: "",
  password: "",
  confirmPassword: "",
  realName: "",
  phone: "",
  email: "",
  city: "",
  gender: "",
  bankAccount: "",
  role: "USER" as Role,
  businessLicenseImage: "",
  idCardImage: "",
  captchaId: "",
  captchaCode: "",
  agree: false,
});

const base = "http://localhost:8080/api";

// 上传状态
const uploadingLicense = ref(false);
const uploadingIdCard = ref(false);
const licenseInputRef = ref<HTMLInputElement | null>(null);
const idCardInputRef = ref<HTMLInputElement | null>(null);

function chooseLicenseImage() {
  licenseInputRef.value?.click();
}

function chooseIdCardImage() {
  idCardInputRef.value?.click();
}

async function uploadFile(file: File, folder: string): Promise<string> {
  const formData = new FormData();
  formData.append("file", file);
  formData.append("folder", folder);
  const res = await fetch(`${base}/files/upload`, {
    method: "POST",
    body: formData,
  });
  const data = await res.json();
  if (data.success) return data.data.url;
  throw new Error(data.message || "上传失败");
}

async function handleLicenseUpload(e: Event) {
  const input = e.target as HTMLInputElement;
  if (!input.files || !input.files[0]) return;
  const file = input.files[0];
  uploadingLicense.value = true;
  try {
    const url = await uploadFile(file, "merchant/license");
    registerForm.value.businessLicenseImage = url;
    showToast("营业执照上传成功");
  } catch (err: any) {
    showToast(err.message || "营业执照上传失败");
  } finally {
    uploadingLicense.value = false;
  }
}

async function handleIdCardUpload(e: Event) {
  const input = e.target as HTMLInputElement;
  if (!input.files || !input.files[0]) return;
  const file = input.files[0];
  uploadingIdCard.value = true;
  try {
    const url = await uploadFile(file, "merchant/idcard");
    registerForm.value.idCardImage = url;
    showToast("身份证上传成功");
  } catch (err: any) {
    showToast(err.message || "身份证上传失败");
  } finally {
    uploadingIdCard.value = false;
  }
}

const passwordStrength = computed(() => {
  const pwd = registerForm.value.password;
  if (!pwd) return { level: 0, text: "", class: "" };

  const hasNumber = /\d/.test(pwd);
  const hasLetter = /[a-zA-Z]/.test(pwd);
  const hasSpecial = /[!@#$%^&*(),.?":{}|<>]/.test(pwd);

  let score = 0;
  if (pwd.length >= 8) score++;
  if (pwd.length >= 12) score++;
  if (hasNumber) score++;
  if (hasLetter) score++;
  if (hasSpecial) score++;

  if (score <= 2) return { level: 1, text: "弱", class: "weak" };
  if (score <= 3) return { level: 2, text: "中", class: "medium" };
  return { level: 3, text: "强", class: "strong" };
});

const isMerchant = computed(() => registerForm.value.role === "MERCHANT");

function showToast(message: string) {
  toast.value = message;
  setTimeout(() => {
    if (toast.value === message) toast.value = "";
  }, 3000);
}

async function loadCaptcha() {
  try {
    const res = await fetch(`${base}/captcha/generate`);
    const data = await res.json();
    if (data.success && data.data) {
      registerForm.value.captchaId = data.data.captchaId;
      captchaImage.value = data.data.imageBase64;
    }
  } catch {
    showToast("获取验证码失败");
  }
}

async function register() {
  const form = registerForm.value;

  if (!form.username || !form.password) {
    showToast("请填写用户名和密码");
    return;
  }

  if (form.password !== form.confirmPassword) {
    showToast("两次输入的密码不一致");
    return;
  }

  if (!form.agree) {
    showToast("请先同意用户协议");
    return;
  }

  busy.value = true;
  try {
    const res = await fetch(`${base}/auth/register`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        username: form.username,
        password: form.password,
        realName: form.realName,
        phone: form.phone,
        email: form.email,
        city: form.city,
        gender: form.gender,
        bankAccount: form.bankAccount,
        role: form.role,
        businessLicenseImage: form.businessLicenseImage,
        idCardImage: form.idCardImage,
        captchaId: form.captchaId,
        captchaCode: form.captchaCode,
      }),
    });
    const data = await res.json();

    if (data.success) {
      showToast("注册成功，请登录");
      setTimeout(() => router.push("/login"), 1000);
    } else {
      showToast(data.message || "注册失败");
      await loadCaptcha();
    }
  } catch {
    showToast("网络错误，请稍后重试");
  } finally {
    busy.value = false;
  }
}

function goLogin() {
  router.push("/login");
}

loadCaptcha();
</script>

<template>
  <div class="register-page">
    <div class="register-container">
      <!-- 顶部品牌 -->
      <div class="brand-header">
        <span class="brand-icon">CM</span>
        <div class="brand-text">
          <h1>Campus Market</h1>
          <p>校园循环好物</p>
        </div>
      </div>

      <!-- 注册卡片 -->
      <div class="register-card">
        <div class="card-header">
          <h2>创建账户</h2>
          <p>加入校园二手交易平台</p>
        </div>

        <!-- 角色选择 -->
        <div class="role-selector">
          <button
            :class="['role-btn', { active: registerForm.role === 'USER' }]"
            @click="registerForm.role = 'USER'"
          >
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
            >
              <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
              <circle cx="12" cy="7" r="4" />
            </svg>
            <span>普通用户</span>
            <small>浏览购买商品</small>
          </button>
          <button
            :class="['role-btn', { active: registerForm.role === 'MERCHANT' }]"
            @click="registerForm.role = 'MERCHANT'"
          >
            <svg
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
            >
              <path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
              <polyline points="9 22 9 12 15 12 15 22" />
            </svg>
            <span>商家入驻</span>
            <small>发布销售商品</small>
          </button>
        </div>

        <form class="register-form" @submit.prevent="register">
          <!-- 基本信息 -->
          <div class="form-section">
            <h3 class="section-title">
              <span class="title-icon">1</span>
              基本信息
            </h3>
            <div class="form-grid">
              <div class="form-group">
                <label>用户名 <span class="required">*</span></label>
                <input
                  v-model="registerForm.username"
                  type="text"
                  placeholder="请输入用户名"
                />
              </div>
              <div class="form-group">
                <label>手机号</label>
                <input
                  v-model="registerForm.phone"
                  type="tel"
                  placeholder="请输入手机号"
                />
              </div>
              <div class="form-group">
                <label>密码 <span class="required">*</span></label>
                <input
                  v-model="registerForm.password"
                  type="password"
                  placeholder="请设置密码"
                />
                <div v-if="registerForm.password" class="password-strength">
                  <div class="strength-bar">
                    <div
                      :class="['strength-fill', passwordStrength.class]"
                      :style="{ width: `${passwordStrength.level * 33.33}%` }"
                    ></div>
                  </div>
                  <span :class="['strength-text', passwordStrength.class]">{{
                    passwordStrength.text
                  }}</span>
                </div>
              </div>
              <div class="form-group">
                <label>确认密码 <span class="required">*</span></label>
                <input
                  v-model="registerForm.confirmPassword"
                  type="password"
                  placeholder="请再次输入密码"
                />
              </div>
            </div>
          </div>

          <!-- 个人资料 -->
          <div class="form-section">
            <h3 class="section-title">
              <span class="title-icon">2</span>
              个人资料
            </h3>
            <div class="form-grid">
              <div class="form-group">
                <label>真实姓名</label>
                <input
                  v-model="registerForm.realName"
                  type="text"
                  placeholder="请输入真实姓名"
                />
              </div>
              <div class="form-group">
                <label>邮箱</label>
                <input
                  v-model="registerForm.email"
                  type="email"
                  placeholder="请输入邮箱"
                />
              </div>
              <div class="form-group">
                <label>城市</label>
                <input
                  v-model="registerForm.city"
                  type="text"
                  placeholder="请输入所在城市"
                />
              </div>
              <div class="form-group">
                <label>性别</label>
                <select v-model="registerForm.gender">
                  <option value="">请选择</option>
                  <option value="男">男</option>
                  <option value="女">女</option>
                  <option value="保密">保密</option>
                </select>
              </div>
            </div>
          </div>

          <!-- 商家信息（仅商家显示） -->
          <Transition name="slide">
            <div v-if="isMerchant" class="form-section merchant-section">
              <h3 class="section-title">
                <span class="title-icon">3</span>
                商家认证
              </h3>
              <div class="form-grid">
                <div class="form-group">
                  <label>银行卡号</label>
                  <input
                    v-model="registerForm.bankAccount"
                    type="text"
                    placeholder="请输入16位银行卡号"
                    maxlength="19"
                  />
                </div>
                <div class="form-group">
                  <label>营业执照 <span class="required">*</span></label>
                  <input
                    ref="licenseInputRef"
                    type="file"
                    accept="image/*"
                    class="upload-input"
                    @change="handleLicenseUpload"
                    :disabled="uploadingLicense"
                  />
                  <button
                    type="button"
                    class="upload-area"
                    :class="{ 'has-image': registerForm.businessLicenseImage }"
                    @click="chooseLicenseImage"
                    :disabled="uploadingLicense"
                  >
                    <div v-if="!registerForm.businessLicenseImage && !uploadingLicense" class="upload-placeholder">
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
                        <polyline points="17 8 12 3 7 8"/>
                        <line x1="12" y1="3" x2="12" y2="15"/>
                      </svg>
                      <span>点击上传营业执照</span>
                    </div>
                    <div v-else-if="uploadingLicense" class="upload-placeholder">
                      <span class="loading-spinner-sm"></span>
                      <span>上传中...</span>
                    </div>
                    <img
                      v-else
                      :src="registerForm.businessLicenseImage"
                      class="upload-preview"
                      alt="营业执照"
                      @error="registerForm.businessLicenseImage = ''"
                    />
                  </button>
                </div>
                <div class="form-group full-width">
                  <label>身份证 <span class="required">*</span></label>
                  <input
                    ref="idCardInputRef"
                    type="file"
                    accept="image/*"
                    class="upload-input"
                    @change="handleIdCardUpload"
                    :disabled="uploadingIdCard"
                  />
                  <button
                    type="button"
                    class="upload-area"
                    :class="{ 'has-image': registerForm.idCardImage }"
                    @click="chooseIdCardImage"
                    :disabled="uploadingIdCard"
                  >
                    <div v-if="!registerForm.idCardImage && !uploadingIdCard" class="upload-placeholder">
                      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5">
                        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/>
                        <polyline points="17 8 12 3 7 8"/>
                        <line x1="12" y1="3" x2="12" y2="15"/>
                      </svg>
                      <span>点击上传身份证照片</span>
                    </div>
                    <div v-else-if="uploadingIdCard" class="upload-placeholder">
                      <span class="loading-spinner-sm"></span>
                      <span>上传中...</span>
                    </div>
                    <img
                      v-else
                      :src="registerForm.idCardImage"
                      class="upload-preview"
                      alt="身份证"
                      @error="registerForm.idCardImage = ''"
                    />
                  </button>
                </div>
              </div>
            </div>
          </Transition>

          <!-- 验证码 -->
          <div class="form-section">
            <h3 class="section-title">
              <span class="title-icon">{{ isMerchant ? "4" : "3" }}</span>
              安全验证
            </h3>
            <div class="captcha-row">
              <div class="form-group captcha-input">
                <label>验证码 <span class="required">*</span></label>
                <input
                  v-model="registerForm.captchaCode"
                  type="text"
                  placeholder="请输入验证码"
                />
              </div>
              <div class="captcha-box">
                <img
                  v-if="captchaImage"
                  :src="captchaImage"
                  alt="验证码"
                  @click="loadCaptcha"
                />
                <div v-else class="captcha-placeholder" @click="loadCaptcha">
                  点击获取
                </div>
                <button type="button" class="refresh-btn" @click="loadCaptcha">
                  <svg
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                  >
                    <path d="M23 4v6h-6M1 20v-6h6" />
                    <path
                      d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"
                    />
                  </svg>
                </button>
              </div>
            </div>
          </div>

          <!-- 用户协议 -->
          <div class="agreement">
            <label class="checkbox-label">
              <input v-model="registerForm.agree" type="checkbox" />
              <span class="checkmark"></span>
              <span
                >我已阅读并同意 <a href="#" class="link">《用户协议》</a> 和
                <a href="#" class="link">《隐私政策》</a></span
              >
            </label>
          </div>

          <!-- 提交按钮 -->
          <button
            type="submit"
            class="btn btn-primary btn-wide btn-lg"
            :disabled="busy"
          >
            <span v-if="busy" class="loading-spinner"></span>
            <span>{{ busy ? "注册中..." : "立即注册" }}</span>
          </button>
        </form>

        <div class="card-footer">
          <p>已有账号？<a @click="goLogin" class="login-link">立即登录</a></p>
        </div>
      </div>
    </div>

    <!-- Toast -->
    <Transition name="toast">
      <div v-if="toast" class="toast">{{ toast }}</div>
    </Transition>
  </div>
</template>

<style scoped>
.register-page {
  min-height: 100vh;
  padding: var(--spacing-lg) var(--spacing-md);
  background: var(--bg-secondary);
}

.register-container {
  max-width: 720px;
  margin: 0 auto;
}

/* 品牌头部 */
.brand-header {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  margin-bottom: var(--spacing-lg);
  animation: fadeInDown 0.5s ease-out;
}

.brand-icon {
  width: 48px;
  height: 48px;
  border-radius: var(--radius-md);
  background: var(--primary-gradient);
  color: #fff;
  font-weight: 800;
  font-size: 18px;
  display: grid;
  place-items: center;
  box-shadow: var(--shadow-colored);
}

.brand-text h1 {
  font-size: 20px;
  font-weight: 700;
  color: var(--ink);
  margin: 0;
}

.brand-text p {
  font-size: 13px;
  color: var(--muted);
  margin: 2px 0 0;
}

/* 注册卡片 */
.register-card {
  background: var(--paper);
  border-radius: var(--radius-xl);
  box-shadow: var(--shadow-xl);
  padding: var(--spacing-xl);
  animation: fadeInUp 0.5s ease-out;
}

.card-header {
  text-align: center;
  margin-bottom: var(--spacing-lg);
}

.card-header h2 {
  font-size: 26px;
  font-weight: 700;
  color: var(--ink);
  margin: 0 0 8px;
}

.card-header p {
  color: var(--muted);
  font-size: 15px;
  margin: 0;
}

/* 角色选择 */
.role-selector {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-bottom: var(--spacing-lg);
}

.role-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 20px;
  border: 2px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--wash);
  cursor: pointer;
  transition: all var(--transition-base);
}

.role-btn svg {
  width: 32px;
  height: 32px;
  color: var(--muted);
  transition: color var(--transition-base);
}

.role-btn span {
  font-weight: 600;
  font-size: 15px;
  color: var(--ink);
}

.role-btn small {
  font-size: 12px;
  color: var(--muted);
}

.role-btn:hover {
  border-color: var(--primary-light);
  background: var(--green-soft);
}

.role-btn.active {
  border-color: var(--primary-color);
  background: var(--green-soft);
  box-shadow: 0 0 0 3px rgba(15, 107, 87, 0.12);
}

.role-btn.active svg {
  color: var(--primary-color);
}

/* 表单区块 */
.form-section {
  margin-bottom: var(--spacing-lg);
  padding-bottom: var(--spacing-lg);
  border-bottom: 1px solid var(--border-light);
}

.form-section:last-of-type {
  border-bottom: none;
  margin-bottom: var(--spacing);
}

.section-title {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 16px;
  font-weight: 600;
  color: var(--ink);
  margin: 0 0 var(--spacing);
}

.title-icon {
  width: 26px;
  height: 26px;
  border-radius: var(--radius-full);
  background: var(--primary-gradient);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-group.full-width {
  grid-column: 1 / -1;
}

.form-group label {
  font-weight: 500;
  font-size: 14px;
  color: var(--ink);
}

.required {
  color: var(--danger-color);
}

/* 密码强度 */
.password-strength {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 6px;
}

.strength-bar {
  flex: 1;
  height: 4px;
  background: var(--border-light);
  border-radius: var(--radius-full);
  overflow: hidden;
}

.strength-fill {
  height: 100%;
  border-radius: var(--radius-full);
  transition: all var(--transition-base);
}

.strength-fill.weak {
  background: var(--danger-color);
}
.strength-fill.medium {
  background: var(--warning-color);
}
.strength-fill.strong {
  background: var(--success-color);
}

.strength-text {
  font-size: 12px;
  font-weight: 600;
}

.strength-text.weak {
  color: var(--danger-color);
}
.strength-text.medium {
  color: var(--warning-color);
}
.strength-text.strong {
  color: var(--success-color);
}

/* 商家区块动画 */
.merchant-section {
  background: linear-gradient(
    135deg,
    rgba(15, 107, 87, 0.03) 0%,
    rgba(243, 196, 109, 0.03) 100%
  );
  margin: 0 calc(-1 * var(--spacing-xl));
  padding: var(--spacing-lg) var(--spacing-xl);
  border-top: 1px solid var(--border-light);
  border-bottom: 1px solid var(--border-light);
}

/* 上传区域 */
.upload-area {
  position: relative;
  width: 100%;
  min-height: 120px;
  border: 2px dashed var(--line);
  border-radius: var(--radius-lg);
  overflow: hidden;
  cursor: pointer;
  transition: all var(--transition-base);
  background: var(--wash);
  padding: 0;
  font: inherit;
}

.upload-area:hover {
  border-color: var(--primary-color);
  background: var(--green-soft);
}

.upload-area.has-image {
  border-style: solid;
  border-color: var(--primary-light);
}

.upload-input {
  display: none;
}

.upload-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 120px;
  color: var(--muted);
  font-size: 14px;
}

.upload-placeholder svg {
  width: 32px;
  height: 32px;
}

.upload-preview {
  display: block;
  width: 100%;
  height: 180px;
  object-fit: contain;
  padding: 8px;
}

.loading-spinner-sm {
  width: 18px;
  height: 18px;
  border: 2px solid var(--border-light);
  border-top-color: var(--primary-color);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

.slide-enter-active,
.slide-leave-active {
  transition: all 0.3s ease;
}

.slide-enter-from,
.slide-leave-to {
  opacity: 0;
  transform: translateY(-10px);
}

/* 验证码 */
.captcha-row {
  display: flex;
  gap: 16px;
  align-items: flex-end;
}

.captcha-input {
  flex: 1;
}

.captcha-box {
  display: flex;
  align-items: center;
  gap: 8px;
}

.captcha-box img {
  width: 130px;
  height: 48px;
  border-radius: var(--radius);
  border: 1px solid var(--line);
  cursor: pointer;
  transition: opacity var(--transition-fast);
}

.captcha-box img:hover {
  opacity: 0.8;
}

.captcha-placeholder {
  width: 120px;
  height: 44px;
  border-radius: var(--radius);
  border: 1px dashed var(--line);
  display: grid;
  place-items: center;
  color: var(--muted);
  font-size: 13px;
  cursor: pointer;
}

.refresh-btn {
  width: 44px;
  height: 44px;
  border-radius: var(--radius);
  border: 1px solid var(--line);
  background: var(--wash);
  display: grid;
  place-items: center;
  transition: all var(--transition-base);
}

.refresh-btn svg {
  width: 18px;
  height: 18px;
  color: var(--muted);
}

.refresh-btn:hover {
  border-color: var(--primary-color);
  background: var(--green-soft);
}

.refresh-btn:hover svg {
  color: var(--primary-color);
}

/* 用户协议 */
.agreement {
  margin-bottom: var(--spacing);
}

.checkbox-label {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  cursor: pointer;
  font-size: 14px;
  color: var(--muted);
  line-height: 1.5;
}

.checkbox-label input {
  width: 18px;
  height: 18px;
  min-height: auto;
  margin-top: 2px;
  accent-color: var(--primary-color);
}

.link {
  color: var(--primary-color);
  font-weight: 500;
}

.link:hover {
  text-decoration: underline;
}

/* 加载动画 */
.loading-spinner {
  width: 18px;
  height: 18px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

/* 底部 */
.card-footer {
  text-align: center;
  margin-top: var(--spacing-md);
  padding-top: var(--spacing-md);
  border-top: 1px solid var(--border-light);
  color: var(--muted);
  font-size: 14px;
}

.login-link {
  color: var(--primary-color);
  font-weight: 600;
  cursor: pointer;
}

.login-link:hover {
  text-decoration: underline;
}

/* Toast */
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
@media (max-width: 640px) {
  .register-page {
    padding: var(--spacing);
  }

  .register-card {
    padding: var(--spacing-md);
  }

  .role-selector {
    grid-template-columns: 1fr;
  }

  .form-grid {
    grid-template-columns: 1fr;
  }

  .captcha-row {
    flex-direction: column;
    align-items: stretch;
  }

  .captcha-box {
    justify-content: center;
  }

  .merchant-section {
    margin: 0 calc(-1 * var(--spacing-md));
    padding: var(--spacing) var(--spacing-md);
  }
}
</style>
