package com.finance.agent.service.config;

import com.finance.agent.service.agent.tools.VendorAnalysisTools;
import com.finance.agent.service.agent.tools.VendorEmailTools;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Tool Callback Provider 配置 (Spring AI 1.0.x)
 *
 * 仅注册供应商报表查询分析和邮件发送工具。
 */
@Slf4j
@Configuration
public class ToolConfig {

    private static ToolCallbackProvider providerOf(ToolCallback[] callbacks) {
        return () -> callbacks;
    }

    @Bean
    public ToolCallbackProvider vendorToolProvider(VendorAnalysisTools vendorAnalysisTools,
                                                    VendorEmailTools vendorEmailTools) {
        log.info("注册供应商报表查询分析及邮件发送工具提供者");
        ToolCallback[] analysisCallbacks = ToolCallbacks.from(vendorAnalysisTools);
        ToolCallback[] emailCallbacks = ToolCallbacks.from(vendorEmailTools);
        ToolCallback[] callbacks = new ToolCallback[analysisCallbacks.length + emailCallbacks.length];
        System.arraycopy(analysisCallbacks, 0, callbacks, 0, analysisCallbacks.length);
        System.arraycopy(emailCallbacks, 0, callbacks, analysisCallbacks.length, emailCallbacks.length);
        return providerOf(callbacks);
    }
}
