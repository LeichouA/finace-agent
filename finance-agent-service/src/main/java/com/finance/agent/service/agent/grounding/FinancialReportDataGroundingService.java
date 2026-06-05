package com.finance.agent.service.agent.grounding;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finance.agent.api.vo.AnalysisEvidence;
import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.AgentType;
import com.finance.agent.core.agent.TaskResult;
import com.finance.agent.core.agent.ThinkingChainCollector;
import com.finance.agent.service.entity.Account;
import com.finance.agent.service.entity.AccountBalance;
import com.finance.agent.service.entity.Voucher;
import com.finance.agent.service.mapper.AccountBalanceMapper;
import com.finance.agent.service.mapper.AccountMapper;
import com.finance.agent.service.mapper.VoucherMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Database-first guard for financial report analysis requests.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FinancialReportDataGroundingService {

    private final AccountBalanceMapper accountBalanceMapper;
    private final AccountMapper accountMapper;
    private final VoucherMapper voucherMapper;
    private final ThinkingChainCollector thinkingChainCollector;
    private final FinancialReportIntentMatcher intentMatcher;
    private final FinancialReportDataQualityService dataQualityService;

    public Optional<AgentCoordinator.CollaborationResult> tryHandle(String sessionId, String message) {
        if (!intentMatcher.isFinancialReportDataRequest(message)) {
            return Optional.empty();
        }

        long start = System.currentTimeMillis();
        thinkingChainCollector.clearSteps(sessionId);
        int intentStep = thinkingChainCollector.startStep(
                sessionId,
                ThinkingChainCollector.StepType.INTENT_ANALYSIS,
                "Detect grounded report analysis",
                "Financial report data request requires database grounding"
        );
        thinkingChainCollector.completeStep(
                sessionId,
                intentStep,
                "Detected financial report data analysis request; model-only answer is disabled.",
                Map.of("groundingRequired", true)
        );

        Optional<String> period = intentMatcher.resolvePeriod(message);
        if (period.isEmpty()) {
            String content = """
                    请先指定要分析的会计期间，例如 `2026-02`。

                    财报数据分析必须先按期间查询数据库；当前请求没有明确期间，我不会用模型估算或编造财报数据。
                    """;
            return Optional.of(buildResult(sessionId, start, content, false, Map.of(
                    "grounded", true,
                    "periodResolved", false,
                    "reason", "missing_period"
            )));
        }

        try {
            GroundedFinancialReport report = analyzePeriod(period.get());
            int queryStep = thinkingChainCollector.startStep(
                    sessionId,
                    ThinkingChainCollector.StepType.TOOL_EXECUTION,
                    "Query financial database",
                    "Query fa_account_balance and fa_voucher"
            );
            thinkingChainCollector.completeStep(
                    sessionId,
                    queryStep,
                    report.isDataAvailable()
                            ? "Database query completed with financial rows."
                            : "Database query completed, but no report data was found.",
                    report.toMetadata()
            );

            int aggregateStep = thinkingChainCollector.startStep(
                    sessionId,
                    ThinkingChainCollector.StepType.RESULT_AGGREGATION,
                    "Build grounded report answer",
                    "Use database rows only"
            );
            thinkingChainCollector.completeStep(
                    sessionId,
                    aggregateStep,
                    "Grounded financial report answer completed.",
                    Map.of("dataAvailable", report.isDataAvailable())
            );

            return Optional.of(buildResult(sessionId, start, report.renderMarkdown(), true, report.toMetadata()));
        } catch (Exception e) {
            log.error("Grounded financial report query failed. sessionId={}, message={}", sessionId, message, e);
            String content = """
                    已尝试查询数据库，但财报数据查询失败，因此不会生成财报分析结论。

                    请先检查数据库连接、表结构和会计期间数据是否正常。错误信息：%s
                    """.formatted(e.getMessage() == null ? "unknown error" : e.getMessage());
            return Optional.of(buildResult(sessionId, start, content, false, Map.of(
                    "grounded", true,
                    "queryFailed", true,
                    "error", e.getMessage() == null ? "unknown error" : e.getMessage()
            )));
        }
    }

    public GroundedFinancialReport analyzePeriod(String rawPeriod) {
        String period = intentMatcher.normalizePeriod(rawPeriod)
                .orElseThrow(() -> new IllegalArgumentException("period is required, expected yyyy-MM"));

        List<AccountBalance> balances = accountBalanceMapper.selectList(
                Wrappers.<AccountBalance>lambdaQuery().eq(AccountBalance::getPeriod, period)
        );
        Long voucherCount = voucherMapper.selectCount(
                Wrappers.<Voucher>lambdaQuery().eq(Voucher::getPeriod, period)
        );

        List<AnalysisEvidence> evidence = new ArrayList<>();
        evidence.add(AnalysisEvidence.builder()
                .source("database:fa_account_balance")
                .tool("FinancialReportDataGroundingService")
                .metric("account_balance")
                .period(period)
                .filters(List.of("period = '" + period + "'"))
                .rowCount(balances.size())
                .summary("Account balance rows used for financial report analysis.")
                .build());
        evidence.add(AnalysisEvidence.builder()
                .source("database:fa_voucher")
                .tool("FinancialReportDataGroundingService")
                .metric("voucher_count")
                .period(period)
                .filters(List.of("period = '" + period + "'"))
                .rowCount(voucherCount == null ? 0 : voucherCount.intValue())
                .summary("Voucher count used as data availability evidence.")
                .build());

        if (balances.isEmpty()) {
            long safeVoucherCount = voucherCount == null ? 0 : voucherCount;
            List<FinancialDataQualityCheck> qualityChecks = dataQualityService.assess(
                    false,
                    0,
                    safeVoucherCount,
                    0,
                    Collections.emptyMap()
            );
            return GroundedFinancialReport.noData(
                    period,
                    safeVoucherCount,
                    evidence,
                    qualityChecks,
                    dataQualityService.riskLevel(qualityChecks),
                    dataQualityService.needHumanReview(qualityChecks)
            );
        }

        Set<String> accountCodes = balances.stream()
                .map(AccountBalance::getAccountCode)
                .filter(code -> code != null && !code.isBlank())
                .collect(Collectors.toSet());

        Map<String, Account> accountMap = accountCodes.isEmpty()
                ? Collections.emptyMap()
                : accountMapper.selectList(Wrappers.<Account>lambdaQuery().in(Account::getCode, accountCodes))
                .stream()
                .collect(Collectors.toMap(Account::getCode, account -> account, (left, right) -> left));

        Map<String, BigDecimal> categoryClosing = new LinkedHashMap<>();
        categoryClosing.put("asset", BigDecimal.ZERO);
        categoryClosing.put("liability", BigDecimal.ZERO);
        categoryClosing.put("equity", BigDecimal.ZERO);
        categoryClosing.put("income", BigDecimal.ZERO);
        categoryClosing.put("expense", BigDecimal.ZERO);
        categoryClosing.put("unknown", BigDecimal.ZERO);

        BigDecimal revenue = BigDecimal.ZERO;
        BigDecimal expense = BigDecimal.ZERO;
        List<Map<String, Object>> accountRows = new ArrayList<>();

        for (AccountBalance balance : balances) {
            String accountCode = balance.getAccountCode();
            Account account = accountMap.get(accountCode);
            String category = resolveCategory(accountCode, account);
            BigDecimal closing = nvl(balance.getClosingBalance());
            BigDecimal debit = nvl(balance.getPeriodDebit());
            BigDecimal credit = nvl(balance.getPeriodCredit());

            categoryClosing.merge(category, closing, BigDecimal::add);
            if ("income".equals(category)) {
                revenue = revenue.add(credit.subtract(debit));
            } else if ("expense".equals(category)) {
                expense = expense.add(debit.subtract(credit));
            }

            if (accountRows.size() < 30) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("accountCode", accountCode);
                row.put("accountName", account == null ? "" : account.getName());
                row.put("category", category);
                row.put("openingBalance", balance.getOpeningBalance());
                row.put("periodDebit", balance.getPeriodDebit());
                row.put("periodCredit", balance.getPeriodCredit());
                row.put("closingBalance", balance.getClosingBalance());
                accountRows.add(row);
            }
        }

        BigDecimal netProfit = revenue.subtract(expense);
        BigDecimal debtToAssetRatio = ratio(categoryClosing.get("liability"), categoryClosing.get("asset"));
        BigDecimal netProfitMargin = ratio(netProfit, revenue);
        BigDecimal balanceCheckDiff = categoryClosing.get("asset")
                .subtract(categoryClosing.get("liability"))
                .subtract(categoryClosing.get("equity"));

        Map<String, Object> metrics = new LinkedHashMap<>();
        metrics.put("assetClosingBalance", categoryClosing.get("asset"));
        metrics.put("liabilityClosingBalance", categoryClosing.get("liability"));
        metrics.put("equityClosingBalance", categoryClosing.get("equity"));
        metrics.put("revenue", revenue);
        metrics.put("expense", expense);
        metrics.put("netProfit", netProfit);
        metrics.put("debtToAssetRatio", debtToAssetRatio);
        metrics.put("netProfitMargin", netProfitMargin);
        metrics.put("balanceCheckDiff", balanceCheckDiff);

        long safeVoucherCount = voucherCount == null ? 0 : voucherCount;
        List<FinancialDataQualityCheck> qualityChecks = dataQualityService.assess(
                true,
                balances.size(),
                safeVoucherCount,
                accountMap.size(),
                metrics
        );

        return GroundedFinancialReport.withData(
                period,
                balances.size(),
                safeVoucherCount,
                accountMap.size(),
                metrics,
                accountRows,
                evidence,
                qualityChecks,
                dataQualityService.riskLevel(qualityChecks),
                dataQualityService.needHumanReview(qualityChecks)
        );
    }

    private AgentCoordinator.CollaborationResult buildResult(
            String sessionId,
            long start,
            String content,
            boolean handledSuccessfully,
            Map<String, Object> metadata
    ) {
        long elapsed = System.currentTimeMillis() - start;
        TaskResult taskResult = TaskResult.builder()
                .taskId(UUID.randomUUID().toString())
                .agentType(AgentType.REPORT)
                .status(handledSuccessfully ? TaskResult.Status.SUCCESS : TaskResult.Status.FAILED)
                .content(handledSuccessfully ? content : null)
                .errorMessage(handledSuccessfully ? null : content)
                .elapsedMs(elapsed)
                .startTime(LocalDateTime.now().minusNanos(elapsed * 1_000_000))
                .endTime(LocalDateTime.now())
                .extractedData(metadata)
                .build();

        AgentCoordinator.CollaborationResult result = new AgentCoordinator.CollaborationResult(
                handledSuccessfully,
                content,
                List.of(taskResult),
                metadata,
                elapsed
        );
        result.setThinkingSteps(thinkingChainCollector.getSteps(sessionId));
        return result;
    }

    private String resolveCategory(String accountCode, Account account) {
        if (account != null && account.getCategory() != null && !account.getCategory().isBlank()) {
            return account.getCategory();
        }
        if (accountCode == null || accountCode.isBlank()) {
            return "unknown";
        }
        try {
            int code = Integer.parseInt(accountCode.replaceAll("\\D", ""));
            if (code >= 1000 && code < 2000) {
                return "asset";
            }
            if (code >= 2000 && code < 3000) {
                return "liability";
            }
            if (code >= 4000 && code < 5000) {
                return "equity";
            }
            if ((code >= 6000 && code < 6400) || code == 6111) {
                return "income";
            }
            if ((code >= 5000 && code < 6000) || code >= 6400) {
                return "expense";
            }
        } catch (NumberFormatException ignored) {
            return "unknown";
        }
        return "unknown";
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal ratio(Object numerator, Object denominator) {
        BigDecimal n = numerator instanceof BigDecimal value ? value : BigDecimal.ZERO;
        BigDecimal d = denominator instanceof BigDecimal value ? value : BigDecimal.ZERO;
        if (d.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return n.divide(d, 4, RoundingMode.HALF_UP);
    }

    public static class GroundedFinancialReport {
        private static final DecimalFormat MONEY = new DecimalFormat("#,##0.00");

        private final String period;
        private final boolean dataAvailable;
        private final long accountBalanceRows;
        private final long voucherRows;
        private final long accountRows;
        private final Map<String, Object> metrics;
        private final List<Map<String, Object>> sampleAccountRows;
        private final List<AnalysisEvidence> evidence;
        private final List<FinancialDataQualityCheck> qualityChecks;
        private final String riskLevel;
        private final boolean needHumanReview;

        private GroundedFinancialReport(
                String period,
                boolean dataAvailable,
                long accountBalanceRows,
                long voucherRows,
                long accountRows,
                Map<String, Object> metrics,
                List<Map<String, Object>> sampleAccountRows,
                List<AnalysisEvidence> evidence,
                List<FinancialDataQualityCheck> qualityChecks,
                String riskLevel,
                boolean needHumanReview
        ) {
            this.period = period;
            this.dataAvailable = dataAvailable;
            this.accountBalanceRows = accountBalanceRows;
            this.voucherRows = voucherRows;
            this.accountRows = accountRows;
            this.metrics = metrics;
            this.sampleAccountRows = sampleAccountRows;
            this.evidence = evidence;
            this.qualityChecks = qualityChecks;
            this.riskLevel = riskLevel;
            this.needHumanReview = needHumanReview;
        }

        static GroundedFinancialReport noData(
                String period,
                long voucherRows,
                List<AnalysisEvidence> evidence,
                List<FinancialDataQualityCheck> qualityChecks,
                String riskLevel,
                boolean needHumanReview
        ) {
            return new GroundedFinancialReport(
                    period,
                    false,
                    0,
                    voucherRows,
                    0,
                    Collections.emptyMap(),
                    Collections.emptyList(),
                    evidence,
                    qualityChecks,
                    riskLevel,
                    needHumanReview
            );
        }

        static GroundedFinancialReport withData(
                String period,
                long accountBalanceRows,
                long voucherRows,
                long accountRows,
                Map<String, Object> metrics,
                List<Map<String, Object>> sampleAccountRows,
                List<AnalysisEvidence> evidence,
                List<FinancialDataQualityCheck> qualityChecks,
                String riskLevel,
                boolean needHumanReview
        ) {
            return new GroundedFinancialReport(
                    period,
                    true,
                    accountBalanceRows,
                    voucherRows,
                    accountRows,
                    metrics,
                    sampleAccountRows,
                    evidence,
                    qualityChecks,
                    riskLevel,
                    needHumanReview
            );
        }

        public boolean isDataAvailable() {
            return dataAvailable;
        }

        public Map<String, Object> toToolResult() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", dataAvailable);
            result.put("grounded", true);
            result.put("period", period);
            result.put("dataAvailable", dataAvailable);
            result.put("rowCounts", rowCounts());
            result.put("metrics", metrics);
            result.put("sampleAccountRows", sampleAccountRows);
            result.put("evidence", evidence);
            result.put("qualityChecks", qualityChecksAsMaps());
            result.put("riskLevel", riskLevel);
            result.put("needHumanReview", needHumanReview);
            result.put("message", dataAvailable
                    ? "Database-grounded financial report data is available."
                    : "No financial report base data found for this period; do not generate analysis.");
            return result;
        }

        public Map<String, Object> toMetadata() {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("grounded", true);
            metadata.put("period", period);
            metadata.put("dataAvailable", dataAvailable);
            metadata.put("rowCounts", rowCounts());
            metadata.put("sourceTables", List.of("fa_account_balance", "fa_voucher", "fa_account"));
            metadata.put("evidence", evidence);
            metadata.put("qualityChecks", qualityChecksAsMaps());
            metadata.put("riskLevel", riskLevel);
            metadata.put("needHumanReview", needHumanReview);
            return metadata;
        }

        public String renderMarkdown() {
            if (!dataAvailable) {
                return """
                        ## %s 财报数据分析

                        我已查询数据库，但没有找到该期间可用于财报分析的基础数据，因此不能生成财报分析结论。

                        | 数据源 | 过滤条件 | 查询结果 |
                        | --- | --- | ---: |
                        | fa_account_balance | period = `%s` | %d 行 |
                        | fa_voucher | period = `%s` | %d 张 |

                        ### 数据质量

                        %s

                        处理原则：没有数据库数据时，不使用模型估算、不套用示例数、不编造趋势和结论。请先导入或生成 `%s` 的凭证、科目余额或报表基础数据后再分析。
                        """.formatted(period, period, accountBalanceRows, period, voucherRows, renderQualityChecks(), period);
            }

            BigDecimal asset = metric("assetClosingBalance");
            BigDecimal liability = metric("liabilityClosingBalance");
            BigDecimal equity = metric("equityClosingBalance");
            BigDecimal revenue = metric("revenue");
            BigDecimal expense = metric("expense");
            BigDecimal netProfit = metric("netProfit");
            BigDecimal debtRatio = metric("debtToAssetRatio").multiply(new BigDecimal("100"));
            BigDecimal profitMargin = metric("netProfitMargin").multiply(new BigDecimal("100"));
            BigDecimal balanceDiff = metric("balanceCheckDiff");

            StringBuilder sb = new StringBuilder();
            sb.append("## ").append(period).append(" 财报数据分析\n\n");
            sb.append("以下结论只基于数据库查询结果，不包含模型估算值。\n\n");
            sb.append("| 数据源 | 过滤条件 | 查询结果 |\n");
            sb.append("| --- | --- | ---: |\n");
            sb.append("| fa_account_balance | period = `").append(period).append("` | ")
                    .append(accountBalanceRows).append(" 行 |\n");
            sb.append("| fa_voucher | period = `").append(period).append("` | ")
                    .append(voucherRows).append(" 张 |\n");
            sb.append("| fa_account | account_code in balance rows | ")
                    .append(accountRows).append(" 个科目 |\n\n");

            sb.append("### 核心指标\n\n");
            sb.append("| 指标 | 金额/比例 |\n");
            sb.append("| --- | ---: |\n");
            sb.append("| 资产类期末余额 | ").append(money(asset)).append(" |\n");
            sb.append("| 负债类期末余额 | ").append(money(liability)).append(" |\n");
            sb.append("| 权益类期末余额 | ").append(money(equity)).append(" |\n");
            sb.append("| 本期收入发生额 | ").append(money(revenue)).append(" |\n");
            sb.append("| 本期费用/成本发生额 | ").append(money(expense)).append(" |\n");
            sb.append("| 本期净利润估算口径 | ").append(money(netProfit)).append(" |\n");
            sb.append("| 资产负债率 | ").append(percent(debtRatio)).append(" |\n");
            sb.append("| 净利率 | ").append(percent(profitMargin)).append(" |\n\n");

            sb.append("### 数据校验\n\n");
            sb.append(renderQualityChecks()).append("\n");
            if (balanceDiff.abs().compareTo(new BigDecimal("0.01")) <= 0) {
                sb.append("- 资产 = 负债 + 权益，资产负债表基础校验通过。\n");
            } else {
                sb.append("- 资产 - 负债 - 权益 = ").append(money(balanceDiff))
                        .append("，需要检查科目分类、余额方向或结转数据。\n");
            }
            if (voucherRows == 0) {
                sb.append("- 当前期间未查到凭证记录，分析仅依赖科目余额表。\n");
            }
            sb.append("- 未查到的口径不会补数；现金流量表需要现金流项目或凭证明细进一步重构。\n\n");

            sb.append("### 结论\n\n");
            sb.append("- 该回答已经完成数据库取数，证据链见 `fa_account_balance` 和 `fa_voucher` 查询结果。\n");
            sb.append("- 如需更细的经营分析，下一步应按收入、成本、费用、现金类科目展开明细凭证和辅助核算维度。\n");
            return sb.toString();
        }

        private Map<String, Object> rowCounts() {
            Map<String, Object> rowCounts = new LinkedHashMap<>();
            rowCounts.put("fa_account_balance", accountBalanceRows);
            rowCounts.put("fa_voucher", voucherRows);
            rowCounts.put("fa_account", accountRows);
            return rowCounts;
        }

        private List<Map<String, Object>> qualityChecksAsMaps() {
            return qualityChecks == null ? List.of() : qualityChecks.stream()
                    .map(FinancialDataQualityCheck::toMap)
                    .toList();
        }

        private String renderQualityChecks() {
            if (qualityChecks == null || qualityChecks.isEmpty()) {
                return "- 未生成数据质量检查。";
            }
            StringBuilder sb = new StringBuilder();
            for (FinancialDataQualityCheck check : qualityChecks) {
                sb.append("- [").append(check.severity().name()).append("] ")
                        .append(check.message()).append('\n');
            }
            return sb.toString().trim();
        }

        private BigDecimal metric(String key) {
            Object value = metrics.get(key);
            return value instanceof BigDecimal decimal ? decimal : BigDecimal.ZERO;
        }

        private String money(BigDecimal value) {
            return MONEY.format(value == null ? BigDecimal.ZERO : value);
        }

        private String percent(BigDecimal value) {
            return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP) + "%";
        }
    }
}
