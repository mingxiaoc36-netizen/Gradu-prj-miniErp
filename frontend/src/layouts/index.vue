<template>
  <!--
    帝杰安智慧工厂风格主布局：
    左侧 220px 白色分组导航 + 右侧「标签页 / 面包屑工具栏 / 内容区」三段落。
    结构与帝杰安项目 settings.menu.mode = single 的表现保持一致：
    无顶部通栏，Logo 固定在侧栏顶部，主区域由 50px 标签栏 + 50px 工具栏开场。
  -->
  <div class="layout" :class="{ collapsed }">
    <!-- ==================== 左侧导航 ==================== -->
    <aside class="sidebar">
      <router-link to="/dashboard" class="logo">
        <span class="logo-mark">
          <svg viewBox="0 0 32 32" fill="none" aria-hidden="true">
            <path d="M6 11.2 16 6l10 5.2v10.4L16 27 6 21.6V11.2Z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
            <path d="M6 11.2 16 16.4l10-5.2M16 16.4V27" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" />
            <path d="m11 8.6 10 5.2v5.4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" />
          </svg>
        </span>
        <span class="logo-text">
          <b>仓库管理系统</b>
          <small>WMS · 智慧仓储</small>
        </span>
      </router-link>

      <el-scrollbar class="sidebar-scroll">
        <el-menu :default-active="activeMenu" router class="sidebar-menu">
          <el-menu-item-group title="工作台">
            <el-menu-item index="/dashboard">
              <el-icon><Odometer /></el-icon>
              <span>统计看板</span>
            </el-menu-item>
            <el-menu-item v-if="userStore.permissions.includes('ai:assistant')" index="/ai">
              <el-icon><ChatDotRound /></el-icon>
              <span>AI 助手</span>
            </el-menu-item>
          </el-menu-item-group>

          <el-menu-item-group v-for="group in visibleGroups" :key="group.title" :title="group.title">
            <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">
              <el-icon><component :is="item.icon" /></el-icon>
              <span>{{ item.title }}</span>
            </el-menu-item>
          </el-menu-item-group>
        </el-menu>
      </el-scrollbar>

      <!-- 侧栏底部账户卡片（对应帝杰安 AppAccountButton） -->
      <div class="sidebar-footer">
        <el-dropdown trigger="click" placement="top-start" @command="handleCommand">
          <div class="account" :title="roleText">
            <span class="account-avatar-wrap">
              <span class="account-avatar">{{ avatarText }}</span>
              <span class="account-online" aria-hidden="true" />
            </span>
            <span class="account-meta">
              <b>{{ userStore.realName || userStore.username || '未登录' }}</b>
              <small class="account-role">
                <span class="account-role-text">{{ primaryRole }}</span>
                <span v-if="extraRoleCount" class="account-role-more">+{{ extraRoleCount }}</span>
              </small>
            </span>
            <el-icon class="account-arrow"><ArrowDown /></el-icon>
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item disabled>
                当前角色：{{ primaryRole }}<template v-if="extraRoleCount"> · 共 {{ extraRoleCount + 1 }} 个角色</template>
              </el-dropdown-item>
              <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </aside>

    <!-- ==================== 右侧主区域 ==================== -->
    <div class="main">
      <!-- 标签栏 -->
      <div class="tabbar">
        <div class="tabs">
          <div
            v-for="tab in tabs"
            :key="tab.path"
            class="tab"
            :class="{ active: tab.path === route.path }"
            @click="go(tab.path)"
          >
            <el-icon v-if="tab.icon" class="tab-icon">
              <component :is="tab.icon" />
            </el-icon>
            <span class="tab-title">{{ tab.title }}</span>
            <span
              v-if="tab.path !== '/dashboard'"
              class="tab-close"
              title="关闭标签"
              @click.stop="closeTab(tab.path)"
            >
              <el-icon><Close /></el-icon>
            </span>
          </div>
        </div>
        <div class="tabbar-tools">
          <el-tooltip content="关闭其他标签" placement="bottom">
            <button class="icon-btn" type="button" :disabled="tabs.length <= 1" @click="closeOtherTabs">
              <el-icon><CircleClose /></el-icon>
            </button>
          </el-tooltip>
        </div>
      </div>

      <!-- 工具栏：面包屑 + 工具按钮 -->
      <div class="toolbar">
        <div class="breadcrumb">
          <el-icon class="breadcrumb-home"><HomeFilled /></el-icon>
          <span class="crumb">首页</span>
          <template v-if="route.path !== '/dashboard'">
            <span class="crumb-sep">/</span>
            <span v-if="currentGroup" class="crumb">{{ currentGroup }}</span>
            <span v-if="currentGroup" class="crumb-sep">/</span>
            <span class="crumb current">{{ route.meta.title }}</span>
          </template>
        </div>

        <div class="toolbar-actions">
          <el-tooltip :content="collapsed ? '展开菜单' : '收起菜单'" placement="bottom">
            <button class="icon-btn" type="button" @click="collapsed = !collapsed">
              <el-icon><Expand v-if="collapsed" /><Fold v-else /></el-icon>
            </button>
          </el-tooltip>
          <el-tooltip content="刷新当前页" placement="bottom">
            <button class="icon-btn" type="button" @click="reloadPage">
              <el-icon><RefreshRight /></el-icon>
            </button>
          </el-tooltip>
          <el-tooltip :content="isFullscreen ? '退出全屏' : '全屏显示'" placement="bottom">
            <button class="icon-btn" type="button" @click="toggleFullscreen">
              <el-icon><Aim v-if="isFullscreen" /><FullScreen v-else /></el-icon>
            </button>
          </el-tooltip>

          <span class="toolbar-divider" />

          <el-dropdown trigger="click" @command="handleCommand">
            <span class="user-chip">
              <el-avatar :size="28" class="user-avatar">{{ avatarText }}</el-avatar>
              <span class="user-name">{{ userStore.realName || userStore.username }}</span>
              <el-icon class="user-arrow"><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                当前角色：{{ primaryRole }}<template v-if="extraRoleCount"> · 共 {{ extraRoleCount + 1 }} 个角色</template>
              </el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <!-- 内容区 -->
      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" :key="route.path" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
