package com.warehouse.common;

import lombok.Data;

/**
 * 单据操作请求（确认/完成/取消，携带乐观锁版本号）
 */
@Data
public class OperationRequest {

    private Integer version;

    /** 取消原因 */
    private String reason;
}
