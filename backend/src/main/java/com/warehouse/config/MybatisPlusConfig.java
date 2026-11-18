package com.warehouse.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置类，注册分页插件。
 *
 * <p>分页拦截器按 DbType.MYSQL 生成 LIMIT 语句，并限制单页最大 500 条，
 * 防止一次查询过多数据拖垮数据库；Service 层传入 Page 对象即可自动分页。</p>
 */
@Configuration
public class MybatisPlusConfig {

    /** 注册分页拦截器，maxLimit=500 限制单页最大条数 */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(500L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
