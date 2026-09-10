package com.finance.agent.service.config;

import com.finance.agent.service.agent.tools.VendorAnalysisTools;
import com.finance.agent.service.agent.tools.VendorEmailTools;
import com.finance.agent.service.agent.tools.ReportOnlyTools;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Tool Callback Provider 配置 (Spring AI 1.0.x)
 *
 * Runtime tool registration for the report-only financial domain.
 */
@Slf4j
@Configuration
public class ToolConfig {

    private static ToolCallbackProvider providerOf(ToolCallback[] callbacks) {
        return () -> callbacks;
    }

    @Bean
    public ToolCallbackProvider vendorToolProvider(ReportOnlyTools reportOnlyTools) {
        log.info("注册只读租户报表工具；旧财务表和供应商原始表工具不再暴露给模型");
        return providerOf(ToolCallbacks.from(reportOnlyTools));
    }

    /** Kept only as a source-compatibility helper for legacy tests; it is not a Spring bean. */
    @Deprecated
    public ToolCallbackProvider vendorToolProvider(
            VendorAnalysisTools vendorAnalysisTools,
            VendorEmailTools vendorEmailTools) {
        ToolCallback[] analysisCallbacks = ToolCallbacks.from(vendorAnalysisTools);
        ToolCallback[] emailCallbacks = ToolCallbacks.from(vendorEmailTools);
        ToolCallback[] callbacks = new ToolCallback[analysisCallbacks.length + emailCallbacks.length];
        System.arraycopy(analysisCallbacks, 0, callbacks, 0, analysisCallbacks.length);
        System.arraycopy(emailCallbacks, 0, callbacks, analysisCallbacks.length, emailCallbacks.length);
        return providerOf(callbacks);
    }
}
