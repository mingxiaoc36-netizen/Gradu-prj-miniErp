import request from './request'

// ============ 认证 ============
export const login = (data: any) => request.post('/auth/login', data)
export const getInfo = () => request.get('/auth/info')

// ============ 基础资料 ============
export const getCategoryTree = () => request.get('/masterdata/category/tree')
export const addCategory = (data: any) => request.post('/masterdata/category', data)
export const updateCategory = (data: any) => request.put('/masterdata/category', data)
export const deleteCategory = (id: number) => request.delete(`/masterdata/category/${id}`)

export const getProductPage = (params: any) => request.get('/masterdata/product/page', { params })
export const getProductList = () => request.get('/masterdata/product/list')
export const addProduct = (data: any) => request.post('/masterdata/product', data)
export const updateProduct = (data: any) => request.put('/masterdata/product', data)
export const deleteProduct = (id: number) => request.delete(`/masterdata/product/${id}`)

export const getSupplierPage = (params: any) => request.get('/masterdata/supplier/page', { params })
export const getSupplierList = () => request.get('/masterdata/supplier/list')
export const addSupplier = (data: any) => request.post('/masterdata/supplier', data)
export const updateSupplier = (data: any) => request.put('/masterdata/supplier', data)
export const deleteSupplier = (id: number) => request.delete(`/masterdata/supplier/${id}`)

export const getCustomerPage = (params: any) => request.get('/masterdata/customer/page', { params })
export const getCustomerList = () => request.get('/masterdata/customer/list')
export const addCustomer = (data: any) => request.post('/masterdata/customer', data)
export const updateCustomer = (data: any) => request.put('/masterdata/customer', data)
export const deleteCustomer = (id: number) => request.delete(`/masterdata/customer/${id}`)

export const getWarehouseList = () => request.get('/masterdata/warehouse/list')
export const updateWarehouse = (data: any) => request.put('/masterdata/warehouse', data)

// ============ 采购 ============
export const createPurchase = (data: any) => request.post('/purchase', data)
export const updatePurchase = (id: number, data: any) => request.put(`/purchase/${id}`, data)
export const confirmPurchase = (id: number, data: any) => request.post(`/purchase/${id}/confirm`, data)
export const completePurchase = (id: number, data: any) => request.post(`/purchase/${id}/complete`, data)
export const cancelPurchase = (id: number, data: any) => request.post(`/purchase/${id}/cancel`, data)
export const getPurchasePage = (params: any) => request.get('/purchase/page', { params })
export const getPurchaseDetail = (id: number) => request.get(`/purchase/${id}`)

// ============ 销售 ============
export const createSales = (data: any) => request.post('/sales', data)
export const updateSales = (id: number, data: any) => request.put(`/sales/${id}`, data)
export const confirmSales = (id: number, data: any) => request.post(`/sales/${id}/confirm`, data)
export const completeSales = (id: number, data: any) => request.post(`/sales/${id}/complete`, data)
export const cancelSales = (id: number, data: any) => request.post(`/sales/${id}/cancel`, data)
export const getSalesPage = (params: any) => request.get('/sales/page', { params })
export const getSalesDetail = (id: number) => request.get(`/sales/${id}`)

// ============ 库存 ============
export const getInventoryPage = (params: any) => request.get('/inventory/page', { params })
export const getLowStock = () => request.get('/inventory/low-stock')
export const setMinimum = (id: number, data: any) => request.put(`/inventory/${id}/minimum`, data)
export const getRecordPage = (params: any) => request.get('/inventory/record/page', { params })

// ============ 盘点 ============
export const createStocktake = (data: any) => request.post('/stocktake', data)
export const startStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/start`, data)
export const inputStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/input`, data)
export const completeStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/complete`, data)
export const cancelStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/cancel`, data)
export const getStocktakePage = (params: any) => request.get('/stocktake/page', { params })
export const getStocktakeDetail = (id: number) => request.get(`/stocktake/${id}`)

// ============ 系统管理 ============
export const getUserPage = (params: any) => request.get('/system/user/page', { params })
export const addUser = (data: any) => request.post('/system/user', data)
export const updateUser = (data: any) => request.put('/system/user', data)
export const resetPassword = (id: number, data: any) => request.put(`/system/user/${id}/reset-password`, data)

export const getRoleList = () => request.get('/system/role/list')
export const getRolePermissions = (id: number) => request.get(`/system/role/${id}/permissions`)
export const addRole = (data: any) => request.post('/system/role', data)
export const updateRole = (data: any) => request.put('/system/role', data)
export const deleteRole = (id: number) => request.delete(`/system/role/${id}`)
export const getPermissionTree = () => request.get('/system/permission/tree')
