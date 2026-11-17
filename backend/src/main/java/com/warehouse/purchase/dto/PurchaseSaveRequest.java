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
 * 采购单保存请求（创建草稿 / 编辑草稿）
 */
@Data
public class PurchaseSaveRequest {

    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    @NotNull(message = "单据日期不能为空")
    private LocalDate orderDate;

    /** 预计到货日期（确认时必填） */
    private LocalDate expectedArrivalDate;

    private String remark;

    /** 稳定请求标识，防止重试重复建单 */
    private String clientRequestId;

    /** 乐观锁版本（编辑草稿时必传） */
    private Integer version;

    @Valid
    @NotEmpty(message = "采购明细不能为空")
    private List<Item> items;

    @Data
    public static class Item {

        @NotNull(message = "商品不能为空")
        private Long productId;

        @NotNull(message = "数量不能为空")
        @DecimalMin(value = "0.001", message = "数量必须大于 0")
        private BigDecimal quantity;

        @NotNull(message = "单价不能为空")
        @DecimalMin(value = "0", message = "单价不能为负")
        private BigDecimal unitPrice;
    }
}
