package com.warehouse.common;

import lombok.Data;

/**
 * 创建单据的结果（方案 §5.2）：携带单据标识与<b>当前状态</b>，
 * 使"同一创建者用同一 clientRequestId 重试"时前端能直接接续原单据，
 * 而不只是拿到一个 id 再去查详情。
 *
 * <p>只包含标识与状态，不携带供应商、金额等原单内容；
 * 其他创建者使用同一标识时服务端直接拒绝（403），不会返回本对象。</p>
 */
@Data
public class CreateOrderResult {

    /** 单据主键 */
    private Long id;

    /** 单据编号，便于前端提示"已存在单据 POxxx" */
    private String orderNo;

    /** 当前状态：DRAFT / CONFIRMED / COMPLETED / CANCELLED / COUNTING */
    private String status;

    /** 当前版本号，重试命中后可据此直接进入编辑 */
    private Integer version;

    public static CreateOrderResult of(Long id, String orderNo, String status, Integer version) {
        CreateOrderResult result = new CreateOrderResult();
        result.id = id;
        result.orderNo = orderNo;
        result.status = status;
        result.version = version;
        return result;
    }
}
