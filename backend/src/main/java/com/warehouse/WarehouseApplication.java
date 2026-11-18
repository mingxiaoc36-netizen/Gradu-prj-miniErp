package com.warehouse;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 应用启动入口，位于整个系统的最顶层。
 *
 * <p>{@link SpringBootApplication} 开启自动配置与组件扫描；
 * {@link MapperScan} 扫描各业务模块（inventory/masterdata/purchase/sales/stocktake/system）下的 Mapper 接口，
 * 使它们无需逐个加 @Mapper 也能注册为 Spring Bean。本系统各 Mapper 已单独标注 @Mapper，此处再统一扫描作为兜底。</p>
 */
@SpringBootApplication
@MapperScan("com.warehouse.**.mapper")
public class WarehouseApplication {

    /**
     * 启动 Spring Boot 内嵌 Web 容器并装配整个应用上下文。
     */
    public static void main(String[] args) {
        SpringApplication.run(WarehouseApplication.class, args);
    }
}
