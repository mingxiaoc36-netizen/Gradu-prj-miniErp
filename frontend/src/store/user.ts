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
    hasPermission: (state) => (perm: string) => state.permissions.includes(perm),
  },
  actions: {
    async login(form: { username: string; password: string }) {
      const res = await loginApi(form)
      this.applyInfo(res.data)
      return res
    },
    async fetchInfo() {
      const res = await getInfoApi()
      this.applyInfo(res.data)
      return res.data
    },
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
