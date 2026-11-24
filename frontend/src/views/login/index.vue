<template>
  <div class="login-page">
    <div class="login-glow glow-blue" />
    <div class="login-glow glow-soft" />

    <div class="login-shell">
      <!-- 左侧品牌区：对应帝杰安登录页的 banner 分栏 -->
      <section class="login-banner">
        <div class="banner-grid" aria-hidden="true" />
        <div class="banner-orbit orbit-1" aria-hidden="true" />
        <div class="banner-orbit orbit-2" aria-hidden="true" />

        <!-- 浅蓝等距工厂插画：替代帝杰安项目中的 login-banner.png -->
        <svg class="banner-art" viewBox="0 0 520 560" fill="none" aria-hidden="true">
          <defs>
            <linearGradient id="ground" x1="0" y1="0" x2="0" y2="1">
              <stop stop-color="#ffffff" />
              <stop offset="1" stop-color="#dbe7ff" />
            </linearGradient>
            <linearGradient id="roof" x1="0" y1="0" x2="1" y2="1">
              <stop stop-color="#f2f7ff" />
              <stop offset="1" stop-color="#d8e5ff" />
            </linearGradient>
            <linearGradient id="wallLeft" x1="0" y1="0" x2="0" y2="1">
              <stop stop-color="#e8f1ff" />
              <stop offset="1" stop-color="#d9e6ff" />
            </linearGradient>
            <linearGradient id="wallRight" x1="0" y1="0" x2="0" y2="1">
              <stop stop-color="#bdd6ff" />
              <stop offset="1" stop-color="#a3c2ff" />
            </linearGradient>
            <linearGradient id="boxTop" x1="0" y1="0" x2="1" y2="1">
              <stop stop-color="#a8c4ff" />
              <stop offset="1" stop-color="#7ea7ff" />
            </linearGradient>
            <linearGradient id="boxLeft" x1="0" y1="0" x2="0" y2="1">
              <stop stop-color="#6f9dff" />
              <stop offset="1" stop-color="#5b8cf5" />
            </linearGradient>
            <linearGradient id="boxRight" x1="0" y1="0" x2="0" y2="1">
              <stop stop-color="#4f80f0" />
              <stop offset="1" stop-color="#3d6fe0" />
            </linearGradient>
          </defs>

          <circle cx="330" cy="215" r="175" fill="#e3ecff" />
          <circle cx="330" cy="215" r="118" fill="#eef4ff" />
          <path d="M40 430 270 330 500 440 270 545Z" fill="url(#ground)" opacity=".92" />

          <!-- 厂房主体 -->
          <path d="M150 300 270 245 390 300 270 355Z" fill="url(#roof)" />
          <path d="M150 300 270 355v90l-120-55V300Z" fill="url(#wallLeft)" />
          <path d="M390 300 270 355v90l120-55V300Z" fill="url(#wallRight)" />
          <path d="M255 235 290 218l35 17-35 17-35-17Z" fill="#cbdcff" />
          <path d="M255 235 290 252v33l-35-17v-33Z" fill="#e4eeff" />
          <path d="M325 235 290 252v33l35-17v-33Z" fill="#a9c6ff" />

          <!-- 窗户 -->
          <path d="M302 332 366 302v33l-64 30v-33Z" fill="#eef5ff" stroke="#a9c6ff" stroke-width="2" />
          <path d="M323 323v31M344 313v31M302 349l64-30M302 364l64-30" stroke="#a9c6ff" stroke-width="1.5" />
          <path d="M316 378 350 362v22l-34 16v-22Z" fill="#eef5ff" stroke="#a9c6ff" stroke-width="1.5" />

          <!-- 卷帘门 -->
          <path d="M176 336 226 361v54l-50-25v-54Z" fill="#6f9dff" />
          <path d="M176 349l50 23M176 361l50 23M176 373l50 23M176 385l50 23" stroke="#a9c6ff" stroke-width="1.5" />

          <!-- 树木 -->
          <path d="M110 390v34" stroke="#7fb3a8" stroke-width="4" stroke-linecap="round" />
          <circle cx="110" cy="376" r="20" fill="#8fd3c4" />
          <circle cx="96" cy="386" r="14" fill="#a5dfd2" />
          <circle cx="124" cy="386" r="13" fill="#7cc9b8" />
          <path d="M438 385v30" stroke="#7fb3a8" stroke-width="4" stroke-linecap="round" />
          <circle cx="438" cy="372" r="18" fill="#8fd3c4" />
          <circle cx="426" cy="381" r="12" fill="#a5dfd2" />

          <!-- 货物箱 -->
          <path d="M300 438 336 453 300 468 264 453Z" fill="url(#boxTop)" />
          <path d="M264 453 300 468v34l-36-17v-32Z" fill="url(#boxLeft)" />
          <path d="M336 453 300 468v34l36-17v-32Z" fill="url(#boxRight)" />
          <path d="M372 466 396 477 372 488 348 477Z" fill="url(#boxTop)" />
          <path d="M348 477 372 488v24l-24-11v-24Z" fill="url(#boxLeft)" />
          <path d="M396 477 372 488v24l24-11v-24Z" fill="url(#boxRight)" />

          <!-- 流水线 -->
          <path d="M120 470 240 424 372 486 252 532Z" fill="#dce9ff" stroke="#a9c6ff" stroke-width="2" />
          <circle cx="168" cy="475" r="7" fill="#bcd2ff" />
          <circle cx="208" cy="459" r="7" fill="#bcd2ff" />
          <circle cx="248" cy="477" r="7" fill="#bcd2ff" />
          <circle cx="288" cy="495" r="7" fill="#bcd2ff" />
          <circle cx="328" cy="481" r="7" fill="#bcd2ff" />
        </svg>

        <div class="banner-brand">
          <span class="brand-mark">
            <svg viewBox="0 0 32 32" fill="none" aria-hidden="true">
              <path d="M6 11.2 16 6l10 5.2v10.4L16 27 6 21.6V11.2Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
              <path d="M6 11.2 16 16.4l10-5.2M16 16.4V27" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
            </svg>
          </span>
          <span class="brand-name">仓库管理系统</span>
        </div>

        <div class="banner-copy">
          <p class="banner-eyebrow">SMART WAREHOUSE</p>
          <h1>数智仓储<br />让每一件电子产品流转有序</h1>
          <p class="banner-desc">采购、销售、库存、盘点一体化协同，实时掌握智能终端与电脑办公产品的进销存动态。</p>
        </div>

        <div class="banner-stats">
          <div class="banner-stat">
            <b>实时</b>
            <span>库存同步</span>
          </div>
          <div class="banner-stat">
            <b>整仓</b>
            <span>盘点冻结</span>
          </div>
          <div class="banner-stat">
            <b>全链路</b>
            <span>单据追溯</span>
          </div>
        </div>
      </section>

      <!-- 右侧登录区 -->
      <section class="login-form">
        <div class="form-head">
          <span class="form-eyebrow">WELCOME BACK</span>
          <h2>欢迎回来</h2>
          <p>登录仓库管理系统，开始今天的进销存工作</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent>
          <el-form-item prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" :prefix-icon="User" />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
              @keyup.enter="handleLogin"
            />
          </el-form-item>

          <div class="form-row">
            <el-checkbox v-model="remember">记住账号</el-checkbox>
            <span class="form-hint">演示环境 · 数据每日重置</span>
          </div>

          <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="handleLogin">
            登 录
          </el-button>
        </el-form>

        <div class="demo-panel">
          <div class="demo-title">演示账号<span>密码均为 123456</span></div>
          <div class="demo-accounts">
            <button
              v-for="account in demoAccounts"
              :key="account.value"
              type="button"
              class="demo-account"
              @click="fillDemo(account.value)"
            >
              <b>{{ account.value }}</b>
              <span>{{ account.label }}</span>
            </button>
          </div>
        </div>
      </section>
    </div>

    <footer class="login-footer">© 2026 仓库管理系统</footer>
  </div>
