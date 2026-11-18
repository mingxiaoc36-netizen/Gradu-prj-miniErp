package com.warehouse.stocktake.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 盘点实盘录入请求：在 COUNTING（盘点中）阶段提交各明细的实盘数量；
 * 实盘数量允许为 0（与"未录入"的 null 区分），差异由服务端计算。
 */
@Data
public class StocktakeInputRequest {

    /** 实盘明细列表，至少一条；@Valid 触发下方 Item 的嵌套校验 */
    @Valid
    @NotEmpty(message = "实盘数据不能为空")
    private List<Item> items;

    /**
     * 实盘明细项：按明细ID提交实盘数量，
     * 差异数量由服务端根据账面快照计算，避免客户端伪造。
     */
    @Data
    public static class Item {

        /** 盘点明细ID，关联 stocktake_order_item.id；必填 */
        @NotNull(message = "盘点明细 ID 不能为空")
        private Long itemId;

        /** 实盘数量，3 位小数，允许为 0 以区别"未录入"，校验不能为负 */
        @NotNull(message = "实盘数量不能为空")
        @DecimalMin(value = "0", message = "实盘数量不能为负")
        private BigDecimal actualQuantity;
    }
}
