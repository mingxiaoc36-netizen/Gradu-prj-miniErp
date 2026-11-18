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
 * 销售单保存请求：用于创建草稿或编辑草稿，携带表头信息与明细集合；
 * clientRequestId 保证重复提交幂等，编辑草稿时须带 version。
 */
@Data
public class SalesSaveRequest {

    /** 客户ID，关联 customer.id；必填 */
    @NotNull(message = "客户不能为空")
    private Long customerId;

    /** 单据日期，即业务发生的销售日期；必填 */
    @NotNull(message = "单据日期不能为空")
    private LocalDate orderDate;

    /** 备注，记录补充说明，可为空 */
    private String remark;

    /** 客户端幂等键，相同键重复提交只创建一条记录 */
    private String clientRequestId;

    /** 乐观锁版本号，编辑草稿时必传 */
    private Integer version;

    /** 销售明细列表，至少一条；@Valid 触发下方 Item 的嵌套校验 */
    @Valid
    @NotEmpty(message = "销售明细不能为空")
    private List<Item> items;

    /**
     * 销售明细项：提交时只需商品、数量与单价，
     * 行金额与单据总金额由服务端计算，避免客户端伪造金额。
     */
    @Data
    public static class Item {

        /** 商品ID，关联 product.id；必填 */
        @NotNull(message = "商品不能为空")
        private Long productId;

        /** 销售数量，3 位小数，校验必须大于 0 */
        @NotNull(message = "数量不能为空")
        @DecimalMin(value = "0.001", message = "数量必须大于 0")
        private BigDecimal quantity;

        /** 销售单价，2 位小数，校验不能为负 */
        @NotNull(message = "单价不能为空")
        @DecimalMin(value = "0", message = "单价不能为负")
        private BigDecimal unitPrice;
    }
}
