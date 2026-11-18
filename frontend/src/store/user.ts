/**
 * Pinia 用户状态（useUserStore）：全局保存登录凭据与当前用户的角色、权限。
 * state：token（鉴权凭据，初始化从 localStorage 恢复）、userId/username/realName（标识与展示名）、
 *        roles（角色列表）、permissions（权限码列表，供菜单与按钮级权限控制）。
 * getters：hasPermission 判断当前用户是否拥有某权限码。
 * actions：login 登录、fetchInfo 拉取用户信息、applyInfo 统一写入、logout 退出清空。
 */
import { defineStore } from 'pinia'
import { login as loginApi, getInfo as getInfoApi } from '@/api'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    userId: null as number | null,
    username: '',
    realName: '',
    roles: [] as string[],
    permissions: [] as string[],
  }),
  getters: {
    /** 判断当前用户是否拥有指定权限码 */
    hasPermission: (state) => (perm: string) => state.permissions.includes(perm),
  },
  actions: {
    /** 登录：调用认证接口，成功后保存返回的 token 与用户信息 */
    async login(form: { username: string; password: string }) {
      const res = await loginApi(form)
      this.applyInfo(res.data)
      return res
    },
    /** 拉取用户信息：刷新页面后凭 token 恢复角色与权限 */
    async fetchInfo() {
      const res = await getInfoApi()
      this.applyInfo(res.data)
      return res.data
    },
    /** 统一写入：把后端返回的用户信息落到 state，并持久化 token */
    applyInfo(data: any) {
      this.token = data.token || this.token
      if (this.token) {
        localStorage.setItem('token', this.token)
      }
      this.userId = data.userId
      this.username = data.username
      this.realName = data.realName
      this.roles = data.roles || []
      this.permissions = data.permissions || []
    },
    /** 退出登录：清空 state 中的用户信息与本地 token */
    logout() {
      this.token = ''
      this.userId = null
      this.username = ''
      this.realName = ''
      this.roles = []
      this.permissions = []
      localStorage.removeItem('token')
    },
  },
})
