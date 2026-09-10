package com.finance.agent.service.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.finance.agent.core.security.TenantContextHolder;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/**
 * MyBatis-Plus 配置类
 * 
 * SQL 性能监控由 SqlPerformanceInterceptor 实现
 * 该拦截器通过 @Component 自动注册，无需额外配置
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * Tables without tenant-owned rows. Every table not listed here is tenant filtered by default.
     * Keeping this as a small allow-list makes newly added business tables fail closed.
     */
    private static final Set<String> GLOBAL_TABLES = Set.of(
            "iam_tenant",
            "iam_principal",
            "iam_permission",
            "flyway_schema_history"
    );

    /**
     * Adds tenant_id to SELECT/UPDATE/DELETE statements and tenant-owned INSERT statements.
     * Missing request context throws before SQL execution; it never degrades to an unfiltered query.
     */
    @Bean
    public MybatisPlusInterceptor tenantMybatisInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(TenantContextHolder.requireContext().tenantId());
            }

            @Override
            public String getTenantIdColumn() {
                return "tenant_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                return GLOBAL_TABLES.contains(tableName.toLowerCase(java.util.Locale.ROOT));
            }
        }));
        return interceptor;
    }
}
