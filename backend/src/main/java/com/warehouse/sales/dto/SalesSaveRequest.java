package com.warehouse.sales.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 销售单保存请求（创建草稿 / 编辑草稿）
 */
@Data
public class SalesSaveRequest {

    @NotNull(message = "客户不能为空")
    private Long customerId;

    @NotNull(message = "单据日期不能为空")
    private LocalDate orderDate;

    private String remark;

    private String clientRequestId;

    private Integer version;

    @Valid
    @NotEmpty(message = "销售明细不能为空")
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
