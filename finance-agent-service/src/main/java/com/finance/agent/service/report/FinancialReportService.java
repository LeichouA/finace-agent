package com.finance.agent.service.report;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finance.agent.core.security.TenantAuthorizationException;
import com.finance.agent.core.security.TenantExecutionContext;
import com.finance.agent.service.entity.FinancialReport;
import com.finance.agent.service.mapper.FinancialReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Tenant-safe access layer for the report-only financial domain. */
@Service
@RequiredArgsConstructor
public class FinancialReportService {

    private final FinancialReportMapper reportMapper;

    public List<FinancialReport> listPublished(
            TenantExecutionContext context,
            String reportType,
            String periodKey) {
        context.requirePermission("report:read");
        return reportMapper.selectList(Wrappers.<FinancialReport>lambdaQuery()
                .eq(FinancialReport::getTenantId, context.tenantId())
                .eq(FinancialReport::getLegalEntityId, context.legalEntityId())
                .eq(FinancialReport::getLedgerId, context.ledgerId())
                .eq(reportType != null && !reportType.isBlank(), FinancialReport::getReportType, reportType)
                .eq(periodKey != null && !periodKey.isBlank(), FinancialReport::getPeriodKey, periodKey)
                .eq(FinancialReport::getStatus, "PUBLISHED")
                .orderByDesc(FinancialReport::getPeriodEnd)
                .orderByDesc(FinancialReport::getVersionNo));
    }

    public FinancialReport requireReadable(
            TenantExecutionContext context,
            String reportId,
            int versionNo) {
        context.requirePermission("report:read");
        FinancialReport report = reportMapper.selectOne(Wrappers.<FinancialReport>lambdaQuery()
                .eq(FinancialReport::getTenantId, context.tenantId())
                .eq(FinancialReport::getLegalEntityId, context.legalEntityId())
                .eq(FinancialReport::getLedgerId, context.ledgerId())
                .eq(FinancialReport::getReportId, reportId)
                .eq(FinancialReport::getVersionNo, versionNo)
                .last("LIMIT 1"));
        if (report == null) {
            throw new TenantAuthorizationException("object_not_found", "report:read");
        }
        return report;
    }

    @Transactional
    public FinancialReport createDraft(
            TenantExecutionContext context,
            String reportType,
            String periodKey,
            LocalDate periodStart,
            LocalDate periodEnd,
            String payload,
            String sourceSummary,
            String contentHash,
            int rowCount) {
        context.requirePermission("report:create");
        FinancialReport report = new FinancialReport();
        report.setTenantId(context.tenantId());
        report.setLegalEntityId(context.legalEntityId());
        report.setLedgerId(context.ledgerId());
        report.setReportId(UUID.randomUUID().toString());
        report.setReportType(reportType);
        report.setPeriodKey(periodKey);
        report.setPeriodStart(periodStart);
        report.setPeriodEnd(periodEnd);
        report.setVersionNo(1);
        report.setStatus("DRAFT");
        report.setSchemaVersion("1.0");
        report.setPayload(payload);
        report.setSourceSummary(sourceSummary);
        report.setContentHash(contentHash);
        report.setRowCount(rowCount);
        report.setCreatedByMemberId(context.membershipId());
        reportMapper.insert(report);
        return report;
    }
}
