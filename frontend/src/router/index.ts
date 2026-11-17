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
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to, _from, next) => {
  document.title = `${to.meta.title || ''} - 小型仓库进销存管理系统`
  const token = localStorage.getItem('token')
  if (to.path === '/login') {
    next()
  } else if (!token) {
    next('/login')
  } else {
    next()
  }
})

export default router
