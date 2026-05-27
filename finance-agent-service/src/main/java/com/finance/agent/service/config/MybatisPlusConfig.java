package com.finance.agent.service.config;

import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置类
 * 
 * SQL 性能监控由 SqlPerformanceInterceptor 实现
 * 该拦截器通过 @Component 自动注册，无需额外配置
 */
@Configuration
public class MybatisPlusConfig {
    // SqlPerformanceInterceptor 已通过 @Component 自动注入
}
