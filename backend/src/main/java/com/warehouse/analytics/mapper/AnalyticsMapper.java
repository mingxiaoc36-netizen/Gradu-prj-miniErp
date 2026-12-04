package com.warehouse.analytics.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统计分析专用查询（方案 S1/S2）。
 *
 * <p>独立于业务 Mapper，只做只读聚合，不带任何锁与写操作。所有方法都按
 * status='COMPLETED' 且 completed_at ∈ [start, end) 过滤——这是 K2/K3 口径，
 * 不得在别处重复实现另一套。</p>
 *
 * <p>返回 Map 而非实体：聚合结果的列名是临时的（amount/orderCount/productId 等），
 * 定义一堆一次性 DTO 反而更难维护。</p>
 */
@Mapper
public interface AnalyticsMapper {

    /** 销售汇总：金额与单量 */
    @Select("""
            SELECT COALESCE(SUM(total_amount), 0) AS amount, COUNT(*) AS order_count
            FROM sales_order
            WHERE warehouse_id = #{warehouseId}
              AND status = 'COMPLETED'
              AND completed_at >= #{start} AND completed_at < #{end}
            """)
    Map<String, Object> salesSummary(@Param("warehouseId") Long warehouseId,
                                     @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end);

    /** 采购汇总：金额与单量 */
    @Select("""
            SELECT COALESCE(SUM(total_amount), 0) AS amount, COUNT(*) AS order_count
            FROM purchase_order
            WHERE warehouse_id = #{warehouseId}
              AND status = 'COMPLETED'
              AND completed_at >= #{start} AND completed_at < #{end}
            """)
    Map<String, Object> purchaseSummary(@Param("warehouseId") Long warehouseId,
                                        @Param("start") LocalDateTime start,
                                        @Param("end") LocalDateTime end);

    /** 销售按日序列（金额与单量） */
    @Select("""
            SELECT CAST(completed_at AS DATE) AS d,
                   COALESCE(SUM(total_amount), 0) AS amount,
                   COUNT(*) AS order_count
            FROM sales_order
            WHERE warehouse_id = #{warehouseId}
              AND status = 'COMPLETED'
              AND completed_at >= #{start} AND completed_at < #{end}
            GROUP BY CAST(completed_at AS DATE)
            ORDER BY d
            """)
    List<Map<String, Object>> salesDaily(@Param("warehouseId") Long warehouseId,
                                         @Param("start") LocalDateTime start,
                                         @Param("end") LocalDateTime end);

    /** 采购按日序列（仅金额，日序列不做跨单位数量累加） */
    @Select("""
            SELECT CAST(completed_at AS DATE) AS d,
                   COALESCE(SUM(total_amount), 0) AS amount
            FROM purchase_order
            WHERE warehouse_id = #{warehouseId}
              AND status = 'COMPLETED'
              AND completed_at >= #{start} AND completed_at < #{end}
            GROUP BY CAST(completed_at AS DATE)
            ORDER BY d
            """)
    List<Map<String, Object>> purchaseDaily(@Param("warehouseId") Long warehouseId,
                                            @Param("start") LocalDateTime start,
                                            @Param("end") LocalDateTime end);

    /** 销售数量按计量单位分组，避免把"台"与"个"相加 */
    @Select("""
            SELECT p.unit_name AS unit_name, COALESCE(SUM(i.quantity), 0) AS quantity
            FROM sales_order o
            JOIN sales_order_item i ON i.sales_order_id = o.id
            JOIN product p ON p.id = i.product_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY p.unit_name
            ORDER BY p.unit_name
            """)
    List<Map<String, Object>> salesQuantityByUnit(@Param("warehouseId") Long warehouseId,
                                                  @Param("start") LocalDateTime start,
                                                  @Param("end") LocalDateTime end);

