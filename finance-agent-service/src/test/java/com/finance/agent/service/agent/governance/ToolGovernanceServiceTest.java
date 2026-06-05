package com.finance.agent.service.agent.governance;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class ToolGovernanceServiceTest {

    @Test
    void allowsExternalSendWhenItIsConfirmationExempt() {
        ToolGovernanceProperties properties = new ToolGovernanceProperties();
        properties.setBlockedRiskLevels(EnumSet.of(
                ToolRiskLevel.EXPORT,
                ToolRiskLevel.WRITE_DRAFT,
                ToolRiskLevel.WRITE_FINAL,
                ToolRiskLevel.DELETE
        ));
        properties.setConfirmationExemptRiskLevels(EnumSet.of(ToolRiskLevel.EXTERNAL_SEND));

        ToolGovernanceService service = new ToolGovernanceService(properties);

        assertThat(service.blockedResult("sendGrossProfitAnalysisReport", ToolRiskLevel.EXTERNAL_SEND))
                .isEmpty();
    }

    @Test
    void keepsWriteAndDeleteToolsBlocked() {
        ToolGovernanceService service = new ToolGovernanceService(new ToolGovernanceProperties());

        assertThat(service.blockedResult("generateAndSaveVoucher", ToolRiskLevel.WRITE_DRAFT))
                .isPresent();
        assertThat(service.blockedResult("deleteVoucher", ToolRiskLevel.DELETE))
                .isPresent();
    }
}