/*
 * 主布局：重构为帝杰安智慧工厂的「单侧栏 + 标签页 + 工具栏」结构。
 * 保留原有权限过滤、刷新恢复用户信息、退出登录逻辑；
 * 新增：标签页（可关闭、会话内记忆）、侧栏折叠、全屏切换、页面刷新。
 */
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

// ===== 侧栏折叠状态 =====
const collapsed = ref(false)

// ===== 全屏状态 =====
const isFullscreen = ref(false)

// ===== 当前高亮菜单 =====
const activeMenu = computed(() => route.path)

// ===== 头像文字：取姓名首字 =====
const avatarText = computed(() => {
  const name = userStore.realName || userStore.username || '用'
  return name.charAt(0)
})

// ===== 角色展示名 =====
const ROLE_LABELS: Record<string, string> = {
  ADMIN: '系统管理员',
  BUYER: '采购员',
  SELLER: '销售员',
  KEEPER: '仓库管理员',
  MANAGER: '经营管理者',
}
const roleNames = computed(() =>
  userStore.roles.map((role) => ROLE_LABELS[role] || role).filter(Boolean),
)
// 完整角色列表用于下拉与悬停提示
const roleText = computed(() => (roleNames.value.length ? roleNames.value.join(' / ') : '系统用户'))
// 侧栏只展示主角色，其余角色用 +N 表示，避免长角色串撑乱底部卡片
const primaryRole = computed(() => roleNames.value[0] || '系统用户')
const extraRoleCount = computed(() => Math.max(roleNames.value.length - 1, 0))

// ===== 菜单配置（按权限过滤，分组标题与帝杰安分组菜单一致） =====
interface MenuItem {
  path: string
  title: string
  icon: string
  perm: string
}

