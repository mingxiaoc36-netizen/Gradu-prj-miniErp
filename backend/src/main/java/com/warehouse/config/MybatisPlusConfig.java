package com.warehouse.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置类，注册分页插件。
 *
 * <p>分页拦截器<b>不硬编码数据库方言</b>，由 MyBatis-Plus 在首次执行时按实际连接自动识别：
 * 开发环境是 H2（MySQL 兼容模式），目标环境是 MySQL 8.0，硬编码 MYSQL 会让 H2 下的分页
 * 依赖兼容模式的隐式行为，属于未声明的假设。同时限制单页最大 500 条，防止一次查询过多数据。</p>
 *
 * <p>注意：本类<b>不</b>注册乐观锁插件。库存并发由 "SELECT ... FOR UPDATE + 带条件的原子 UPDATE"
 * 保证（见 InventoryMapper），实体上也没有 {@code @Version} 注解，
 * 因此不需要、也不应声称使用了 MyBatis-Plus 乐观锁。</p>
 */
@Configuration
public class MybatisPlusConfig {

    /** 注册分页拦截器，方言自动识别，maxLimit=500 限制单页最大条数 */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor();
        pagination.setMaxLimit(500L);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}