</template>

<script setup lang="ts">
/*
 * 登录页：帝杰安智慧工厂风格左右分栏登录卡片。
 * 认证流程保持不变：表单校验 → userStore.login → 保存 token → 跳转首页。
 * 新增“记住账号”与可点击的演示账号填充，方便答辩演示。
 */
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

const formRef = ref()
const loading = ref(false)
const remember = ref(true)
const form = reactive({ username: 'admin', password: '123456' })

const demoAccounts = [
  { value: 'admin', label: '系统管理员' },
  { value: 'buyer', label: '采购员' },
  { value: 'seller', label: '销售员' },
  { value: 'keeper', label: '仓库管理员' },
  { value: 'manager', label: '经营管理者' },
]

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

function fillDemo(username: string) {
  form.username = username
  form.password = '123456'
}

async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.login(form)
    if (remember.value) {
      localStorage.setItem('warehouse_login_account', form.username)
    } else {
      localStorage.removeItem('warehouse_login_account')
    }
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e) {
    // 错误已由请求拦截器统一提示
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  const saved = localStorage.getItem('warehouse_login_account')
  if (saved) {
    form.username = saved
  }
})
</script>

<style scoped>
.login-page {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 100%;
  padding: 32px 20px;
  overflow: hidden;
  background: #f3f5fa;
}

