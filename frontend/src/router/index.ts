/**
 * 路由配置
 * 结构：/login 为独立登录页；'/' 是布局父路由，其 children 为各业务页面，
 *       访问 / 重定向到 /dashboard；页面组件用动态 import 按需加载以减小首屏体积。
 * meta：title 用于浏览器标签与顶部面包屑；icon 为菜单图标名；perm 为权限码，
 *       布局组件据此过滤当前用户可见的菜单。
 * 全局前置守卫：按目标标题设置 document.title 并校验 token——登录页直接放行，
 *       其余页面无 token 则跳回 /login；菜单级权限过滤在 layouts/index.vue 中完成。
 */
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录' },
  },
  {
    path: '/',
    component: () => import('@/layouts/index.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '统计看板', icon: 'Odometer', perm: 'dashboard' },
      },
      {
        path: 'ai',
        name: 'AiAssistant',
        component: () => import('@/views/ai/index.vue'),
        meta: { title: 'AI 助手', icon: 'ChatDotRound', perm: 'ai:assistant' },
      },
      {
        path: 'masterdata/category',
        name: 'Category',
        component: () => import('@/views/masterdata/category.vue'),
        meta: { title: '商品分类', icon: 'Files', perm: 'masterdata:category' },
      },
      {
        path: 'masterdata/product',
        name: 'Product',
        component: () => import('@/views/masterdata/product.vue'),
        meta: { title: '商品管理', icon: 'Goods', perm: 'masterdata:product' },
      },
      {
        path: 'masterdata/supplier',
        name: 'Supplier',
        component: () => import('@/views/masterdata/supplier.vue'),
        meta: { title: '供应商管理', icon: 'OfficeBuilding', perm: 'masterdata:supplier' },
      },
      {
        path: 'masterdata/customer',
        name: 'Customer',
        component: () => import('@/views/masterdata/customer.vue'),
        meta: { title: '客户管理', icon: 'User', perm: 'masterdata:customer' },
      },
      {
        path: 'masterdata/warehouse',
        name: 'Warehouse',
        component: () => import('@/views/masterdata/warehouse.vue'),
        meta: { title: '仓库管理', icon: 'House', perm: 'masterdata:warehouse' },
      },
      {
        path: 'purchase',
        name: 'Purchase',
        component: () => import('@/views/purchase/index.vue'),
        meta: { title: '采购管理', icon: 'ShoppingCart', perm: 'purchase' },
      },
      {
        path: 'sales',
        name: 'Sales',
        component: () => import('@/views/sales/index.vue'),
        meta: { title: '销售管理', icon: 'Sell', perm: 'sales' },
      },
      {
        path: 'inventory',
        name: 'Inventory',
        component: () => import('@/views/inventory/index.vue'),
        meta: { title: '库存管理', icon: 'Box', perm: 'inventory' },
      },
      {
        path: 'analytics/risk',
        name: 'InventoryRisk',
        component: () => import('@/views/analytics/risk.vue'),
        meta: { title: '库存风险分析', icon: 'TrendCharts', perm: 'dashboard' },
      },
      {
        path: 'stocktake',
        name: 'Stocktake',
        component: () => import('@/views/stocktake/index.vue'),
        meta: { title: '盘点管理', icon: 'List', perm: 'stocktake' },
      },
      {
        path: 'system/user',
        name: 'SystemUser',
        component: () => import('@/views/system/user.vue'),
        meta: { title: '用户管理', icon: 'UserFilled', perm: 'system:user' },
      },
      {
        path: 'system/role',
        name: 'SystemRole',
        component: () => import('@/views/system/role.vue'),
        meta: { title: '角色管理', icon: 'Avatar', perm: 'system:role' },
      },
      {
        path: 'system/ai-config',
        name: 'SystemAiConfig',
        component: () => import('@/views/system/ai-config.vue'),
        meta: { title: '大模型配置', icon: 'Cpu', perm: 'ai:config' },
      },
    ],
  },
  {
    // 兜底路由：未定义的地址统一跳到 404 页，避免内容区空白
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { title: '页面不存在' },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 全局前置守卫：每次跳转先更新浏览器标题，再按 token 控制登录访问
router.beforeEach((to, _from, next) => {
  document.title = `${to.meta.title || ''} - 仓库管理系统`
  const token = localStorage.getItem('token')
  if (to.path === '/login') {
    // 已登录时再访问登录页，直接进入看板，避免重复登录
    if (token) {
      next('/dashboard')
    } else {
      next()
    }
  } else if (!token) {
    next('/login')
  } else {
    next()
  }
})

export default router
