package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客户档案：维护销售对象的编码、名称与联系人信息，作为销售单的客户来源；
 * 停用后不再出现在可选列表中，历史单据仍保留原客户信息。
 */
@Data
@TableName("customer")
public class Customer {

    /** 自增主键，唯一标识一个客户 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 客户编码，VARCHAR(30) 且唯一，业务上识别客户的编号 */
    private String customerCode;

    /** 客户名称，VARCHAR(150) */
    private String customerName;

    /** 联系人姓名，便于业务对接 */
    private String contactName;

    /** 联系电话，唯一约束，避免同一电话重复建档 */
    private String phone;

    /** 联系地址，用于送货与对账联系 */
    private String address;

    /** 状态：1 启用 / 0 停用；停用后不可再被新单据引用 */
    private Integer status;

    /** 建档时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次档案变更时刷新 */
    private LocalDateTime updatedAt;
}
