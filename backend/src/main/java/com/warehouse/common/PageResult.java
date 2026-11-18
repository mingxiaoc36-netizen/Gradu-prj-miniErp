package com.warehouse.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;

import java.util.List;

/**
 * 分页结果封装，与 {@link Result} 配合：Controller 把 PageResult 作为 data 放入 Result 返回。
 *
 * <p>只暴露前端分页所需的 total（总记录数）与 records（当前页数据），
 * 避免把 MyBatis-Plus 的 IPage 对象直接序列化给前端造成字段冗余。</p>
 */
@Data
public class PageResult<T> {

    private long total;
    private List<T> records;

    /** 由 MyBatis-Plus 分页对象转换而来 */
    public static <T> PageResult<T> of(IPage<T> page) {
        PageResult<T> r = new PageResult<>();
        r.total = page.getTotal();
        r.records = page.getRecords();
        return r;
    }

    /** 由总条数与列表直接构造，便于内存分页或非 MyBatis-Plus 场景使用 */
    public static <T> PageResult<T> of(long total, List<T> records) {
        PageResult<T> r = new PageResult<>();
        r.total = total;
        r.records = records;
        return r;
    }
}
