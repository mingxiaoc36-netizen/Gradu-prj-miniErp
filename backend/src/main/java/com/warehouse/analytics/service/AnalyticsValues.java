package com.warehouse.analytics.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 聚合查询结果的取值工具。
 *
 * <p>MyBatis 返回 Map 时，列名形态取决于驱动：H2 返回 ORDER_COUNT 或 order_count，
 * MySQL 返回 order_count，MyBatis 的驼峰配置对 Map 结果是否生效也不稳定。
 * 所有统计服务统一走这里取值，避免同一份数据在不同数据库上读出 null。</p>
 */
final class AnalyticsValues {

    private AnalyticsValues() {
    }

    /** 金额统一保留 2 位，与 MoneyUtils 的口径一致 */
    static BigDecimal money(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
    }

    /** 数量保留 3 位，与 inventory.quantity 的精度一致 */
    static BigDecimal quantity(BigDecimal v) {
        return (v == null ? BigDecimal.ZERO : v).setScale(3, RoundingMode.HALF_UP);
    }

    /** 取列值，兼容 camelCase 与 snake_case 两种键名 */
    static Object raw(Map<String, Object> row, String key) {
        if (row == null) {
            return null;
        }
        Object v = rawExact(row, key);
        return v != null ? v : rawExact(row, camelToSnake(key));
    }

    static BigDecimal dec(Map<String, Object> row, String key) {
        Object v = raw(row, key);
        if (v == null) {
            return BigDecimal.ZERO;
        }
        return v instanceof BigDecimal b ? b : new BigDecimal(v.toString());
    }

    static long num(Map<String, Object> row, String key) {
        Object v = raw(row, key);
        return v instanceof Number n ? n.longValue() : 0L;
    }

    static String str(Map<String, Object> row, String key) {
        Object v = raw(row, key);
        return v == null ? null : v.toString();
    }

    static LocalDate date(Map<String, Object> row, String key) {
        Object v = raw(row, key);
        if (v == null) {
            return null;
        }
        if (v instanceof Date d) {
            return d.toLocalDate();
        }
        if (v instanceof LocalDate d) {
            return d;
        }
        return LocalDate.parse(v.toString().substring(0, 10));
    }

    static LocalDateTime dateTime(Map<String, Object> row, String key) {
        Object v = raw(row, key);
        if (v == null) {
            return null;
        }
        if (v instanceof Timestamp t) {
            return t.toLocalDateTime();
        }
        if (v instanceof LocalDateTime t) {
            return t;
        }
        String s = v.toString().replace('T', ' ');
        return LocalDateTime.parse(s.length() > 19 ? s.substring(0, 19) : s,
                java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private static Object rawExact(Map<String, Object> row, String key) {
        if (row.containsKey(key)) {
            return row.get(key);
        }
        for (Map.Entry<String, Object> e : row.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    private static String camelToSnake(String key) {
        StringBuilder sb = new StringBuilder(key.length() + 4);
        for (char c : key.toCharArray()) {
            if (Character.isUpperCase(c)) {
                sb.append('_').append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