    /** 采购数量按计量单位分组 */
    @Select("""
            SELECT p.unit_name AS unit_name, COALESCE(SUM(i.quantity), 0) AS quantity
            FROM purchase_order o
            JOIN purchase_order_item i ON i.purchase_order_id = o.id
            JOIN product p ON p.id = i.product_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY p.unit_name
            ORDER BY p.unit_name
            """)
    List<Map<String, Object>> purchaseQuantityByUnit(@Param("warehouseId") Long warehouseId,
                                                     @Param("start") LocalDateTime start,
                                                     @Param("end") LocalDateTime end);

    /** 商品排行（按销量） */
    @Select("""
            SELECT p.id AS product_id, p.product_code AS product_code,
                   p.product_name AS product_name, p.unit_name AS unit_name,
                   COALESCE(SUM(i.quantity), 0) AS quantity,
                   COALESCE(SUM(i.line_amount), 0) AS amount
            FROM sales_order o
            JOIN sales_order_item i ON i.sales_order_id = o.id
            JOIN product p ON p.id = i.product_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY p.id, p.product_code, p.product_name, p.unit_name
            ORDER BY quantity DESC, p.id
            LIMIT #{limit}
            """)
    List<Map<String, Object>> topProductsByQuantity(@Param("warehouseId") Long warehouseId,
                                                    @Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end,
                                                    @Param("limit") int limit);

    /** 商品排行（按销售额） */
    @Select("""
            SELECT p.id AS product_id, p.product_code AS product_code,
                   p.product_name AS product_name, p.unit_name AS unit_name,
                   COALESCE(SUM(i.quantity), 0) AS quantity,
                   COALESCE(SUM(i.line_amount), 0) AS amount
            FROM sales_order o
            JOIN sales_order_item i ON i.sales_order_id = o.id
            JOIN product p ON p.id = i.product_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY p.id, p.product_code, p.product_name, p.unit_name
            ORDER BY amount DESC, p.id
            LIMIT #{limit}
            """)
    List<Map<String, Object>> topProductsByAmount(@Param("warehouseId") Long warehouseId,
                                                  @Param("start") LocalDateTime start,
                                                  @Param("end") LocalDateTime end,
                                                  @Param("limit") int limit);

    /** 分类占比（按销售额；商品挂在二级分类，占比归到一级分类更易读） */
    @Select("""
            SELECT COALESCE(parent.category_name, c.category_name) AS name,
                   COALESCE(SUM(i.line_amount), 0) AS amount
            FROM sales_order o
            JOIN sales_order_item i ON i.sales_order_id = o.id
            JOIN product p ON p.id = i.product_id
            JOIN product_category c ON c.id = p.category_id
            LEFT JOIN product_category parent ON parent.id = c.parent_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY COALESCE(parent.category_name, c.category_name)
            ORDER BY amount DESC
            """)
    List<Map<String, Object>> categoryShare(@Param("warehouseId") Long warehouseId,
                                            @Param("start") LocalDateTime start,
                                            @Param("end") LocalDateTime end);

    /** 供应商 TOP（按采购金额） */
    @Select("""
            SELECT s.id AS supplier_id, s.supplier_code AS supplier_code,
                   s.supplier_name AS supplier_name,
                   COALESCE(SUM(o.total_amount), 0) AS amount,
                   COUNT(*) AS order_count
            FROM purchase_order o
            JOIN supplier s ON s.id = o.supplier_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY s.id, s.supplier_code, s.supplier_name
            ORDER BY amount DESC, s.id
            LIMIT #{limit}
            """)
    List<Map<String, Object>> supplierTop(@Param("warehouseId") Long warehouseId,
                                          @Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end,
                                          @Param("limit") int limit);

