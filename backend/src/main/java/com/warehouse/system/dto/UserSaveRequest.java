package com.warehouse.system.dto;

import lombok.Data;

import java.util.List;

/**
 * 用户保存请求
 */
@Data
public class UserSaveRequest {

    private Long id;

    private String username;

    /** 新增时必填，修改时可空 */
    private String password;

    private String realName;

    private String phone;

    private Integer status;

    private List<Long> roleIds;
}
