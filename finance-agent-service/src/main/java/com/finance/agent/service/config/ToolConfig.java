package com.finance.agent.service.config;

import com.finance.agent.service.agent.AgentRouterTools;
import com.finance.agent.service.agent.FinanceTools;
import com.finance.agent.service.agent.tools.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Tool Callback Provider 配置 (Spring AI 1.0.x)
 *
 * 将各 Agent 的工具类注册为 Spring AI 的 ToolCallbackProvider
 */
@Slf4j
@Configuration
public class ToolConfig {

    private static ToolCallbackProvider providerOf(ToolCallback[] callbacks) {
        return () -> callbacks;
    }

    @Bean
    public ToolCallbackProvider routerToolProvider(AgentRouterTools agentRouterTools) {
        log.info("注册 AgentRouterTools 工具提供者");
        return providerOf(ToolCallbacks.from(agentRouterTools));
    }

    @Bean
    public ToolCallbackProvider voucherToolProvider(VoucherTools voucherTools) {
        log.info("注册 VoucherTools 工具提供者");
        return providerOf(ToolCallbacks.from(voucherTools));
    }

    @Bean
    public ToolCallbackProvider reportToolProvider(ReportTools reportTools) {
        log.info("注册 ReportTools 工具提供者");
        return providerOf(ToolCallbacks.from(reportTools));
    }

    @Bean
    public ToolCallbackProvider taxToolProvider(TaxTools taxTools) {
        log.info("注册 TaxTools 工具提供者");
        return providerOf(ToolCallbacks.from(taxTools));
    }

    @Bean
    public ToolCallbackProvider queryToolProvider(QueryTools queryTools) {
        log.info("注册 QueryTools 工具提供者");
        return providerOf(ToolCallbacks.from(queryTools));
    }

    @Bean
    public ToolCallbackProvider auditToolProvider(AuditTools auditTools) {
        log.info("注册 AuditTools 工具提供者");
        return providerOf(ToolCallbacks.from(auditTools));
    }

    @Bean
    public ToolCallbackProvider vendorToolProvider(VendorAnalysisTools vendorAnalysisTools,
                                                    VendorExportTools vendorExportTools,
                                                    VendorEmailTools vendorEmailTools) {
        log.info("注册 VendorAnalysis 工具提供者 (含分析/导出/邮件)");
        ToolCallback[] c1 = ToolCallbacks.from(vendorAnalysisTools);
        ToolCallback[] c2 = ToolCallbacks.from(vendorExportTools);
        ToolCallback[] c3 = ToolCallbacks.from(vendorEmailTools);
        ToolCallback[] all = new ToolCallback[c1.length + c2.length + c3.length];
        System.arraycopy(c1, 0, all, 0, c1.length);
        System.arraycopy(c2, 0, all, c1.length, c2.length);
        System.arraycopy(c3, 0, all, c1.length + c2.length, c3.length);
        return providerOf(all);
    }

    @Bean
    public ToolCallbackProvider financeToolProvider(FinanceTools financeTools) {
        log.info("注册 FinanceTools 工具提供者");
        return providerOf(ToolCallbacks.from(financeTools));
    }
}
