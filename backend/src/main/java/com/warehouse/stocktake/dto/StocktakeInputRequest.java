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
 *
 * <p>必须携带 version（方案 §5.2）：保存实盘属于"对单据的写入"，
 * 与确认、完成一样要提交 expectedVersion 并在成功后自增，
 * 否则两人基于同一页面分别录入时，后提交者会静默覆盖先提交者的结果。</p>
 */
@Data
public class StocktakeInputRequest {

    /** 乐观锁版本号：须与库中盘点单版本一致，过期返回 409 要求刷新后重试 */
    @NotNull(message = "版本号不能为空，请刷新后重试")
    private Integer version;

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
