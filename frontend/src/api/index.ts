import request from './request'

/**
 * 集中式 API 层：按业务模块把后端接口封装成函数，页面只调用本文件函数、不直接写请求地址，
 * 便于统一维护接口路径与参数；每个函数注释标明对应的后端接口路径与用途。
 */

// ============ 认证 ============
/** POST /auth/login：用户名密码登录，换取 token */
export const login = (data: any) => request.post('/auth/login', data)
/** GET /auth/info：获取当前登录用户信息（含角色与权限码） */
export const getInfo = () => request.get('/auth/info')

// ============ 基础资料 ============
// —— 商品分类 ——
/** GET /masterdata/category/tree：获取商品分类树 */
export const getCategoryTree = () => request.get('/masterdata/category/tree')
/** POST /masterdata/category：新增商品分类 */
export const addCategory = (data: any) => request.post('/masterdata/category', data)
/** PUT /masterdata/category：修改商品分类 */
export const updateCategory = (data: any) => request.put('/masterdata/category', data)
/** DELETE /masterdata/category/{id}：删除商品分类 */
export const deleteCategory = (id: number) => request.delete(`/masterdata/category/${id}`)

// —— 商品 ——
/** GET /masterdata/product/page：分页查询商品 */
export const getProductPage = (params: any) => request.get('/masterdata/product/page', { params })
/** GET /masterdata/product/list：获取全部商品（供下拉选择） */
export const getProductList = () => request.get('/masterdata/product/list')
/** POST /masterdata/product：新增商品 */
export const addProduct = (data: any) => request.post('/masterdata/product', data)
/** PUT /masterdata/product：修改商品 */
export const updateProduct = (data: any) => request.put('/masterdata/product', data)
/** DELETE /masterdata/product/{id}：删除商品 */
export const deleteProduct = (id: number) => request.delete(`/masterdata/product/${id}`)

// —— 供应商 ——
/** GET /masterdata/supplier/page：分页查询供应商 */
export const getSupplierPage = (params: any) => request.get('/masterdata/supplier/page', { params })
/** GET /masterdata/supplier/list：获取全部供应商（供下拉选择） */
export const getSupplierList = () => request.get('/masterdata/supplier/list')
/** POST /masterdata/supplier：新增供应商 */
export const addSupplier = (data: any) => request.post('/masterdata/supplier', data)
/** PUT /masterdata/supplier：修改供应商 */
export const updateSupplier = (data: any) => request.put('/masterdata/supplier', data)
/** DELETE /masterdata/supplier/{id}：删除供应商 */
export const deleteSupplier = (id: number) => request.delete(`/masterdata/supplier/${id}`)

// —— 客户 ——
/** GET /masterdata/customer/page：分页查询客户 */
export const getCustomerPage = (params: any) => request.get('/masterdata/customer/page', { params })
/** GET /masterdata/customer/list：获取全部客户（供下拉选择） */
export const getCustomerList = () => request.get('/masterdata/customer/list')
/** POST /masterdata/customer：新增客户 */
export const addCustomer = (data: any) => request.post('/masterdata/customer', data)
/** PUT /masterdata/customer：修改客户 */
export const updateCustomer = (data: any) => request.put('/masterdata/customer', data)
/** DELETE /masterdata/customer/{id}：删除客户 */
export const deleteCustomer = (id: number) => request.delete(`/masterdata/customer/${id}`)

// —— 仓库 ——
/** GET /masterdata/warehouse/list：获取仓库列表 */
export const getWarehouseList = () => request.get('/masterdata/warehouse/list')
/** PUT /masterdata/warehouse：修改仓库信息 */
export const updateWarehouse = (data: any) => request.put('/masterdata/warehouse', data)
/** GET /masterdata/warehouse/{id}/overview：获取仓库概况（库存种类/总量/低库存数） */
export const getWarehouseOverview = (id: number) => request.get(`/masterdata/warehouse/${id}/overview`)

// ============ 采购 ============
/** POST /purchase：新建采购单 */
export const createPurchase = (data: any) => request.post('/purchase', data)
/** PUT /purchase/{id}：修改采购单（草稿状态） */
export const updatePurchase = (id: number, data: any) => request.put(`/purchase/${id}`, data)
/** POST /purchase/{id}/confirm：确认采购单，进入待入库 */
export const confirmPurchase = (id: number, data: any) => request.post(`/purchase/${id}/confirm`, data)
/** POST /purchase/{id}/complete：完成采购入库，增加库存 */
export const completePurchase = (id: number, data: any) => request.post(`/purchase/${id}/complete`, data)
/** POST /purchase/{id}/cancel：取消采购单 */
export const cancelPurchase = (id: number, data: any) => request.post(`/purchase/${id}/cancel`, data)
/** GET /purchase/page：分页查询采购单 */
export const getPurchasePage = (params: any) => request.get('/purchase/page', { params })
/** GET /purchase/{id}：查询采购单详情（含明细） */
export const getPurchaseDetail = (id: number) => request.get(`/purchase/${id}`)

