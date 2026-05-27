package com.finance.agent.core.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * AOP 配置
 *
 * 使用 JDK 动态代理优先，避免 CGLIB 代理导致 Filter 初始化问题
 */
@Configuration
@EnableAspectJAutoProxy(proxyTargetClass = false)
public class AopConfig {
}