const menuGroups: { title: string; items: MenuItem[] }[] = [
  {
    title: '基础数据',
    items: [
      { path: '/masterdata/category', title: '商品分类', icon: 'Files', perm: 'masterdata:category' },
      { path: '/masterdata/product', title: '商品管理', icon: 'Goods', perm: 'masterdata:product' },
      { path: '/masterdata/supplier', title: '供应商管理', icon: 'OfficeBuilding', perm: 'masterdata:supplier' },
      { path: '/masterdata/customer', title: '客户管理', icon: 'User', perm: 'masterdata:customer' },
      { path: '/masterdata/warehouse', title: '仓库管理', icon: 'House', perm: 'masterdata:warehouse' },
    ],
  },
  {
    title: '业务中心',
    items: [
      { path: '/purchase', title: '采购管理', icon: 'ShoppingCart', perm: 'purchase' },
      { path: '/sales', title: '销售管理', icon: 'Sell', perm: 'sales' },
      { path: '/inventory', title: '库存管理', icon: 'Box', perm: 'inventory' },
      { path: '/stocktake', title: '盘点管理', icon: 'List', perm: 'stocktake' },
      { path: '/analytics/risk', title: '风险分析', icon: 'TrendCharts', perm: 'dashboard' },
    ],
  },
  {
    title: '系统设置',
    items: [
      { path: '/system/user', title: '用户管理', icon: 'UserFilled', perm: 'system:user' },
      { path: '/system/role', title: '角色管理', icon: 'Avatar', perm: 'system:role' },
      { path: '/system/ai-config', title: '大模型配置', icon: 'Cpu', perm: 'ai:config' },
    ],
  },
]

// 过滤权限后仍保留分组；空分组自动隐藏
const visibleGroups = computed(() =>
  menuGroups
    .map((group) => ({
      ...group,
      items: group.items.filter((item) => userStore.permissions.includes(item.perm)),
    }))
    .filter((group) => group.items.length > 0),
)

// 面包屑所属分组
const currentGroup = computed(() => {
  for (const group of menuGroups) {
    if (group.items.some((item) => item.path === route.path)) {
      return group.title
    }
  }
  return ''
})

// ===== 标签页（会话内记忆） =====
interface TabItem {
  path: string
  title: string
  icon?: string
}

const TAB_STORAGE_KEY = 'warehouse-open-tabs'
const HOME_TAB: TabItem = { path: '/dashboard', title: '统计看板', icon: 'Odometer' }
const tabs = ref<TabItem[]>([HOME_TAB])

function restoreTabs() {
  try {
    const saved = JSON.parse(sessionStorage.getItem(TAB_STORAGE_KEY) || '[]')
    if (Array.isArray(saved)) {
      const valid = saved.filter(
        (item): item is TabItem =>
          item && typeof item.path === 'string' && typeof item.title === 'string',
      )
      const merged = [HOME_TAB, ...valid.filter((item) => item.path !== HOME_TAB.path)]
      tabs.value = merged
    }
  } catch {
    tabs.value = [HOME_TAB]
  }
}

function persistTabs() {
  sessionStorage.setItem(TAB_STORAGE_KEY, JSON.stringify(tabs.value))
}

function addTab() {
  const title = route.meta.title as string | undefined
  if (!title) {
    return
  }
  if (!tabs.value.some((tab) => tab.path === route.path)) {
    tabs.value.push({ path: route.path, title, icon: route.meta.icon as string | undefined })
    persistTabs()
  }
}

function go(path: string) {
  if (path !== route.path) {
    router.push(path)
  }
}

function closeTab(path: string) {
  const index = tabs.value.findIndex((tab) => tab.path === path)
  if (index === -1) {
    return
  }
  tabs.value.splice(index, 1)
  persistTabs()
  if (path === route.path) {
    const next = tabs.value[index] || tabs.value[index - 1] || HOME_TAB
    router.push(next.path)
  }
}

// 关闭除首页与当前页之外的其他标签
function closeOtherTabs() {
  tabs.value = tabs.value.filter((tab) => tab.path === HOME_TAB.path || tab.path === route.path)
  if (!tabs.value.some((tab) => tab.path === HOME_TAB.path)) {
    tabs.value.unshift(HOME_TAB)
  }
  persistTabs()
}

