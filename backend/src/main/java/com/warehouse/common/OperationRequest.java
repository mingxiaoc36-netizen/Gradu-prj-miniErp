package com.warehouse.common;

import lombok.Data;

/**
 * 单据操作请求（确认/完成/取消，携带乐观锁版本号）：
 * 统一承载三类状态流转操作的入参，version 用于防止并发覆盖。
 */
@Data
public class OperationRequest {

    /** 乐观锁版本号，服务端据此校验，防止并发操作互相覆盖 */
    private Integer version;

    /** 取消原因，仅取消操作时使用，确认/完成时忽略 */
    private String reason;
}
