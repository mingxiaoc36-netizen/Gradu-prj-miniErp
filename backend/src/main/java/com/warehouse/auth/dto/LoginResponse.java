package com.warehouse.auth.dto;

import lombok.Data;

import java.util.List;

/**
 * 登录响应：登录成功后返回给前端的令牌与用户概览信息，
 * 其中 roles / permissions 供前端控制菜单与按钮的可见性。
 */
@Data
public class LoginResponse {

    /** JWT 令牌，后续请求放入 Authorization 头完成鉴权 */
    private String token;

    /** 用户ID，对应 sys_user.id */
    private Long userId;

    /** 登录账号，对应 sys_user.username */
    private String username;

    /** 用户真实姓名，用于界面显示 */
    private String realName;

    /** 用户拥有的角色编码列表 */
    private List<String> roles;

    /** 用户拥有的权限标识列表 */
    private List<String> permissions;
}
