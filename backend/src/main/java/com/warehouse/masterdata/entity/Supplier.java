package com.warehouse.masterdata.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商档案：维护采购来源的编码、名称与联系人信息，作为采购单的供应商来源；
 * 停用后不再出现在可选列表中，历史单据仍保留原供应商信息。
 */
@Data
@TableName("supplier")
public class Supplier {

    /** 自增主键，唯一标识一个供应商 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 供应商编码，VARCHAR(30) 且唯一 */
    private String supplierCode;

    /** 供应商名称，VARCHAR(150) */
    private String supplierName;

    /** 联系人姓名，便于采购业务对接 */
    private String contactName;

    /** 联系电话，用于采购沟通 */
    private String phone;

    /** 联系地址，用于收货与对账联系 */
    private String address;

    /** 状态：1 启用 / 0 停用；停用后不可再被新单据引用 */
    private Integer status;

    /** 建档时间，取数据库当前时间 */
    private LocalDateTime createdAt;

    /** 最近修改时间，每次档案变更时刷新 */
    private LocalDateTime updatedAt;
}
