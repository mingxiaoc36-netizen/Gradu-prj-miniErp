package com.warehouse.system.dto;

import lombok.Data;

import java.util.List;

/**
 * 用户保存请求：新增或修改用户时接收表单数据；
 * roleIds 为重新分配给该用户的角色集合，保存时全量覆盖原有角色。
 */
@Data
public class UserSaveRequest {

    /** 用户ID，新增时不传，修改时必传 */
    private Long id;

    /** 登录账号，唯一 */
    private String username;

    /** 新增时必填，修改时可空 */
    private String password;

    /** 用户真实姓名，用于界面显示 */
    private String realName;

    /** 手机号，唯一 */
    private String phone;

    /** 状态：1 启用 / 0 停用；停用后无法登录 */
    private Integer status;

    /** 分配给该用户的角色ID列表，保存时全量覆盖旧角色 */
    private List<Long> roleIds;
}
