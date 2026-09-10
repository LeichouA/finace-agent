package com.finance.agent.service.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** One immutable version of a tenant-scoped financial report. */
@Data
@TableName("fa_report")
public class FinancialReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long tenantId;
    private Long legalEntityId;
    private Long ledgerId;
    private String reportId;
    private String reportType;
    private String periodKey;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private Integer versionNo;
    private String status;
    private String schemaVersion;
    private String payload;
    private String sourceSummary;
    private String contentHash;
    private Integer rowCount;
    private Long createdByMemberId;
    private Long publishedByMemberId;
    private LocalDateTime createdAt;
    private LocalDateTime publishedAt;
}
