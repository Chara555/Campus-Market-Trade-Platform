<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import iconJiaocai from "../assets/icon_0xbqmyd8g3kb/a-142-app-jiaocai2.svg";
import iconShuma from "../assets/icon_0xbqmyd8g3kb/shuma.svg";
import iconYundong from "../assets/icon_0xbqmyd8g3kb/yundonghuwaileimu.svg";
import iconShenghuo from "../assets/icon_0xbqmyd8g3kb/shenghuo.svg";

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

function goRegister() {
  router.push("/register");
}

function goAdmin() {
  router.push("/admin/login");
}
</script>

<template>
  <div class="login-page">
    <div class="login-container">
      <!-- 左侧装饰区 -->
      <div class="login-hero">
        <div class="hero-content">
          <div class="brand">
            <span class="brand-icon">CM</span>
            <div class="brand-text">
              <h1>Campus Market</h1>
              <p>校园循环好物</p>
            </div>
          </div>
          <div class="hero-illustration">
            <div class="floating-card card-1">
              <img class="card-icon" :src="iconJiaocai" alt="教材" />
              <span>教材</span>
            </div>
            <div class="floating-card card-2">
              <img class="card-icon" :src="iconShuma" alt="数码" />
              <span>数码</span>
            </div>
            <div class="floating-card card-3">
              <img class="card-icon" :src="iconYundong" alt="运动" />
              <span>运动</span>
            </div>
            <div class="floating-card card-4">
              <img class="card-icon" :src="iconShenghuo" alt="生活" />
              <span>生活</span>
            </div>
          </div>
          <div class="hero-tagline">
            <h2>把闲置留在校园里流动</h2>
            <p>
              教材、耳机、台灯、运动装备，都可以在同校用户之间更快找到下一位主人。
            </p>
          </div>
        </div>
        <div class="hero-pattern"></div>
      </div>

      <!-- 右侧登录表单 -->
      <div class="login-form-section">
        <div class="form-wrapper">
          <div class="form-header">
            <h2>欢迎回来</h2>
            <p>登录您的账户，开始交易</p>
          </div>

          <form class="login-form" @submit.prevent="login">
            <div class="form-group">
              <label for="username">用户名</label>
              <div class="input-wrapper">
                <svg
                  class="input-icon"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2"
                >
                  <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                  <circle cx="12" cy="7" r="4" />
                </svg>
                <input
                  id="username"
                  v-model="loginForm.username"
                  type="text"
                  placeholder="请输入用户名"
                  autocomplete="username"
                />
              </div>
            </div>

            <div class="form-group">
              <label for="password">密码</label>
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
                  id="password"
                  v-model="loginForm.password"
                  type="password"
                  placeholder="请输入密码"
                  autocomplete="current-password"
                />
              </div>
            </div>

            <div class="form-options">
              <label class="remember-me">
                <input type="checkbox" />
                <span>记住我</span>
              </label>
              <a href="#" class="forgot-link">忘记密码？</a>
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
            <p>
              还没有账号？<a @click="goRegister" class="register-link"
                >立即注册</a
              >
            </p>
            <p class="admin-entry">
              <a @click="goAdmin" class="admin-link">管理员登录</a>
            </p>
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
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: var(--spacing-md);
  background: var(--bg-secondary);
}

.login-container {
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
.login-hero {
  position: relative;
  background: linear-gradient(135deg, #102621 0%, #1a3d35 50%, #0f6b57 100%);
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
      rgba(243, 196, 109, 0.1) 0%,
      transparent 50%
    ),
    radial-gradient(
      circle at 80% 20%,
      rgba(15, 107, 87, 0.2) 0%,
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
  background: var(--secondary-color);
  color: #102621;
  font-weight: 800;
  font-size: 20px;
  display: grid;
  place-items: center;
  box-shadow: 0 4px 12px rgba(243, 196, 109, 0.3);
}

.brand-text h1 {
  color: #fff;
  font-size: 22px;
  font-weight: 700;
  margin: 0;
}

.brand-text p {
  color: #a9bdb5;
  font-size: 13px;
  margin: 2px 0 0;
}

.hero-illustration {
  flex: 1;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}

.floating-card {
  position: absolute;
  background: rgba(255, 255, 255, 0.1);
  backdrop-filter: blur(8px);
  border: 1px solid rgba(255, 255, 255, 0.15);
  border-radius: var(--radius-md);
  padding: 14px 18px;
  display: flex;
  align-items: center;
  gap: 10px;
  color: #fff;
  font-weight: 600;
  font-size: 14px;
  animation: float 4s ease-in-out infinite;
}

.card-icon {
  width: 28px;
  height: 28px;
  object-fit: contain;
  filter: brightness(0) invert(1);
}

.card-1 {
  top: 10%;
  left: 10%;
  animation-delay: 0s;
}
.card-2 {
  top: 20%;
  right: 15%;
  animation-delay: 0.5s;
}
.card-3 {
  bottom: 30%;
  left: 5%;
  animation-delay: 1s;
}
.card-4 {
  bottom: 15%;
  right: 10%;
  animation-delay: 1.5s;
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
  color: #b9cbc4;
  font-size: 15px;
  line-height: 1.7;
  margin: 0;
  max-width: 380px;
}

/* 右侧表单区 */
.login-form-section {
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

.input-wrapper input:focus + .input-icon,
.input-wrapper:focus-within .input-icon {
  color: var(--primary-color);
}

.form-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
}

.remember-me {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--muted);
}

.remember-me input {
  width: 16px;
  height: 16px;
  min-height: auto;
  accent-color: var(--primary-color);
}

.forgot-link {
  color: var(--primary-color);
  font-weight: 500;
}

.forgot-link:hover {
  text-decoration: underline;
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

.form-footer {
  text-align: center;
  margin-top: var(--spacing-md);
  color: var(--muted);
  font-size: 14px;
}

.register-link {
  color: var(--primary-color);
  font-weight: 600;
  cursor: pointer;
}

.register-link:hover {
  text-decoration: underline;
}

.admin-entry {
  margin-top: 8px;
}

.admin-link {
  color: var(--text-tertiary);
  font-size: 12px;
  font-weight: 400;
  cursor: pointer;
  transition: color 0.2s;
}

.admin-link:hover {
  color: var(--ink);
}

/* Toast 动画 */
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
  .login-container {
    grid-template-columns: 1fr;
    max-width: 480px;
  }

  .login-hero {
    display: none;
  }

  .login-form-section {
    padding: var(--spacing-lg);
  }
}

@media (max-width: 480px) {
  .login-page {
    padding: var(--spacing);
  }

  .login-container {
    border-radius: var(--radius-xl);
  }

  .login-form-section {
    padding: var(--spacing-md);
  }

  .form-header h2 {
    font-size: 24px;
  }
}
</style>
