package com.finance.agent.service.config;

import com.finance.agent.core.semantic.MetricRegistry;
import com.finance.agent.service.agent.governance.ToolGovernanceService;
import com.finance.agent.service.agent.tools.VendorAnalysisTools;
import com.finance.agent.service.agent.tools.VendorEmailTools;
import com.finance.agent.service.email.EmailService;
import com.finance.agent.service.mapper.VendorRawBillMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.annotation.Tool;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ToolConfigTest {

    @Test
    void exposesOnlySupplierAnalysisAndEmailTools() {
        VendorAnalysisTools analysisTools = new VendorAnalysisTools(
                mock(VendorRawBillMapper.class), new MetricRegistry());
        VendorEmailTools emailTools = new VendorEmailTools(
                mock(EmailService.class), analysisTools, mock(ToolGovernanceService.class));

        var callbacks = new ToolConfig()
                .vendorToolProvider(analysisTools, emailTools)
                .getToolCallbacks();
        Set<String> names = Arrays.stream(callbacks)
                .map(callback -> callback.getToolDefinition().name())
                .collect(Collectors.toSet());

        long expectedCount = Arrays.stream(VendorAnalysisTools.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Tool.class))
                .count()
                + Arrays.stream(VendorEmailTools.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(Tool.class))
                .count();

        assertThat(callbacks).hasSize((int) expectedCount);
        assertThat(names).contains(
                "getSupplierSummary",
                "getGrossProfitAnalysis",
                "sendGrossProfitAnalysisReport",
                "sendHalfMonthGrossProfitReport",
                "sendGrossProfitAnomalyReport"
        );
        assertThat(names).doesNotContain(
                "generateVoucher", "calculateTax", "auditVoucher", "exportRawBillData"
        );
    }
}
