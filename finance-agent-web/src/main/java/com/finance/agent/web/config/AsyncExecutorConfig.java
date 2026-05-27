package com.finance.agent.web.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 异步执行器配置
 */
@Configuration
public class AsyncExecutorConfig {

    @Bean(name = "sseExecutor", destroyMethod = "shutdown")
    public ExecutorService sseExecutor(
            @Value("${agent.async.core-pool-size:8}") int corePoolSize,
            @Value("${agent.async.max-pool-size:32}") int maxPoolSize,
            @Value("${agent.async.queue-capacity:200}") int queueCapacity,
            @Value("${agent.async.keep-alive-seconds:60}") int keepAliveSeconds) {
        return new ThreadPoolExecutor(
                corePoolSize,
                maxPoolSize,
                keepAliveSeconds,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queueCapacity),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }
}