// 路由变化时同步标签页与浏览器标题
watch(
  () => route.path,
  () => {
    addTab()
    const title = route.meta.title as string | undefined
    document.title = `${title || ''} - 仓库管理系统`
  },
  { immediate: true },
)

// ===== 刷新 / 全屏 =====
function reloadPage() {
  window.location.reload()
}

async function toggleFullscreen() {
  try {
    if (!document.fullscreenElement) {
      await document.documentElement.requestFullscreen()
    } else {
      await document.exitFullscreen()
    }
  } catch {
    // 浏览器不支持时静默忽略
  }
}

function syncFullscreen() {
  isFullscreen.value = !!document.fullscreenElement
}

// ===== 用户下拉 =====
function handleCommand(command: string) {
  if (command === 'logout') {
    userStore.logout()
    sessionStorage.removeItem(TAB_STORAGE_KEY)
    router.push('/login')
  }
}

onMounted(() => {
  restoreTabs()
  addTab()
  document.addEventListener('fullscreenchange', syncFullscreen)
  if (!userStore.realName) {
    userStore.fetchInfo().catch(() => {})
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('fullscreenchange', syncFullscreen)
})
</script>

<style scoped>
/* ==================== 布局骨架 ==================== */
.layout {
  display: flex;
  width: 100%;
  height: 100%;
  overflow: hidden;
  background: var(--surface-page);
}

/* ==================== 侧边栏 ==================== */
.sidebar {
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
  width: var(--sidebar-width);
  height: 100%;
  background: var(--surface);
  border-right: 1px solid var(--border-subtle);
  transition: width 0.25s ease;
}

.logo {
  display: flex;
  flex-shrink: 0;
  gap: 10px;
  align-items: center;
  height: var(--logo-height);
  padding: 0 16px;
  border-bottom: 1px solid var(--border-subtle);
  transition: padding 0.25s ease;
}

.logo-mark {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 30px;
  height: 30px;
  color: #fff;
  background: linear-gradient(145deg, #2f6bff 0%, #1552ff 55%, #0b3ed6 100%);
  border-radius: 8px;
  box-shadow: 0 2px 6px rgba(21, 82, 255, 0.28);
}

.logo-mark svg {
  width: 20px;
  height: 20px;
}

.logo-text {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
}

.logo-text b {
  font-size: 15px;
  font-weight: 600;
  line-height: 20px;
  color: var(--text-strong);
  letter-spacing: 0.01em;
}

.logo-text small {
  font-size: 9px;
  font-weight: 600;
  line-height: 12px;
  color: var(--text-disabled);
  letter-spacing: 0.16em;
}

.sidebar-scroll {
  flex: 1;
  min-height: 0;
}

.sidebar-menu {
  --el-menu-bg-color: transparent;
  --el-menu-text-color: #384454;
  --el-menu-active-color: var(--primary);
  --el-menu-hover-bg-color: var(--interactive-hover);
  --el-menu-item-height: 36px;
  --el-menu-sub-item-height: 34px;
  padding: 8px;
  border-right: none;
}

.sidebar-menu :deep(.el-menu-item) {
  height: 36px;
  padding-left: 10px !important;
  margin: 2px 0;
  font-size: 13.5px;
  font-weight: 400;
  line-height: 36px;
  color: #384454;
  border-radius: 6px;
}

.sidebar-menu :deep(.el-menu-item .el-icon) {
  width: 18px;
  margin-right: 9px;
  font-size: 17px;
  color: var(--text-secondary);
}

.sidebar-menu :deep(.el-menu-item:hover) {
  color: var(--text-strong);
  background: var(--interactive-hover);
}

.sidebar-menu :deep(.el-menu-item.is-active) {
  font-weight: 500;
  color: var(--primary);
  background: var(--interactive-selected);
}

.sidebar-menu :deep(.el-menu-item.is-active .el-icon) {
  color: var(--primary);
}

.sidebar-menu :deep(.el-menu-item-group__title) {
  padding: 14px 10px 6px;
  font-size: 11px;
  font-weight: 600;
  line-height: 16px;
  color: var(--text-disabled);
  letter-spacing: 0.08em;
}

.sidebar-footer {
  flex-shrink: 0;
  padding: 10px;
  border-top: 1px solid var(--border-subtle);
}

.sidebar-footer :deep(.el-dropdown) {
  display: block;
  width: 100%;
}

.account {
  display: flex;
  gap: 9px;
  align-items: center;
  width: 100%;
  padding: 8px;
  cursor: pointer;
  background: var(--surface-subtle);
  border: 1px solid var(--border-subtle);
  border-radius: 8px;
  transition: background-color 0.15s, border-color 0.15s, box-shadow 0.15s;
}

.account:hover {
  background: var(--surface);
  border-color: var(--primary-soft-border);
  box-shadow: 0 2px 8px -4px rgba(16, 24, 40, 0.14);
}

.account-avatar-wrap {
  position: relative;
  display: inline-flex;
  flex-shrink: 0;
}

.account-avatar {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(145deg, #4a7bff, #1552ff);
  border-radius: 50%;
}

/* 在线状态点，让账户卡更像帝杰安的账户按钮 */
.account-online {
  position: absolute;
  right: -1px;
  bottom: -1px;
  width: 9px;
  height: 9px;
  background: var(--success);
  border: 2px solid var(--surface);
  border-radius: 50%;
}

.account-meta {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
}

.account-meta b {
  overflow: hidden;
  font-size: 13px;
  font-weight: 600;
  line-height: 17px;
  color: var(--text-strong);
  text-overflow: ellipsis;
}

.account-role {
  display: flex;
  gap: 4px;
  align-items: center;
  min-width: 0;
  font-size: 11px;
  line-height: 15px;
  color: var(--text-secondary);
}

.account-role-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.account-role-more {
  flex-shrink: 0;
  padding: 0 5px;
  font-size: 10px;
  font-weight: 500;
  line-height: 14px;
  color: var(--primary);
  background: var(--primary-soft);
  border-radius: 999px;
}

.account-arrow {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--text-disabled);
  transition: transform 0.15s;
}

.account:hover .account-arrow {
  color: var(--text-secondary);
  transform: translateY(1px);
}

/* ==================== 主区域 ==================== */
.main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  height: 100%;
  background: var(--surface-page);
}

/* 标签栏 */
.tabbar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  height: var(--tabbar-height);
  background: var(--surface);
  border-bottom: 1px solid var(--border-subtle);
}

