package com.warehouse.common;

/**
 * 单据状态与业务类型常量
 */
public final class BizConstant {

    private BizConstant() {
    }

    /** 单据状态 */
    public static final String DRAFT = "DRAFT";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    /** 盘点进行中 */
    public static final String COUNTING = "COUNTING";

    /** 库存流水业务类型 */
    public static final String PURCHASE_IN = "PURCHASE_IN";
    public static final String SALES_OUT = "SALES_OUT";
    public static final String STOCKTAKE_ADJUST = "STOCKTAKE_ADJUST";
}
