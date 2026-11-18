package com.warehouse.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登录请求：接收用户的登录凭据，用户名与密码都不能为空；
 * 认证通过后由服务端签发令牌，密码仅用于比对不落库。
 */
@Data
public class LoginRequest {

    /** 登录账号，对应 sys_user.username；必填 */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /** 登录密码明文，服务端与库中密码哈希比对；必填 */
    @NotBlank(message = "密码不能为空")
    private String password;
}