.tabs {
  display: flex;
  flex: 1;
  height: 100%;
  overflow-x: auto;
  overflow-y: hidden;
  scrollbar-width: none;
}

.tabs::-webkit-scrollbar {
  display: none;
}

.tab {
  position: relative;
  display: flex;
  flex-shrink: 0;
  gap: 6px;
  align-items: center;
  min-width: 150px;
  max-width: 220px;
  height: 100%;
  padding: 0 12px;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  border-right: 1px solid var(--border-subtle);
  transition: color 0.15s, background-color 0.15s;
}

.tab:hover {
  color: var(--text-strong);
  background: rgba(244, 244, 245, 0.6);
}

.tab.active {
  font-weight: 500;
  color: var(--text-strong);
  background: var(--accent);
}

.tab.active::after {
  position: absolute;
  right: 0;
  bottom: 0;
  left: 0;
  height: 2px;
  content: "";
  background: var(--primary);
}

.tab-icon {
  flex-shrink: 0;
  font-size: 14px;
  color: var(--text-disabled);
}

.tab.active .tab-icon {
  color: var(--primary);
}

.tab-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tab-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  font-size: 12px;
  color: var(--text-disabled);
  border-radius: 50%;
  transition: color 0.15s, background-color 0.15s;
}

.tab-close:hover {
  color: var(--text-strong);
  background: rgba(24, 24, 27, 0.08);
}

