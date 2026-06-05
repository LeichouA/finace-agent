package com.finance.agent.service.agent.tools;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finance.agent.service.entity.Account;
import com.finance.agent.service.entity.AccountBalance;
import com.finance.agent.service.entity.Voucher;
import com.finance.agent.service.entity.VoucherEntry;
import com.finance.agent.service.mapper.AccountBalanceMapper;
import com.finance.agent.service.mapper.AccountMapper;
import com.finance.agent.service.mapper.VoucherEntryMapper;
import com.finance.agent.service.mapper.VoucherMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Query tools backed by database data only.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueryTools {

    private final AccountBalanceMapper accountBalanceMapper;
    private final AccountMapper accountMapper;
    private final VoucherMapper voucherMapper;
    private final VoucherEntryMapper voucherEntryMapper;

    @Tool(description = """
            Query account balance from database.
            Parameters: accountCode - account code, period - accounting period in yyyy-MM.
            If no database row exists, return dataAvailable=false and do not invent values.
            """)
    public Map<String, Object> queryAccountBalance(String accountCode, String period) {
        log.info("[QueryTools] queryAccountBalance: accountCode={}, period={}", accountCode, period);
        if (isBlank(accountCode) || isBlank(period)) {
            return noData("accountCode and period are required.");
        }

        AccountBalance balance = accountBalanceMapper.selectOne(
                Wrappers.<AccountBalance>lambdaQuery()
                        .eq(AccountBalance::getAccountCode, accountCode)
                        .eq(AccountBalance::getPeriod, period)
                        .last("LIMIT 1")
        );
        if (balance == null) {
            return noData("No account balance row found for accountCode=" + accountCode + ", period=" + period);
        }

        Account account = findAccount(accountCode);
        Map<String, Object> result = baseSuccess("fa_account_balance");
        result.put("accountCode", accountCode);
        result.put("accountName", account == null ? "" : account.getName());
        result.put("period", period);
        result.put("openingBalance", balance.getOpeningBalance());
        result.put("periodDebit", balance.getPeriodDebit());
        result.put("periodCredit", balance.getPeriodCredit());
        result.put("closingBalance", balance.getClosingBalance());
        result.put("rowCount", 1);
        return result;
    }

    @Tool(description = """
            Query account detail entries from vouchers in database.
            Parameters: accountCode, period, startDate(optional yyyy-MM-dd), endDate(optional yyyy-MM-dd).
            If no voucher entries exist, return dataAvailable=false.
            """)
    public Map<String, Object> queryDetailAccount(String accountCode, String period, String startDate, String endDate) {
        log.info("[QueryTools] queryDetailAccount: accountCode={}, period={}, startDate={}, endDate={}",
                accountCode, period, startDate, endDate);
        if (isBlank(accountCode)) {
            return noData("accountCode is required.");
        }

        List<Voucher> vouchers = queryVouchers(period, startDate, endDate);
        if (vouchers.isEmpty()) {
            return noData("No vouchers found for the requested period/date range.");
        }

        List<Long> voucherIds = vouchers.stream().map(Voucher::getId).toList();
        List<VoucherEntry> entries = voucherEntryMapper.selectList(
                Wrappers.<VoucherEntry>lambdaQuery()
                        .eq(VoucherEntry::getAccountCode, accountCode)
                        .in(VoucherEntry::getVoucherId, voucherIds)
                        .orderByAsc(VoucherEntry::getVoucherId)
                        .orderByAsc(VoucherEntry::getLineNo)
        );
        if (entries.isEmpty()) {
            return noData("No voucher entries found for accountCode=" + accountCode + ".");
        }

        Map<Long, Voucher> voucherMap = vouchers.stream()
                .collect(Collectors.toMap(Voucher::getId, Function.identity(), (left, right) -> left));
        List<Map<String, Object>> detailRows = entries.stream()
                .map(entry -> detailRow(entry, voucherMap.get(entry.getVoucherId())))
                .toList();

        Map<String, Object> result = baseSuccess("fa_voucher_entry");
        result.put("accountCode", accountCode);
        result.put("period", period);
        result.put("details", detailRows);
        result.put("rowCount", detailRows.size());
        return result;
    }

    @Tool(description = """
            Query general ledger from account balance database rows.
            Parameters: period - accounting period in yyyy-MM.
            If no account balance rows exist, return dataAvailable=false.
            """)
    public Map<String, Object> queryGeneralLedger(String period) {
        log.info("[QueryTools] queryGeneralLedger: period={}", period);
        if (isBlank(period)) {
            return noData("period is required.");
        }

        List<AccountBalance> balances = accountBalanceMapper.selectList(
                Wrappers.<AccountBalance>lambdaQuery()
                        .eq(AccountBalance::getPeriod, period)
                        .orderByAsc(AccountBalance::getAccountCode)
        );
        if (balances.isEmpty()) {
            return noData("No account balance rows found for period=" + period);
        }

        Map<String, Account> accountMap = loadAccounts(
                balances.stream().map(AccountBalance::getAccountCode).collect(Collectors.toSet())
        );
        List<Map<String, Object>> ledger = balances.stream()
                .map(balance -> ledgerRow(balance, accountMap.get(balance.getAccountCode())))
                .toList();

        Map<String, Object> result = baseSuccess("fa_account_balance");
        result.put("period", period);
        result.put("ledger", ledger);
        result.put("totalAccounts", ledger.size());
        return result;
    }

    @Tool(description = """
            Query trial balance from account balance database rows.
            Parameters: period - accounting period in yyyy-MM.
            If no account balance rows exist, return dataAvailable=false.
            """)
    public Map<String, Object> queryTrialBalance(String period) {
        log.info("[QueryTools] queryTrialBalance: period={}", period);
        if (isBlank(period)) {
            return noData("period is required.");
        }

        List<AccountBalance> balances = accountBalanceMapper.selectList(
                Wrappers.<AccountBalance>lambdaQuery().eq(AccountBalance::getPeriod, period)
        );
        if (balances.isEmpty()) {
            return noData("No account balance rows found for period=" + period);
        }

        BigDecimal totalDebit = balances.stream()
                .map(AccountBalance::getPeriodDebit)
                .map(this::nvl)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCredit = balances.stream()
                .map(AccountBalance::getPeriodCredit)
                .map(this::nvl)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> result = baseSuccess("fa_account_balance");
        result.put("period", period);
        result.put("rowCount", balances.size());
        result.put("totalDebit", totalDebit);
        result.put("totalCredit", totalCredit);
        result.put("balanced", totalDebit.compareTo(totalCredit) == 0);
        result.put("difference", totalDebit.subtract(totalCredit));
        return result;
    }

    @Tool(description = """
            Analyze finance data by dimension.
            Current schema has no reliable department/project/counterparty dimension fields in account balance rows.
            Return dataAvailable=false instead of estimating dimensional analysis.
            """)
    public Map<String, Object> analyzeByDimension(String dimension, String period) {
        log.info("[QueryTools] analyzeByDimension refused: dimension={}, period={}", dimension, period);
        Map<String, Object> result = noData("Dimension analysis is not supported by current grounded schema; no values are estimated.");
        result.put("dimension", dimension);
        result.put("period", period);
        return result;
    }

    private List<Voucher> queryVouchers(String period, String startDate, String endDate) {
        var query = Wrappers.<Voucher>lambdaQuery();
        if (!isBlank(period)) {
            query.eq(Voucher::getPeriod, period);
        }
        if (!isBlank(startDate)) {
            query.ge(Voucher::getVoucherDate, LocalDate.parse(startDate));
        }
        if (!isBlank(endDate)) {
            query.le(Voucher::getVoucherDate, LocalDate.parse(endDate));
        }
        if (isBlank(period) && isBlank(startDate) && isBlank(endDate)) {
            return Collections.emptyList();
        }
        return voucherMapper.selectList(query.orderByAsc(Voucher::getVoucherDate));
    }

    private Account findAccount(String accountCode) {
        return accountMapper.selectOne(
                Wrappers.<Account>lambdaQuery().eq(Account::getCode, accountCode).last("LIMIT 1")
        );
    }

    private Map<String, Account> loadAccounts(Set<String> accountCodes) {
        if (accountCodes == null || accountCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        return accountMapper.selectList(Wrappers.<Account>lambdaQuery().in(Account::getCode, accountCodes))
                .stream()
                .collect(Collectors.toMap(Account::getCode, Function.identity(), (left, right) -> left));
    }

    private Map<String, Object> ledgerRow(AccountBalance balance, Account account) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("accountCode", balance.getAccountCode());
        row.put("accountName", account == null ? "" : account.getName());
        row.put("category", account == null ? "" : account.getCategory());
        row.put("openingBalance", balance.getOpeningBalance());
        row.put("periodDebit", balance.getPeriodDebit());
        row.put("periodCredit", balance.getPeriodCredit());
        row.put("closingBalance", balance.getClosingBalance());
        return row;
    }

    private Map<String, Object> detailRow(VoucherEntry entry, Voucher voucher) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("voucherId", entry.getVoucherId());
        row.put("voucherNo", voucher == null ? "" : voucher.getVoucherNo());
        row.put("voucherDate", voucher == null ? null : voucher.getVoucherDate());
        row.put("status", voucher == null ? "" : voucher.getStatus());
        row.put("summary", entry.getSummary());
        row.put("debit", entry.getDebit());
        row.put("credit", entry.getCredit());
        row.put("lineNo", entry.getLineNo());
        return row;
    }

    private Map<String, Object> baseSuccess(String sourceTable) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("grounded", true);
        result.put("dataAvailable", true);
        result.put("sourceTable", sourceTable);
        return result;
    }

    private Map<String, Object> noData(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", false);
        result.put("grounded", true);
        result.put("dataAvailable", false);
        result.put("message", message);
        return result;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
