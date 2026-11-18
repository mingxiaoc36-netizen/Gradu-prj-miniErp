/**
 * Axios 统一封装：为所有接口配置 baseURL(/api) 与 15s 超时，
 * 并用拦截器集中处理身份鉴权、业务码判定和错误提示，避免各页面重复处理。
 */
import axios from 'axios'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

// 请求拦截器：取出本地 token，按 Bearer 方案写入 Authorization 请求头完成鉴权
request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：先按后端业务码判断，再按 HTTP 状态码兜底；成功时直接返回业务数据体 res
request.interceptors.response.use(
  (response) => {
    const res = response.data
    // 后端约定 code=200 为成功，其他值视为业务失败：弹出错误并拒绝 Promise
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      // 业务码 401：登录失效，清除本地 token 并跳回登录页
      if (res.code === 401) {
        localStorage.removeItem('token')
        window.location.href = '/login'
      }
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (error) => {
    // HTTP 层错误：401 登录过期、403 无权限分别提示，其余展示后端消息或通用网络错误
    const status = error.response?.status
    if (status === 401) {
      ElMessage.error('登录已过期，请重新登录')
      localStorage.removeItem('token')
      window.location.href = '/login'
    } else if (status === 403) {
      ElMessage.error('没有操作权限')
    } else {
      ElMessage.error(error.response?.data?.message || '网络错误')
    }
    return Promise.reject(error)
  }
)

export default request
