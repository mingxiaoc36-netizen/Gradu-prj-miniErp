<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-brand">
        <span class="brand-icon">📦</span>
        <h1 class="brand-title">小型仓库进销存管理系统</h1>
        <p class="brand-subtitle">采购 · 销售 · 库存 · 盘点 一体化管理</p>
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
        <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
          登 录
        </el-button>
      </el-form>

      <div class="login-tip">
        <p>演示账号：admin / buyer / seller / keeper / manager</p>
        <p>密码均为 123456</p>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
/*
 * 登录页：系统的入口，负责用户身份认证。
 * 关键流程：填写用户名/密码 → 前端表单校验 → 调用 userStore.login 请求后端登录接口
 *          → 由 store 保存 token 与用户信息 → 成功后跳转首页（/）。
 * 登录态的后续维护（token 注入、失效跳回登录页）由 store 与 axios 拦截器负责，本页不处理。
 */
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

// ===== 路由与状态仓库 =====
const router = useRouter()
const userStore = useUserStore()

// ===== 表单状态 =====
const formRef = ref() // 表单实例，用于手动触发校验
const loading = ref(false) // 登录按钮的加载态，防止重复提交
const form = reactive({ username: 'admin', password: '123456' }) // 默认填入演示账号，方便体验

// ===== 表单校验规则 =====
// 用户名、密码均为必填，失去焦点时校验
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

/**
 * 处理登录：先校验表单，再调用 store 的 login 完成认证，成功后跳转首页。
 * 失败时错误信息已由请求拦截器统一提示，这里只负责收尾（关闭 loading）。
 */
async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.login(form)
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e) {
    // 错误已在拦截器提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(160deg, #18181b 0%, #27272a 60%, #3f3f46 100%);
}

.login-card {
  width: 400px;
  background: #ffffff;
  border-radius: 12px;
  padding: 40px 36px 28px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.3);
}

.login-brand {
  text-align: center;
  margin-bottom: 28px;
}

.brand-icon {
  font-size: 40px;
}

.brand-title {
  font-size: 20px;
  font-weight: 600;
  color: #18181b;
  margin: 12px 0 6px;
}

.brand-subtitle {
  font-size: 13px;
  color: #71717a;
  margin: 0;
}

.login-btn {
  width: 100%;
  margin-top: 4px;
}

.login-tip {
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #e4e4e7;
  text-align: center;
  font-size: 12px;
  color: #a1a1aa;
  line-height: 1.7;
}

.login-tip p {
  margin: 0;
}
</style>