/* 背景柔光，对应帝杰安登录页的模糊径向渐变 */
.login-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(100px);
  pointer-events: none;
}

.glow-blue {
  top: -18%;
  right: -8%;
  width: 720px;
  height: 720px;
  background: rgba(21, 82, 255, 0.16);
}

.glow-soft {
  bottom: -24%;
  left: -10%;
  width: 640px;
  height: 640px;
  background: rgba(122, 158, 255, 0.18);
}

.login-shell {
  position: relative;
  z-index: 1;
  display: flex;
  width: 960px;
  max-width: 100%;
  height: 520px;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid rgba(228, 231, 236, 0.9);
  border-radius: 12px;
  box-shadow: 0 24px 64px -16px rgba(16, 24, 40, 0.18);
}

/* ==================== 左侧品牌区 ==================== */
.login-banner {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  width: 460px;
  flex-shrink: 0;
  padding: 32px;
  overflow: hidden;
  color: var(--text-strong);
  background: linear-gradient(160deg, #f5f9ff 0%, #e8f0ff 52%, #dce8ff 100%);
}

.banner-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(21, 82, 255, 0.06) 1px, transparent 1px),
    linear-gradient(90deg, rgba(21, 82, 255, 0.06) 1px, transparent 1px);
  background-size: 32px 32px;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 0.7), transparent 88%);
}

.banner-orbit {
  position: absolute;
  border: 1px solid rgba(21, 82, 255, 0.12);
  border-radius: 50%;
}

.orbit-1 {
  right: -120px;
  bottom: -140px;
  width: 360px;
  height: 360px;
}

.orbit-2 {
  right: -60px;
  bottom: -80px;
  width: 240px;
  height: 240px;
  background: radial-gradient(circle at 30% 30%, rgba(21, 82, 255, 0.08), transparent 60%);
}

.banner-art {
  position: absolute;
  right: -46px;
  bottom: -34px;
  z-index: 1;
  width: 430px;
  height: 464px;
  pointer-events: none;
  opacity: 0.94;
}

.banner-brand {
  position: relative;
  z-index: 2;
  display: flex;
  gap: 10px;
  align-items: center;
  font-size: 17px;
  font-weight: 600;
  color: var(--text-strong);
  letter-spacing: 0.02em;
}

.brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  color: #fff;
  background: linear-gradient(145deg, #2f6bff, #1552ff);
  border-radius: 9px;
  box-shadow: 0 4px 10px rgba(21, 82, 255, 0.24);
}

.brand-mark svg {
  width: 21px;
  height: 21px;
}

.banner-copy {
  position: relative;
  z-index: 2;
  margin-bottom: 8px;
}

.banner-eyebrow {
  margin: 0 0 14px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.22em;
  color: var(--primary);
}

.banner-copy h1 {
  margin: 0 0 14px;
  font-size: 30px;
  font-weight: 600;
  line-height: 1.42;
  color: var(--text-strong);
  letter-spacing: 0.01em;
}

.banner-desc {
  max-width: 330px;
  margin: 0;
  font-size: 13px;
  line-height: 1.8;
  color: var(--text-secondary);
}

.banner-stats {
  position: relative;
  z-index: 2;
  display: flex;
  gap: 10px;
}

.banner-stat {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  padding: 9px 12px;
  background: rgba(255, 255, 255, 0.72);
  border: 1px solid rgba(21, 82, 255, 0.12);
  border-radius: 8px;
  backdrop-filter: blur(6px);
}

.banner-stat b {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-strong);
}

.banner-stat span {
  font-size: 11px;
  color: var(--text-secondary);
}

/* ==================== 右侧表单区 ==================== */
.login-form {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  min-width: 0;
  padding: 44px 52px;
}

.form-head {
  margin-bottom: 24px;
}

.form-eyebrow {
  display: inline-block;
  margin-bottom: 8px;
  font-size: 11px;
  font-weight: 600;
  color: var(--primary);
  letter-spacing: 0.18em;
}

.form-head h2 {
  margin: 0 0 6px;
  font-size: 28px;
  font-weight: 600;
  line-height: 36px;
  color: var(--text-strong);
  letter-spacing: -0.01em;
}

.form-head p {
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.login-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 42px;
  padding: 1px 12px;
  border-radius: 6px;
}

.form-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  margin: -2px 0 18px;
}

.form-hint {
  font-size: 12px;
  color: var(--text-disabled);
}

.login-btn {
  width: 100%;
  height: 42px;
  font-size: 15px;
  letter-spacing: 0.08em;
  border-radius: 6px;
}

.demo-panel {
  padding-top: 18px;
  margin-top: 22px;
  border-top: 1px solid var(--border-subtle);
}

.demo-title {
  display: flex;
  gap: 8px;
  align-items: baseline;
  margin-bottom: 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-label);
}

.demo-title span {
  font-size: 11px;
  font-weight: 400;
  color: var(--text-disabled);
}

.demo-accounts {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 6px;
}

.demo-account {
  display: flex;
  flex-direction: column;
  gap: 1px;
  align-items: center;
  padding: 6px 4px;
  font-family: inherit;
  cursor: pointer;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 6px;
  transition: color 0.15s, background-color 0.15s, border-color 0.15s;
}

.demo-account:hover {
  background: var(--primary-soft);
  border-color: var(--primary-soft-border);
}

.demo-account b {
  font-size: 11px;
  font-weight: 600;
  color: var(--text-strong);
}

.demo-account span {
  font-size: 10px;
  color: var(--text-secondary);
  white-space: nowrap;
  transform: scale(0.92);
}

.login-footer {
  position: relative;
  z-index: 1;
  margin-top: 20px;
  font-size: 12px;
  color: var(--text-disabled);
}

/* ==================== 响应式 ==================== */
@media (max-width: 900px) {
  .login-shell {
    flex-direction: column;
    width: 440px;
    height: auto;
  }

  .login-banner {
    width: 100%;
    min-height: 220px;
    padding: 24px;
  }

  .banner-art {
    display: none;
  }

  .banner-copy h1 {
    font-size: 24px;
  }

  .banner-desc,
  .banner-stats {
    display: none;
  }

  .login-form {
    padding: 28px 24px;
  }

  .demo-accounts {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}
</style>
