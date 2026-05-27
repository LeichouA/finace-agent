package com.finance.agent.service.voucher;

import com.finance.agent.service.entity.Account;
import com.finance.agent.service.mapper.AccountMapper;
import com.finance.agent.service.voucher.model.VoucherPreview;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 凭证合规校验器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherValidator {
    
    private final AccountMapper accountMapper;
    
    /**
     * 校验凭证预览
     */
    public ValidationResult validate(VoucherPreview preview) {
        ValidationResult result = new ValidationResult();
        
        // 1. 借贷平衡校验
        validateBalance(preview, result);
        
        // 2. 科目有效性校验
        validateAccounts(preview, result);
        
        // 3. 金额合理性校验
        validateAmounts(preview, result);
        
        // 4. 日期有效性校验
        validateDate(preview, result);
        
        return result;
    }
    
    /**
     * 借贷平衡校验
     */
    private void validateBalance(VoucherPreview preview, ValidationResult result) {
        BigDecimal debitTotal = preview.getDebitTotal();
        BigDecimal creditTotal = preview.getCreditTotal();
        
        if (debitTotal == null) debitTotal = BigDecimal.ZERO;
        if (creditTotal == null) creditTotal = BigDecimal.ZERO;
        
        BigDecimal diff = debitTotal.subtract(creditTotal).abs();
        
        // 允许0.01的误差
        if (diff.compareTo(new BigDecimal("0.01")) > 0) {
            result.addError(String.format("借贷不平衡，借方合计: %s，贷方合计: %s，差额: %s",
                    debitTotal, creditTotal, diff));
        }
    }
    
    /**
     * 科目有效性校验
     */
    private void validateAccounts(VoucherPreview preview, ValidationResult result) {
        for (VoucherPreview.EntryPreview entry : preview.getEntries()) {
            Account account = accountMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Account>()
                    .eq(Account::getCode, entry.getAccountCode())
            );
            
            if (account == null) {
                result.addError(String.format("科目编码 %s 不存在", entry.getAccountCode()));
            } else if (!Boolean.TRUE.equals(account.getEnabled())) {
                result.addError(String.format("科目 %s 已停用", entry.getAccountName()));
            }
        }
    }
    
    /**
     * 金额合理性校验
     */
    private void validateAmounts(VoucherPreview preview, ValidationResult result) {
        for (VoucherPreview.EntryPreview entry : preview.getEntries()) {
            BigDecimal debit = entry.getDebit();
            BigDecimal credit = entry.getCredit();
            
            if (debit != null && debit.compareTo(BigDecimal.ZERO) <= 0) {
                result.addError(String.format("科目 %s 借方金额必须大于0", entry.getAccountName()));
            }
            if (credit != null && credit.compareTo(BigDecimal.ZERO) <= 0) {
                result.addError(String.format("科目 %s 贷方金额必须大于0", entry.getAccountName()));
            }
            
            // 同一行不能同时有借贷
            if (debit != null && credit != null && 
                debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                result.addError(String.format("科目 %s 同一行不能同时有借方和贷方金额", entry.getAccountName()));
            }
        }
    }
    
    /**
     * 日期有效性校验
     */
    private void validateDate(VoucherPreview preview, ValidationResult result) {
        try {
            LocalDate voucherDate = LocalDate.parse(preview.getVoucherDate());
            String period = preview.getPeriod();
            
            // 校验日期与期间匹配
            YearMonth voucherYearMonth = YearMonth.from(voucherDate);
            YearMonth periodYearMonth = YearMonth.parse(period, DateTimeFormatter.ofPattern("yyyy-MM"));
            
            if (!voucherYearMonth.equals(periodYearMonth)) {
                result.addWarning(String.format("凭证日期 %s 不在会计期间 %s 内", 
                        preview.getVoucherDate(), period));
            }
            
            // 校验日期不能是未来
            if (voucherDate.isAfter(LocalDate.now())) {
                result.addWarning("凭证日期为未来日期，请确认");
            }
            
        } catch (Exception e) {
            result.addError("日期格式错误: " + preview.getVoucherDate());
        }
    }
    
    /**
     * 校验结果
     */
    public static class ValidationResult {
        
        private final List<String> errors = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();
        
        public void addError(String error) {
            errors.add(error);
        }
        
        public void addWarning(String warning) {
            warnings.add(warning);
        }
        
        public boolean isValid() {
            return errors.isEmpty();
        }
        
        public boolean hasWarnings() {
            return !warnings.isEmpty();
        }
        
        public List<String> getErrors() {
            return errors;
        }
        
        public List<String> getWarnings() {
            return warnings;
        }
    }
}
