<template>
  <div class="layout">
    <!-- 左侧深色侧边栏 -->
    <aside class="sidebar">
      <div class="logo">
        <span class="logo-icon">📦</span>
        <span class="logo-text">仓库进销存系统</span>
      </div>
      <el-scrollbar class="sidebar-scroll">
        <el-menu :default-active="activeMenu" router class="sidebar-menu">
          <template v-for="menu in visibleMenus" :key="menu.title">
            <el-sub-menu v-if="menu.children" :index="menu.title">
              <template #title>
                <el-icon><component :is="menu.icon" /></el-icon>
                <span>{{ menu.title }}</span>
              </template>
              <el-menu-item v-for="child in menu.children" :key="child.path" :index="child.path">
                {{ child.title }}
              </el-menu-item>
            </el-sub-menu>
            <el-menu-item v-else :index="menu.path">
              <el-icon><component :is="menu.icon" /></el-icon>
              <template #title>{{ menu.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>
    </aside>

    <!-- 右侧主区域 -->
    <div class="main">
      <header class="header">
        <div class="header-left">
          <span class="breadcrumb">{{ route.meta.title }}</span>
        </div>
        <el-dropdown @command="handleCommand">
          <span class="user-info">
            <el-avatar :size="28" class="user-avatar">{{ avatarText }}</el-avatar>
            <span class="user-name">{{ userStore.realName || userStore.username }}</span>
            <el-icon class="arrow"><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item disabled>
                角色：{{ userStore.roles.join(' / ') || '无' }}
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const activeMenu = computed(() => route.path)

const avatarText = computed(() => {
  const name = userStore.realName || userStore.username || '用'
  return name.charAt(0)
})

// 菜单配置（含权限码，按权限过滤）
const menus = [
  { path: '/dashboard', title: '统计看板', icon: 'Odometer', perm: 'dashboard' },
  {
    title: '基础资料', icon: 'Files', perm: 'masterdata',
    children: [
      { path: '/masterdata/category', title: '商品分类', perm: 'masterdata:category' },
      { path: '/masterdata/product', title: '商品管理', perm: 'masterdata:product' },
      { path: '/masterdata/supplier', title: '供应商管理', perm: 'masterdata:supplier' },
      { path: '/masterdata/customer', title: '客户管理', perm: 'masterdata:customer' },
      { path: '/masterdata/warehouse', title: '仓库管理', perm: 'masterdata:warehouse' },
    ],
  },
  { path: '/purchase', title: '采购管理', icon: 'ShoppingCart', perm: 'purchase' },
  { path: '/sales', title: '销售管理', icon: 'Sell', perm: 'sales' },
  { path: '/inventory', title: '库存管理', icon: 'Box', perm: 'inventory' },
  { path: '/stocktake', title: '盘点管理', icon: 'List', perm: 'stocktake' },
  {
    title: '系统管理', icon: 'Setting', perm: 'system',
    children: [
      { path: '/system/user', title: '用户管理', perm: 'system:user' },
      { path: '/system/role', title: '角色管理', perm: 'system:role' },
    ],
  },
]

const visibleMenus = computed(() => {
  return menus.filter((menu) => {
    if (menu.children) {
      const children = menu.children.filter((c) => userStore.permissions.includes(c.perm))
      menu.children = children
      return children.length > 0
    }
    return userStore.permissions.includes(menu.perm!)
  })
})

function handleCommand(command: string) {
  if (command === 'logout') {
    userStore.logout()
    router.push('/login')
  }
}

onMounted(() => {
  if (!userStore.realName) {
    userStore.fetchInfo().catch(() => {})
  }
})
</script>

<style scoped>
.layout {
  display: flex;
  height: 100%;
  overflow: hidden;
}

/* 侧边栏 */
.sidebar {
  width: var(--sidebar-width);
  background: var(--sidebar-bg);
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}

.logo {
  height: var(--header-height);
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 16px;
  color: #fafafa;
  font-weight: 600;
  font-size: 15px;
  border-bottom: 1px solid #27272a;
}

.logo-icon {
  font-size: 20px;
}

.sidebar-scroll {
  flex: 1;
}

.sidebar-menu {
  --el-menu-bg-color: transparent;
  --el-menu-text-color: var(--sidebar-fg);
  --el-menu-active-color: var(--sidebar-active-fg);
  --el-menu-hover-bg-color: var(--sidebar-active-bg);
  --el-menu-item-height: 44px;
  --el-menu-sub-item-height: 40px;
  border-right: none;
  padding: 8px;
}

.sidebar-menu :deep(.el-menu-item),
.sidebar-menu :deep(.el-sub-menu__title) {
  border-radius: 6px;
  margin-bottom: 2px;
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  background-color: var(--sidebar-active-bg);
}

.sidebar-menu :deep(.el-sub-menu .el-menu) {
  --el-menu-bg-color: transparent;
  --el-menu-hover-bg-color: var(--sidebar-active-bg);
}

/* 主区域 */
.main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  background: var(--muted);
}

.header {
  height: var(--header-height);
  background: var(--background);
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  flex-shrink: 0;
}

.breadcrumb {
  font-size: 14px;
  font-weight: 500;
  color: var(--foreground);
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--foreground);
}

.user-avatar {
  background: var(--primary);
  color: var(--primary-foreground);
  font-size: 13px;
}

.user-name {
  font-size: 14px;
}

.arrow {
  color: var(--muted-foreground);
  font-size: 12px;
}

.content {
  flex: 1;
  overflow: auto;
}
</style>
