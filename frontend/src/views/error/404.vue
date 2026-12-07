<template>
  <div class="not-found">
    <div class="code">404</div>
    <h2>页面不存在</h2>
    <p>你访问的地址可能已被移动或删除，请从左侧菜单重新进入。</p>
    <el-button type="primary" @click="goHome">返回统计看板</el-button>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()

function goHome() {
  router.push('/dashboard')
}
</script>

<style scoped>
.not-found {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 70vh;
  text-align: center;
  background: var(--surface-page);
}
.code {
  font-size: 72px;
  font-weight: 700;
  line-height: 1;
  color: var(--primary);
  letter-spacing: 2px;
}
h2 {
  margin: 16px 0 6px;
  font-size: 20px;
  font-weight: 600;
  color: var(--text-strong);
}
p {
  margin: 0 0 20px;
  font-size: 13px;
  color: var(--text-secondary);
}
</style>
