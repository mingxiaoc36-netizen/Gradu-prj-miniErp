package com.warehouse.stocktake.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 盘点实盘录入请求
 */
@Data
public class StocktakeInputRequest {

    @Valid
    @NotEmpty(message = "实盘数据不能为空")
    private List<Item> items;

    @Data
    public static class Item {

        @NotNull(message = "盘点明细 ID 不能为空")
        private Long itemId;

        @NotNull(message = "实盘数量不能为空")
        @DecimalMin(value = "0", message = "实盘数量不能为负")
        private BigDecimal actualQuantity;
    }
}
