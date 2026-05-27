package com.finance.agent.service.voucher;

import cn.hutool.core.util.StrUtil;
import com.finance.agent.service.entity.Account;
import com.finance.agent.service.entity.Voucher;
import com.finance.agent.service.entity.VoucherEntry;
import com.finance.agent.service.mapper.AccountMapper;
import com.finance.agent.service.mapper.VoucherEntryMapper;
import com.finance.agent.service.mapper.VoucherMapper;
import com.finance.agent.service.voucher.model.VoucherEntity;
import com.finance.agent.service.voucher.model.VoucherPreview;
import com.finance.agent.service.voucher.model.VoucherTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 凭证智能生成服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoucherGeneratorService {
    
    private final VoucherTemplateRepository templateRepository;
    private final VoucherValidator voucherValidator;
    private final AccountMapper accountMapper;
    private final VoucherMapper voucherMapper;
    private final VoucherEntryMapper voucherEntryMapper;
    
    /**
     * 金额提取正则
     * 支持: 100万, 100万元, 100元, 100块, 1000000, 1,000,000
     */
    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(万|万元|亿|元|块)?"
    );
    
    /**
     * 日期提取正则
     * 支持: 今天, 昨天, 明天, 2026-01-15, 1月15日
     */
    private static final Pattern DATE_PATTERN = Pattern.compile(
            "(今天|昨天|明天|前天|后天)|(\\d{4}[-/]\\d{1,2}[-/]\\d{1,2})|(\\d{1,2})月(\\d{1,2})[日号]"
    );
    
    /**
     * 智能生成凭证预览
     *
     * @param description 用户描述
     * @param period      会计期间
     * @return 凭证预览
     */
    public VoucherPreview generatePreview(String description, String period) {
        log.info("开始智能生成凭证, 描述: {}, 期间: {}", description, period);
        
        // 1. 实体抽取
        VoucherEntity entity = extractEntity(description);
        entity.setOriginalDescription(description);
        
        // 设置默认期间
        if (StrUtil.isBlank(period)) {
            period = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        }
        
        // 设置默认日期
        if (entity.getDate() == null) {
            entity.setDate(LocalDate.now());
        }
        
        // 2. 模板匹配
        Optional<VoucherTemplate> templateOpt = templateRepository.matchTemplate(description);
        if (templateOpt.isEmpty()) {
            throw new RuntimeException("无法匹配凭证模板，请提供更详细的业务描述");
        }
        
        VoucherTemplate template = templateOpt.get();
        log.info("匹配到模板: {}", template.getName());
        
        // 3. 生成凭证预览
        VoucherPreview preview = buildPreview(entity, template, period);
        
        // 4. 合规校验
        VoucherValidator.ValidationResult validationResult = voucherValidator.validate(preview);
        if (!validationResult.isValid()) {
            preview.getSuggestions().addAll(validationResult.getErrors());
        }
        if (validationResult.hasWarnings()) {
            preview.getSuggestions().addAll(validationResult.getWarnings());
        }
        
        return preview;
    }
    
    /**
     * 从自然语言中抽取实体
     */
    private VoucherEntity extractEntity(String description) {
        VoucherEntity entity = new VoucherEntity();
        
        // 提取金额
        extractAmount(description, entity);
        
        // 提取日期
        extractDate(description, entity);
        
        // 提取对方单位/人
        extractCounterparty(description, entity);
        
        // 提取关键词
        extractKeywords(description, entity);
        
        // 计算置信度
        calculateConfidence(entity);
        
        log.info("实体抽取结果: amount={}, date={}, counterparty={}, confidence={}",
                entity.getAmount(), entity.getDate(), entity.getCounterparty(), entity.getConfidence());
        
        return entity;
    }
    
    /**
     * 提取金额
     */
    private void extractAmount(String description, VoucherEntity entity) {
        Matcher matcher = AMOUNT_PATTERN.matcher(description);
        if (matcher.find()) {
            BigDecimal amount = new BigDecimal(matcher.group(1));
            String unit = matcher.group(2);
            
            // 单位转换
            if (unit != null) {
                switch (unit) {
                    case "万":
                    case "万元":
                        amount = amount.multiply(new BigDecimal("10000"));
                        break;
                    case "亿":
                        amount = amount.multiply(new BigDecimal("100000000"));
                        break;
                }
            }
            
            entity.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        }
    }
    
    /**
     * 提取日期
     */
    private void extractDate(String description, VoucherEntity entity) {
        Matcher matcher = DATE_PATTERN.matcher(description);
        if (matcher.find()) {
            String relativeDate = matcher.group(1);
            String absoluteDate = matcher.group(2);
            
            if (relativeDate != null) {
                switch (relativeDate) {
                    case "今天":
                        entity.setDate(LocalDate.now());
                        break;
                    case "昨天":
                        entity.setDate(LocalDate.now().minusDays(1));
                        break;
                    case "明天":
                        entity.setDate(LocalDate.now().plusDays(1));
                        break;
                    case "前天":
                        entity.setDate(LocalDate.now().minusDays(2));
                        break;
                    case "后天":
                        entity.setDate(LocalDate.now().plusDays(2));
                        break;
                }
            } else if (absoluteDate != null) {
                entity.setDate(LocalDate.parse(absoluteDate.replace("/", "-")));
            }
        }
    }
    
    /**
     * 提取对方单位/人
     */
    private void extractCounterparty(String description, VoucherEntity entity) {
        // 常见模式: "收到张三...", "支付给李四...", "向王五..."
        Pattern pattern = Pattern.compile("(收到|支付给|向|付给|来自)([\\u4e00-\\u9fa5]{2,4})(的|投资|货款|款)?");
        Matcher matcher = pattern.matcher(description);
        if (matcher.find()) {
            entity.setCounterparty(matcher.group(2));
        }
    }
    
    /**
     * 提取关键词
     */
    private void extractKeywords(String description, VoucherEntity entity) {
        // 简单分词，提取2-4字的中文词组
        Pattern pattern = Pattern.compile("[\\u4e00-\\u9fa5]{2,4}");
        Matcher matcher = pattern.matcher(description);
        while (matcher.find()) {
            entity.getKeywords().add(matcher.group());
        }
    }
    
    /**
     * 计算置信度
     */
    private void calculateConfidence(VoucherEntity entity) {
        double confidence = 0.5;
        
        if (entity.getAmount() != null) {
            confidence += 0.2;
        }
        if (entity.getDate() != null) {
            confidence += 0.1;
        }
        if (entity.getCounterparty() != null) {
            confidence += 0.1;
        }
        if (!entity.getKeywords().isEmpty()) {
            confidence += 0.1;
        }
        
        entity.setConfidence(Math.min(confidence, 1.0));
    }
    
    /**
     * 构建凭证预览
     */
    private VoucherPreview buildPreview(VoucherEntity entity, VoucherTemplate template, String period) {
        VoucherPreview preview = new VoucherPreview();
        preview.setVoucherDate(entity.getDate().toString());
        preview.setPeriod(period);
        preview.setMatchedTemplate(template.getName());
        preview.setConfidence(entity.getConfidence());
        
        // 生成凭证号
        preview.setVoucherNo(generateVoucherNo(period));
        
        // 生成分录
        BigDecimal debitTotal = BigDecimal.ZERO;
        BigDecimal creditTotal = BigDecimal.ZERO;
        
        for (VoucherTemplate.TemplateEntry templateEntry : template.getEntries()) {
            VoucherPreview.EntryPreview entry = new VoucherPreview.EntryPreview();
            
            // 设置科目
            entry.setAccountCode(templateEntry.getAccountCode());
            entry.setAccountName(getAccountName(templateEntry.getAccountCode(), templateEntry.getAccountName()));
            
            // 计算金额
            BigDecimal entryAmount = calculateAmount(templateEntry.getAmountExpr(), entity.getAmount());
            
            // 设置借贷方向
            if ("debit".equals(templateEntry.getDirection())) {
                entry.setDebit(entryAmount);
                debitTotal = debitTotal.add(entryAmount);
            } else {
                entry.setCredit(entryAmount);
                creditTotal = creditTotal.add(entryAmount);
            }
            
            // 生成摘要
            String summary = templateEntry.getSummaryTemplate()
                    .replace("{counterparty}", entity.getCounterparty() != null ? entity.getCounterparty() : "")
                    .replace("{amount}", entity.getAmount() != null ? entity.getAmount().toString() : "")
                    .replace("{date}", entity.getDate() != null ? entity.getDate().toString() : "");
            entry.setSummary(summary);
            
            entry.setConfidence(entity.getConfidence());
            
            preview.getEntries().add(entry);
        }
        
        preview.setDebitTotal(debitTotal);
        preview.setCreditTotal(creditTotal);
        
        return preview;
    }
    
    /**
     * 计算金额表达式
     */
    private BigDecimal calculateAmount(String expr, BigDecimal baseAmount) {
        if (baseAmount == null) {
            return BigDecimal.ZERO;
        }
        
        if ("amount".equals(expr)) {
            return baseAmount;
        }
        
        // 处理含税金额拆分: amount/1.13, amount/1.13*0.13
        try {
            if (expr.startsWith("amount/")) {
                String divisorStr = expr.substring("amount/".length());
                if (divisorStr.contains("*")) {
                    // amount/1.13*0.13
                    String[] parts = divisorStr.split("\\*");
                    BigDecimal divisor = new BigDecimal(parts[0]);
                    BigDecimal multiplier = new BigDecimal(parts[1]);
                    return baseAmount.divide(divisor, 4, RoundingMode.HALF_UP)
                            .multiply(multiplier)
                            .setScale(2, RoundingMode.HALF_UP);
                } else {
                    // amount/1.13
                    BigDecimal divisor = new BigDecimal(divisorStr);
                    return baseAmount.divide(divisor, 2, RoundingMode.HALF_UP);
                }
            }
        } catch (Exception e) {
            log.warn("金额表达式计算失败: {}", expr, e);
        }
        
        return baseAmount;
    }
    
    /**
     * 获取科目名称
     */
    private String getAccountName(String accountCode, String defaultName) {
        Account account = accountMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Account>()
                        .eq(Account::getCode, accountCode)
        );
        return account != null ? account.getName() : defaultName;
    }
    
    /**
     * 生成凭证号
     */
    private String generateVoucherNo(String period) {
        // 查询当前期间最大凭证号
        Long count = voucherMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.finance.agent.service.entity.Voucher>()
                        .eq(com.finance.agent.service.entity.Voucher::getPeriod, period)
        );
        return String.format("记-%s-%03d", period, count + 1);
    }
    
    /**
     * 保存凭证到数据库
     *
     * @param preview 凭证预览
     * @return 保存后的凭证实体
     */
    @Transactional(rollbackFor = Exception.class)
    public Voucher saveVoucher(VoucherPreview preview) {
        log.info("保存凭证到数据库: {}", preview.getVoucherNo());
        
        // 1. 保存凭证主表
        Voucher voucher = new Voucher();
        voucher.setVoucherNo(preview.getVoucherNo());
        voucher.setVoucherDate(LocalDate.parse(preview.getVoucherDate()));
        voucher.setPeriod(preview.getPeriod());
        voucher.setSourceType("ai_generated");
        voucher.setStatus("draft");  // 草稿状态
        voucher.setDebitTotal(preview.getDebitTotal());
        voucher.setCreditTotal(preview.getCreditTotal());
        voucher.setAttachmentCount(0);
        
        voucherMapper.insert(voucher);
        log.info("凭证主表保存成功, ID: {}", voucher.getId());
        
        // 2. 保存凭证分录
        int lineNo = 1;
        for (VoucherPreview.EntryPreview entryPreview : preview.getEntries()) {
            VoucherEntry entry = new VoucherEntry();
            entry.setVoucherId(voucher.getId());
            entry.setAccountCode(entryPreview.getAccountCode());
            entry.setSummary(entryPreview.getSummary());
            entry.setDebit(entryPreview.getDebit());
            entry.setCredit(entryPreview.getCredit());
            entry.setLineNo(lineNo++);
            
            // 查询科目ID
            Account account = accountMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Account>()
                            .eq(Account::getCode, entryPreview.getAccountCode())
            );
            if (account != null) {
                entry.setAccountId(account.getId());
            }
            
            voucherEntryMapper.insert(entry);
        }
        log.info("凭证分录保存成功, 共 {} 条", preview.getEntries().size());
        
        return voucher;
    }
    
    /**
     * 生成凭证并保存（一步完成）
     *
     * @param description 用户描述
     * @param period      会计期间
     * @return 保存后的凭证实体
     */
    @Transactional(rollbackFor = Exception.class)
    public Voucher generateAndSave(String description, String period) {
        // 1. 生成预览
        VoucherPreview preview = generatePreview(description, period);
        
        // 2. 保存到数据库
        return saveVoucher(preview);
    }
}
