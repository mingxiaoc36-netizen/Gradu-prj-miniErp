package com.warehouse.purchase.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 采购单保存请求：用于创建草稿或编辑草稿，携带表头信息与明细集合；
 * clientRequestId 保证重复提交幂等，编辑草稿时须带 version。
 */
@Data
public class PurchaseSaveRequest {

    /** 供应商ID，关联 supplier.id；必填 */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 单据日期，即业务发生的采购日期；必填 */
    @NotNull(message = "单据日期不能为空")
    private LocalDate orderDate;

    /** 预计到货日期（确认时必填） */
    private LocalDate expectedArrivalDate;

    /** 备注，记录补充说明，可为空 */
    private String remark;

    /** 稳定请求标识，防止重试重复建单 */
    private String clientRequestId;

    /** 乐观锁版本（编辑草稿时必传） */
    private Integer version;

    /** 采购明细列表，至少一条；@Valid 触发下方 Item 的嵌套校验 */
    @Valid
    @NotEmpty(message = "采购明细不能为空")
    private List<Item> items;

    /**
     * 采购明细项：提交时只需商品、数量与单价，
     * 行金额与单据总金额由服务端计算，避免客户端伪造金额。
     */
    @Data
    public static class Item {

        /** 商品ID，关联 product.id；必填 */
        @NotNull(message = "商品不能为空")
        private Long productId;

        /** 采购数量，3 位小数，校验必须大于 0 */
        @NotNull(message = "数量不能为空")
        @DecimalMin(value = "0.001", message = "数量必须大于 0")
        private BigDecimal quantity;

        /** 采购单价，2 位小数，校验不能为负 */
        @NotNull(message = "单价不能为空")
        @DecimalMin(value = "0", message = "单价不能为负")
        private BigDecimal unitPrice;
    }
}