    /** 客户 TOP（按销售金额） */
    @Select("""
            SELECT c.id AS customer_id, c.customer_code AS customer_code,
                   c.customer_name AS customer_name,
                   COALESCE(SUM(o.total_amount), 0) AS amount,
                   COUNT(*) AS order_count
            FROM sales_order o
            JOIN customer c ON c.id = o.customer_id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY c.id, c.customer_code, c.customer_name
            ORDER BY amount DESC, c.id
            LIMIT #{limit}
            """)
    List<Map<String, Object>> customerTop(@Param("warehouseId") Long warehouseId,
                                         @Param("start") LocalDateTime start,
                                         @Param("end") LocalDateTime end,
                                         @Param("limit") int limit);

    // ------------------------------------------------------------ S3 风险诊断

    /**
     * 风险诊断的基础行：每个有库存记录的商品一行。
     *
     * <p>用 inventory 驱动而不是 product 驱动：没有库存行的商品根本没进过货，
     * 对它算可售天数没有意义。停用商品（status=0）仍保留，因为货还在库里。</p>
     */
    @Select("""
            SELECT p.id AS product_id, p.product_code AS product_code,
                   p.product_name AS product_name, p.unit_name AS unit_name,
                   p.created_at AS product_created_at, p.status AS product_status,
                   inv.quantity AS quantity, inv.minimum_quantity AS minimum_quantity
            FROM inventory inv
            JOIN product p ON p.id = inv.product_id
            WHERE inv.warehouse_id = #{warehouseId}
            ORDER BY p.id
            """)
    List<Map<String, Object>> riskBaseRows(@Param("warehouseId") Long warehouseId);

    /** 观测窗口内的完成出库量 U，按商品汇总 */
    @Select("""
            SELECT i.product_id AS product_id, COALESCE(SUM(i.quantity), 0) AS quantity
            FROM sales_order o
            JOIN sales_order_item i ON i.sales_order_id = o.id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{start} AND o.completed_at < #{end}
            GROUP BY i.product_id
            """)
    List<Map<String, Object>> salesQuantityInWindow(@Param("warehouseId") Long warehouseId,
                                                    @Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end);

    /**
     * 每个商品最后一次完成出库时间。
     *
     * <p>不限时间范围：滞销判定要看"距今多少天"，窗口外的历史出库同样重要。</p>
     */
    @Select("""
            SELECT i.product_id AS product_id, MAX(o.completed_at) AS last_sale_at
            FROM sales_order o
            JOIN sales_order_item i ON i.sales_order_id = o.id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
            GROUP BY i.product_id
            """)
    List<Map<String, Object>> lastSaleByProduct(@Param("warehouseId") Long warehouseId);

    /**
     * 提前期 L 的样本：回溯窗口内已完成的采购单，逐单给出确认与完成时间。
     *
     * <p>一单对同一商品只计一个样本，因此按 (采购单, 商品) 去重——同一张单里
     * 某商品出现两行明细时，不能当两个样本把均值拉偏。</p>
     */
    @Select("""
            SELECT DISTINCT o.id AS order_id, o.order_no AS order_no, i.product_id AS product_id,
                   o.confirmed_at AS confirmed_at, o.completed_at AS completed_at
            FROM purchase_order o
            JOIN purchase_order_item i ON i.purchase_order_id = o.id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'COMPLETED'
              AND o.completed_at >= #{since}
            """)
    List<Map<String, Object>> leadTimeSamples(@Param("warehouseId") Long warehouseId,
                                              @Param("since") LocalDateTime since);

    /** 在途明细：仍为 CONFIRMED、尚未入库的采购单，按单据逐张返回以便计算到货桶 */
    @Select("""
            SELECT o.id AS order_id, o.order_no AS order_no, i.product_id AS product_id,
                   i.quantity AS quantity, o.expected_arrival_date AS expected_arrival_date
            FROM purchase_order o
            JOIN purchase_order_item i ON i.purchase_order_id = o.id
            WHERE o.warehouse_id = #{warehouseId}
              AND o.status = 'CONFIRMED'
            ORDER BY o.expected_arrival_date, o.id
            """)
    List<Map<String, Object>> openPurchaseRows(@Param("warehouseId") Long warehouseId);
}
