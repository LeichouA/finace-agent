package com.finance.agent.service.agent.governance;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.EnumSet;
import java.util.Map;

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

    @Test
    void explicitBlockWinsOverConfirmationExemption() {
        ToolGovernanceProperties properties = new ToolGovernanceProperties();
        properties.setConfirmationExemptRiskLevels(EnumSet.of(ToolRiskLevel.DELETE));
        properties.setRequireConfirmationForSideEffects(false);

        assertThat(new ToolGovernanceService(properties).blockedResult("deleteVoucher", ToolRiskLevel.DELETE))
                .hasValueSatisfying(result -> {
                    assertThat(result.get("success")).isEqualTo(false);
                    assertThat(result.get("reason")).isEqualTo("risk_level_blocked");
                });
    }

    @Test
    void unlistedSideEffectStillNeedsConfirmationButReadsDoNot() {
        ToolGovernanceService service = new ToolGovernanceService(new ToolGovernanceProperties());

        assertThat(service.blockedResult("sendReport", ToolRiskLevel.EXTERNAL_SEND))
                .hasValueSatisfying(result -> {
                    assertThat(result.get("requiresConfirmation")).isEqualTo(true);
                    assertThat(result.get("reason")).isEqualTo("confirmation_required");
                });
        assertThat(service.blockedResult("query", ToolRiskLevel.READ_ONLY)).isEmpty();
    }

    @Test
    void bindsApplicationPropertyNamesAndHonorsDisabledPolicy() {
        var source = new MapConfigurationPropertySource(Map.of(
                "agent.tool-governance.enabled", "true",
                "agent.tool-governance.require-confirmation-for-side-effects", "true",
                "agent.tool-governance.blocked-risk-levels", "EXPORT,WRITE_DRAFT,WRITE_FINAL,DELETE",
                "agent.tool-governance.confirmation-exempt-risk-levels", "EXTERNAL_SEND"
        ));
        ToolGovernanceProperties properties = new Binder(source)
                .bind("agent.tool-governance", Bindable.of(ToolGovernanceProperties.class)).get();
        ToolGovernanceService service = new ToolGovernanceService(properties);

        assertThat(service.blockedResult("sendReport", ToolRiskLevel.EXTERNAL_SEND)).isEmpty();
        assertThat(service.blockedResult("export", ToolRiskLevel.EXPORT)).isPresent();
        properties.setEnabled(false);
        assertThat(service.blockedResult("deleteVoucher", ToolRiskLevel.DELETE)).isEmpty();
    }
}
