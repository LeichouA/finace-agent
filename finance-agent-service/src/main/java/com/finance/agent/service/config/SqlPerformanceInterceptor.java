package com.finance.agent.service.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.*;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * MyBatis SQL 性能监控拦截器
 *
 * 记录所有 SQL 执行耗时，帮助定位慢查询
 */
@Slf4j
@Component
@Intercepts({
    @Signature(type = Executor.class, method = "query",
               args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}),
    @Signature(type = Executor.class, method = "update",
               args = {MappedStatement.class, Object.class})
})
public class SqlPerformanceInterceptor implements Interceptor {

    /**
     * 慢查询阈值（毫秒）
     */
    private static final long SLOW_QUERY_THRESHOLD_MS = 1000;

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
        Object parameter = invocation.getArgs()[1];

        String sqlId = mappedStatement.getId();
        SqlCommandType sqlCommandType = mappedStatement.getSqlCommandType();

        long startTime = System.currentTimeMillis();
        try {
            return invocation.proceed();
        } finally {
            long elapsedMs = System.currentTimeMillis() - startTime;

            // 超过100ms的查询记录详情
            if (elapsedMs > 100) {
                log.warn("[SQL耗时] {}ms | {} | {}", elapsedMs, sqlCommandType, sqlId);

                if (elapsedMs > SLOW_QUERY_THRESHOLD_MS) {
                    // 慢查询告警
                    log.error("[慢查询告警] {}ms | {} | {} | 参数: {}",
                              elapsedMs, sqlCommandType, sqlId,
                              parameter != null ? parameter.toString() : "null");
                }
            } else {
                log.debug("[SQL耗时] {}ms | {} | {}", elapsedMs, sqlCommandType, sqlId);
            }
        }
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
        // 无需配置
    }
}