.tabbar-tools {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  padding: 0 8px;
  border-left: 1px solid var(--border-subtle);
}

/* 工具栏 */
.toolbar {
  display: flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: space-between;
  height: var(--toolbar-height);
  padding: 0 16px;
  background: var(--surface);
  border-bottom: 1px solid var(--border-subtle);
}

.breadcrumb {
  display: flex;
  gap: 7px;
  align-items: center;
  min-width: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.breadcrumb-home {
  font-size: 15px;
  color: var(--text-disabled);
}

.crumb {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.crumb.current {
  font-weight: 600;
  color: var(--text-strong);
}

.crumb-sep {
  color: var(--text-disabled);
}

.toolbar-actions {
  display: flex;
  flex-shrink: 0;
  gap: 6px;
  align-items: center;
}

.icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  padding: 0;
  font-size: 16px;
  color: var(--text-secondary);
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 6px;
  transition: color 0.15s, background-color 0.15s;
}

.icon-btn:hover {
  color: var(--primary);
  background: var(--interactive-hover);
}

.icon-btn:disabled {
  color: var(--text-disabled);
  cursor: not-allowed;
  background: transparent;
  opacity: 0.55;
}

.toolbar-divider {
  width: 1px;
  height: 18px;
  margin: 0 4px;
  background: var(--border-subtle);
}

.user-chip {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 3px 8px 3px 4px;
  cursor: pointer;
  border-radius: 6px;
  transition: background-color 0.15s;
}

.user-chip:hover {
  background: var(--interactive-hover);
}

.user-avatar {
  font-size: 12px;
  background: linear-gradient(145deg, #4a7bff, #1552ff);
}

.user-name {
  max-width: 120px;
  overflow: hidden;
  font-size: 13px;
  font-weight: 500;
  color: var(--text-strong);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-arrow {
  font-size: 12px;
  color: var(--text-disabled);
}

/* 内容区 */
.content {
  flex: 1;
  min-height: 0;
  /* 内容区自身不滚动：整页固定，滚动交给各页面内部的列表容器 */
  overflow: hidden;
}

/* ==================== 折叠态 ==================== */
.collapsed .sidebar {
  width: 64px;
}

.collapsed .logo {
  justify-content: center;
  padding: 0;
}

.collapsed .logo-text {
  display: none;
}

.collapsed .sidebar-menu {
  padding: 8px 6px;
}

.collapsed .sidebar-menu :deep(.el-menu-item) {
  padding: 0 !important;
  justify-content: center;
}

.collapsed .sidebar-menu :deep(.el-menu-item .el-icon) {
  margin-right: 0;
}

.collapsed .sidebar-menu :deep(.el-menu-item span) {
  display: none;
}

.collapsed .sidebar-menu :deep(.el-menu-item-group__title) {
  display: none;
}

.collapsed .sidebar-footer {
  padding: 10px 6px;
}

.collapsed .account {
  justify-content: center;
  padding: 6px 0;
}

.collapsed .account-meta,
.collapsed .account-arrow {
  display: none;
}

/* ==================== 页面切换动画 ==================== */
.page-fade-enter-active,
.page-fade-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.page-fade-enter-from {
  opacity: 0;
  transform: translateY(6px);
}

.page-fade-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

/* ==================== 响应式 ==================== */
@media (max-width: 1024px) {
  .sidebar {
    width: 64px;
  }

  .logo {
    justify-content: center;
    padding: 0;
  }

  .logo-text,
  .account-meta,
  .account-arrow {
    display: none;
  }

  .sidebar-menu {
    padding: 8px 6px;
  }

  .sidebar-menu :deep(.el-menu-item) {
    padding: 0 !important;
    justify-content: center;
  }

  .sidebar-menu :deep(.el-menu-item .el-icon) {
    margin-right: 0;
  }

  .sidebar-menu :deep(.el-menu-item span),
  .sidebar-menu :deep(.el-menu-item-group__title) {
    display: none;
  }

  .account {
    justify-content: center;
    padding: 6px 0;
  }

  .user-name {
    display: none;
  }
}
</style>
