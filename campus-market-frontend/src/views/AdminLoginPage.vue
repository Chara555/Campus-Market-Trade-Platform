<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";

const router = useRouter();
const busy = ref(false);
const toast = ref("");
const loginForm = ref({ username: "", password: "" });

type ApiResp<T> = { success: boolean; message: string; data: T };
type LoginData = { token: string; userId: number; role: string };

const base = "http://localhost:8080/api";

function showToast(message: string) {
  toast.value = message;
  setTimeout(() => {
    if (toast.value === message) toast.value = "";
  }, 3000);
}

async function login() {
  if (!loginForm.value.username || !loginForm.value.password) {
    showToast("请输入用户名和密码");
    return;
  }

  busy.value = true;
  try {
    const res = await fetch(`${base}/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(loginForm.value),
    });
    const data: ApiResp<LoginData> = await res.json();

    if (data.success && data.data) {
      if (data.data.role !== "ADMIN") {
        showToast("该账户不是管理员");
        return;
      }
      localStorage.setItem("token", data.data.token);
      localStorage.setItem("userId", String(data.data.userId));
      localStorage.setItem("role", data.data.role);
      showToast("登录成功");
      setTimeout(() => router.push("/home"), 500);
    } else {
      showToast(data.message || "登录失败");
    }
  } catch {
    showToast("网络错误，请稍后重试");
  } finally {
    busy.value = false;
  }
}

function goUserLogin() {
  router.push("/login");
}
</script>

<template>
  <div class="admin-login-page">
    <div class="admin-login-container">
      <!-- 左侧装饰区 -->
      <div class="admin-hero">
        <div class="hero-content">
          <div class="brand">
            <span class="brand-icon">
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                width="26"
                height="26"
              >
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </span>
            <div class="brand-text">
              <h1>Campus Market</h1>
              <p>管理控制台</p>
            </div>
          </div>

          <div class="hero-visual">
            <div class="shield-icon">
              <svg
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.5"
                width="80"
                height="80"
              >
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                <path d="M9 12l2 2 4-4" />
              </svg>
            </div>
            <div class="feature-cards">
              <div class="feature-card">
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  width="18"
                  height="18"
                >
                  <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
                  <circle cx="9" cy="7" r="4" />
                  <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
                  <path d="M16 3.13a4 4 0 0 1 0 7.75" />
                </svg>
                <span>用户管理</span>
              </div>
              <div class="feature-card">
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  width="18"
                  height="18"
                >
                  <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                  <polyline points="22 4 12 14.01 9 11.01" />
                </svg>
                <span>审核审批</span>
              </div>
              <div class="feature-card">
                <svg
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                  width="18"
                  height="18"
                >
                  <rect x="1" y="4" width="22" height="16" rx="2" ry="2" />
                  <line x1="1" y1="10" x2="23" y2="10" />
                </svg>
                <span>运营数据</span>
              </div>
            </div>
          </div>

          <div class="hero-tagline">
            <h2>安全 · 高效 · 可控</h2>
            <p>管理校园市场用户、审核商家资质、维护平台秩序</p>
          </div>
        </div>
        <div class="hero-pattern"></div>
      </div>

      <!-- 右侧登录表单 -->
      <div class="admin-form-section">
        <div class="form-wrapper">
          <div class="form-header">
            <div class="admin-badge">管理员</div>
            <h2>系统登录</h2>
            <p>请使用管理员账号登录</p>
          </div>

          <form class="login-form" @submit.prevent="login">
            <div class="form-group">
              <label for="admin-username">管理员账号</label>
              <div class="input-wrapper">
                <svg
                  class="input-icon"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                >
                  <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                </svg>
                <input
                  id="admin-username"
                  v-model="loginForm.username"
                  type="text"
                  placeholder="请输入管理员账号"
                  autocomplete="username"
                />
              </div>
            </div>

            <div class="form-group">
              <label for="admin-password">登录密码</label>
              <div class="input-wrapper">
                <svg
                  class="input-icon"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                >
                  <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                  <path d="M7 11V7a5 5 0 0 1 10 0v4" />
                </svg>
                <input
                  id="admin-password"
                  v-model="loginForm.password"
                  type="password"
                  placeholder="请输入密码"
                  autocomplete="current-password"
                />
              </div>
            </div>

            <button
              type="submit"
              class="btn btn-primary btn-wide btn-lg"
              :disabled="busy"
            >
              <span v-if="busy" class="loading-spinner"></span>
              <span>{{ busy ? "登录中..." : "登录" }}</span>
            </button>
          </form>

          <div class="form-footer">
            <p><a @click="goUserLogin" class="back-link">返回用户登录</a></p>
          </div>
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
.admin-login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--spacing-md);
  background: var(--bg-secondary);
}

.admin-login-container {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  max-width: 1100px;
  width: 100%;
  min-height: 640px;
  background: var(--paper);
  border-radius: var(--radius-2xl);
  box-shadow: var(--shadow-2xl);
  overflow: hidden;
  animation: scaleIn 0.5s ease-out;
}

/* 左侧装饰区 */
.admin-hero {
  position: relative;
  background: linear-gradient(135deg, #1a1a2e 0%, #16213e 50%, #0f3460 100%);
  padding: var(--spacing-xl);
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  overflow: hidden;
}

.hero-pattern {
  position: absolute;
  inset: 0;
  background-image: radial-gradient(
      circle at 20% 80%,
      rgba(233, 69, 96, 0.1) 0%,
      transparent 50%
    ),
    radial-gradient(
      circle at 80% 20%,
      rgba(15, 52, 96, 0.2) 0%,
      transparent 50%
    );
  pointer-events: none;
}

.hero-content {
  position: relative;
  z-index: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.brand {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: var(--spacing-xl);
}

.brand-icon {
  width: 52px;
  height: 52px;
  border-radius: var(--radius-md);
  background: #e94560;
  color: #fff;
  display: grid;
  place-items: center;
  box-shadow: 0 4px 12px rgba(233, 69, 96, 0.3);
}

.brand-text h1 {
  color: #fff;
  font-size: 22px;
  font-weight: 700;
  margin: 0;
}

.brand-text p {
  color: #8a9bb5;
  font-size: 13px;
  margin: 2px 0 0;
}

.hero-visual {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 32px;
}

.shield-icon {
  color: rgba(233, 69, 96, 0.6);
  animation: pulse 3s ease-in-out infinite;
}

@keyframes pulse {
  0%,
  100% {
    transform: scale(1);
    opacity: 0.6;
  }
  50% {
    transform: scale(1.05);
    opacity: 0.8;
  }
}

.feature-cards {
  display: flex;
  gap: 16px;
}

.feature-card {
  background: rgba(255, 255, 255, 0.08);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(255, 255, 255, 0.1);
  border-radius: var(--radius-md);
  padding: 12px 16px;
  display: flex;
  align-items: center;
  gap: 8px;
  color: #c0cfe0;
  font-size: 13px;
  font-weight: 500;
  transition: all 0.3s ease;
}

.feature-card svg {
  color: #e94560;
  flex-shrink: 0;
}

.feature-card:hover {
  background: rgba(255, 255, 255, 0.12);
  transform: translateY(-2px);
}

.hero-tagline {
  margin-top: auto;
}

.hero-tagline h2 {
  color: #fff;
  font-size: 28px;
  font-weight: 700;
  margin: 0 0 12px;
  line-height: 1.3;
}

.hero-tagline p {
  color: #8a9bb5;
  font-size: 15px;
  line-height: 1.7;
  margin: 0;
  max-width: 380px;
}

/* 右侧表单区 */
.admin-form-section {
  padding: var(--spacing-xl);
  display: flex;
  align-items: center;
  justify-content: center;
}

.form-wrapper {
  width: 100%;
  max-width: 380px;
}

.form-header {
  text-align: center;
  margin-bottom: var(--spacing-lg);
}

.admin-badge {
  display: inline-block;
  background: linear-gradient(135deg, #e94560, #c23152);
  color: #fff;
  font-size: 12px;
  font-weight: 700;
  padding: 4px 14px;
  border-radius: 20px;
  margin-bottom: 16px;
  letter-spacing: 1px;
}

.form-header h2 {
  font-size: 28px;
  font-weight: 700;
  color: var(--ink);
  margin: 0 0 8px;
}

.form-header p {
  color: var(--muted);
  font-size: 15px;
  margin: 0;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: var(--spacing);
}

.form-group {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.form-group label {
  font-weight: 600;
  font-size: 14px;
  color: var(--ink);
}

.input-wrapper {
  position: relative;
}

.input-icon {
  position: absolute;
  left: 14px;
  top: 50%;
  transform: translateY(-50%);
  width: 20px;
  height: 20px;
  color: var(--muted);
  pointer-events: none;
  transition: color var(--transition-base);
}

.input-wrapper input {
  padding-left: 44px;
}

.input-wrapper:focus-within .input-icon {
  color: #e94560;
}

.btn-primary {
  background: linear-gradient(135deg, #e94560, #c23152);
  border: none;
}
.btn-primary:hover:not(:disabled) {
  background: linear-gradient(135deg, #d63b56, #b02848);
}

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

@keyframes scaleIn {
  from {
    opacity: 0;
    transform: scale(0.96);
  }
  to {
    opacity: 1;
    transform: scale(1);
  }
}

.form-footer {
  text-align: center;
  margin-top: var(--spacing-md);
  color: var(--muted);
  font-size: 14px;
}

.back-link {
  color: var(--muted);
  font-weight: 500;
  cursor: pointer;
  transition: color 0.2s;
}

.back-link:hover {
  color: #e94560;
  text-decoration: underline;
}

/* Toast */
.toast {
  position: fixed;
  top: 24px;
  right: 24px;
  background: linear-gradient(135deg, #1a1a2e, #16213e);
  color: #fff;
  padding: 14px 24px;
  border-radius: var(--radius-md);
  font-size: 14px;
  font-weight: 500;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.2);
  z-index: 1000;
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
@media (max-width: 900px) {
  .admin-login-container {
    grid-template-columns: 1fr;
    max-width: 480px;
  }
  .admin-hero {
    display: none;
  }
  .admin-form-section {
    padding: var(--spacing-lg);
  }
}

@media (max-width: 480px) {
  .admin-login-page {
    padding: var(--spacing);
  }
  .admin-login-container {
    border-radius: var(--radius-xl);
  }
  .admin-form-section {
    padding: var(--spacing-md);
  }
  .form-header h2 {
    font-size: 24px;
  }
}
</style>
