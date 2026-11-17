package com.warehouse.auth.dto;

import lombok.Data;

import java.util.List;

/**
 * 登录响应
 */
@Data
public class LoginResponse {

    private String token;

    private Long userId;

    private String username;

    private String realName;

    private List<String> roles;

    private List<String> permissions;
}
