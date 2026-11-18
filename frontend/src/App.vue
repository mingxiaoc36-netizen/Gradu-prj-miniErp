<template>
  <!-- 根组件：自身不渲染业务内容，只作为路由出口，由匹配的页面组件填充整个视图 -->
  <router-view />
</template>

<script setup lang="ts">
// 根组件无需业务逻辑；全局样式与插件统一在 main.ts 中引入和注册。
</script>
