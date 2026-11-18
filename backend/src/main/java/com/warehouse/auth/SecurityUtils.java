package com.warehouse.auth;

import com.warehouse.common.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 安全上下文工具类：供 Service 层静态获取当前登录用户信息，避免层层传递用户参数。
 *
 * <p>从 SecurityContextHolder 取出认证对象，principal 为 {@link LoginUser} 时返回，
 * 否则抛出 401 业务异常；未提供会话时由全局异常处理器转成友好响应。</p>
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** 获取当前登录用户，未登录抛 401 业务异常 */
    public static LoginUser getLoginUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser;
        }
        throw new BusinessException(401, "未登录或登录已过期");
    }

    /** 便捷方法：只取当前用户 ID */
    public static Long getUserId() {
        return getLoginUser().getUserId();
    }
}
