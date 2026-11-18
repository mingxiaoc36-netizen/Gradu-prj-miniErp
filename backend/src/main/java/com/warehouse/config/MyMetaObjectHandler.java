package com.warehouse.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 自动填充处理器，统一维护各实体的 createdAt / updatedAt 字段。
 *
 * <p>实体字段标注 @TableField(fill = ...) 后，插入时自动填当前时间到 createdAt 与 updatedAt，
 * 更新时只刷新 updatedAt，避免在每个 Service 里手工 set 时间，保证审计字段一致。</p>
 */
@Component
public class MyMetaObjectHandler implements MetaObjectHandler {

    /** 插入时填充创建时间与更新时间 */
    @Override
    public void insertFill(MetaObject metaObject) {
        this.strictInsertFill(metaObject, "createdAt", LocalDateTime.class, LocalDateTime.now());
        this.strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
    }

    /** 更新时只刷新更新时间，保留原创建时间 */
    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
    }
}
