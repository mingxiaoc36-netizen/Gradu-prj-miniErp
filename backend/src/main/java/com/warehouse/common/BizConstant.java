package com.warehouse.common;

/**
 * 业务常量集中定义类，存放跨模块复用的字符串状态值，避免各处硬编码导致不一致。
 *
 * <p>常量按含义分为两组：
 * 1）单据状态（DRAFT/CONFIRMED/COMPLETED/CANCELLED/COUNTING），贯穿采购、销售、盘点单据的生命周期；
 * 2）库存流水业务类型（PURCHASE_IN/SALES_OUT/STOCKTAKE_ADJUST），写入 inventory_record 表以说明每次库存变动的来源。</p>
 *
 * <p>私有构造器防止实例化，强调这是纯常量工具类。</p>
 */
public final class BizConstant {

    private BizConstant() {
    }

    /** 单据状态：草稿-已确认-已完成-已取消，COUNTING 专用于盘点单据"盘点进行中" */
    public static final String DRAFT = "DRAFT";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    /** 盘点进行中 */
    public static final String COUNTING = "COUNTING";

    /** 库存流水业务类型：采购入库 / 销售出库 / 盘点调整，标识库存变动的业务来源 */
    public static final String PURCHASE_IN = "PURCHASE_IN";
    public static final String SALES_OUT = "SALES_OUT";
    public static final String STOCKTAKE_ADJUST = "STOCKTAKE_ADJUST";

    /**
     * 库存不足的统一提示语。
     * 库存服务抛出该文案后，销售服务需要据此替换为"带商品名"的友好提示，
     * 因此两边必须引用同一常量，避免靠字符串字面量比对。
     */
    public static final String MSG_INSUFFICIENT_STOCK = "库存不足";

    /** 版本冲突的业务码（方案 §5.2：版本过期返回冲突并要求刷新后重试） */
    public static final int CODE_VERSION_CONFLICT = 409;
}