// ============ 销售 ============
/** POST /sales：新建销售单 */
export const createSales = (data: any) => request.post('/sales', data)
/** PUT /sales/{id}：修改销售单（草稿状态） */
export const updateSales = (id: number, data: any) => request.put(`/sales/${id}`, data)
/** POST /sales/{id}/confirm：确认销售单，进入待出库 */
export const confirmSales = (id: number, data: any) => request.post(`/sales/${id}/confirm`, data)
/** POST /sales/{id}/complete：完成销售出库，扣减库存 */
export const completeSales = (id: number, data: any) => request.post(`/sales/${id}/complete`, data)
/** POST /sales/{id}/cancel：取消销售单 */
export const cancelSales = (id: number, data: any) => request.post(`/sales/${id}/cancel`, data)
/** GET /sales/page：分页查询销售单 */
export const getSalesPage = (params: any) => request.get('/sales/page', { params })
/** GET /sales/{id}：查询销售单详情（含明细） */
export const getSalesDetail = (id: number) => request.get(`/sales/${id}`)

// ============ 库存 ============
/** GET /inventory/page：分页查询各仓库商品库存 */
export const getInventoryPage = (params: any) => request.get('/inventory/page', { params })
/** GET /inventory/low-stock：查询低于最低库存的商品（库存预警） */
export const getLowStock = () => request.get('/inventory/low-stock')
/** PUT /inventory/{id}/minimum：设置商品最低库存阈值 */
export const setMinimum = (id: number, data: any) => request.put(`/inventory/${id}/minimum`, data)
/** GET /inventory/record/page：分页查询库存变动流水 */
export const getRecordPage = (params: any) => request.get('/inventory/record/page', { params })

// ============ 盘点 ============
/** POST /stocktake：新建盘点单 */
export const createStocktake = (data: any) => request.post('/stocktake', data)
/** POST /stocktake/{id}/start：开始盘点，锁定盘点范围 */
export const startStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/start`, data)
/** POST /stocktake/{id}/input：录入盘点实际数量 */
export const inputStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/input`, data)
/** POST /stocktake/{id}/complete：完成盘点，按盈亏调整库存 */
export const completeStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/complete`, data)
/** POST /stocktake/{id}/cancel：取消盘点单 */
export const cancelStocktake = (id: number, data: any) => request.post(`/stocktake/${id}/cancel`, data)
/** GET /stocktake/page：分页查询盘点单 */
export const getStocktakePage = (params: any) => request.get('/stocktake/page', { params })
/** GET /stocktake/{id}：查询盘点单详情（含盘点明细） */
export const getStocktakeDetail = (id: number) => request.get(`/stocktake/${id}`)

// ============ 系统管理 ============
// —— 用户 ——
/** GET /system/user/list：获取启用用户列表（供负责人等下拉选择） */
export const getUserList = () => request.get('/system/user/list')
/** GET /system/user/page：分页查询系统用户 */
export const getUserPage = (params: any) => request.get('/system/user/page', { params })
/** POST /system/user：新增用户 */
export const addUser = (data: any) => request.post('/system/user', data)
/** PUT /system/user：修改用户信息 */
export const updateUser = (data: any) => request.put('/system/user', data)
/** PUT /system/user/{id}/reset-password：重置指定用户密码 */
export const resetPassword = (id: number, data: any) => request.put(`/system/user/${id}/reset-password`, data)

// —— 角色与权限 ——
/** GET /system/role/list：获取角色列表 */
export const getRoleList = () => request.get('/system/role/list')
/** GET /system/role/{id}/permissions：查询角色已分配的权限 */
export const getRolePermissions = (id: number) => request.get(`/system/role/${id}/permissions`)
/** POST /system/role：新增角色 */
export const addRole = (data: any) => request.post('/system/role', data)
/** PUT /system/role：修改角色及其权限 */
export const updateRole = (data: any) => request.put('/system/role', data)
/** DELETE /system/role/{id}：删除角色 */
export const deleteRole = (id: number) => request.delete(`/system/role/${id}`)
/** GET /system/permission/tree：获取权限树（供角色授权勾选） */
export const getPermissionTree = () => request.get('/system/permission/tree')

// ============ 统计分析 ============
/** GET /analytics/overview：经营统计总览（金额、单量、日序列、排行、分类占比） */
export const getAnalyticsOverview = (params?: any) => request.get('/analytics/overview', { params })
/** GET /analytics/inventory-risk：库存风险诊断（水位、动销、提前期、逐日投影、风险等级） */
export const getInventoryRisk = (params?: any) => request.get('/analytics/inventory-risk', { params })
/** GET /analytics/purchase-suggestion：采购建议（目标库存、建议量、催交提示），只读 */
export const getPurchaseSuggestion = (params?: any) => request.get('/analytics/purchase-suggestion', { params })

// ============ AI 助手 ============
/** POST /ai/chat：自然语言对话（查数、风险解释、采购建议），单独 60s 超时 */
export const sendAiChat = (data: any) => request.post('/ai/chat', data, { timeout: 60000 })
/** POST /ai/extract：从一段文本中识别供应商/客户/商品字段，用于新增表单智能回填，60s 超时 */
export const extractAiFields = (data: any) => request.post('/ai/extract', data, { timeout: 60000 })
/** GET /ai/config：读取大模型配置（密钥脱敏） */
export const getAiConfig = () => request.get('/ai/config')
/** PUT /ai/config：保存大模型配置（密钥留空表示不修改） */
export const updateAiConfig = (data: any) => request.put('/ai/config', data)
/** POST /ai/config/test：用未保存候选值测试大模型连通性 */
export const testAiConfig = (data: any) => request.post('/ai/config/test', data, { timeout: 60000 })
/** GET /ai/operation-logs：分页查询 AI 工具调用审计日志（仅 ADMIN） */
export const getAiOperationLogs = (params: any) => request.get('/ai/operation-logs', { params })
