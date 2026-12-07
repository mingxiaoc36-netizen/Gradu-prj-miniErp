/**
 * 按钮级权限辅助：页面通过 hasPerm(code) 控制关键操作按钮的显隐。
 *
 * <p>前端隐藏只是减少无权限用户的无效点击、让不同角色的界面差异更直观；
 * 真正的访问控制仍在后端 @PreAuthorize，即使绕过前端直接调接口也会被 403 拒绝。</p>
 */
import { useUserStore } from '@/store/user'

export function usePermission() {
  const userStore = useUserStore()

  /** 当前登录用户是否拥有指定权限码 */
  const hasPerm = (code: string) => userStore.permissions.includes(code)

  return { hasPerm }
}
