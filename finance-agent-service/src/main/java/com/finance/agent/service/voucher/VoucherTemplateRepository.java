package com.finance.agent.service.voucher;

import com.finance.agent.service.voucher.model.VoucherTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * 凭证模板库
 * 维护常见业务的凭证模板
 */
@Component
public class VoucherTemplateRepository {
    
    private final Map<String, VoucherTemplate> templateMap = new HashMap<>();
    private final List<VoucherTemplate> templates = new ArrayList<>();
    
    public VoucherTemplateRepository() {
        initTemplates();
    }
    
    /**
     * 初始化预设模板
     */
    private void initTemplates() {
        // 1. 收到投资款
        addTemplate(createTemplate(
            "T001", "收到投资款", "investment",
            List.of("投资", "注资", "股东出资", "注册资本", "出资"),
            List.of(
                createEntry("1002", "银行存款", "debit", "amount", "收到{counterparty}投资款"),
                createEntry("4001", "实收资本", "credit", "amount", "收到{counterparty}投资款")
            )
        ));
        
        // 2. 销售收款(含税)
        addTemplate(createTemplate(
            "T002", "销售收款", "sales",
            List.of("销售", "收款", "开票", "发票", "卖出", "出售"),
            List.of(
                createEntry("1002", "银行存款", "debit", "amount", "销售{counterparty}商品款"),
                createEntry("6001", "主营业务收入", "credit", "amount/1.13", "销售商品收入"),
                createEntry("2221", "应交税费-应交增值税(销项税额)", "credit", "amount/1.13*0.13", "销项税额")
            )
        ));
        
        // 3. 采购付款(含税)
        addTemplate(createTemplate(
            "T003", "采购付款", "purchase",
            List.of("采购", "付款", "进货", "购买", "购入"),
            List.of(
                createEntry("1403", "原材料", "debit", "amount/1.13", "采购原材料"),
                createEntry("2221", "应交税费-应交增值税(进项税额)", "debit", "amount/1.13*0.13", "进项税额"),
                createEntry("1002", "银行存款", "credit", "amount", "支付{counterparty}货款")
            )
        ));
        
        // 4. 报销费用
        addTemplate(createTemplate(
            "T004", "报销费用", "expense",
            List.of("报销", "费用", "支出", "花费", "花费"),
            List.of(
                createEntry("6602", "管理费用", "debit", "amount", "{counterparty}报销{summary}"),
                createEntry("1001", "库存现金", "credit", "amount", "支付报销款")
            )
        ));
        
        // 5. 工资发放
        addTemplate(createTemplate(
            "T005", "工资发放", "salary",
            List.of("工资", "发放", "薪酬", "薪资", "发工资"),
            List.of(
                createEntry("2211", "应付职工薪酬", "debit", "amount", "发放员工工资"),
                createEntry("1002", "银行存款", "credit", "amount", "发放员工工资")
            )
        ));
        
        // 6. 银行借款
        addTemplate(createTemplate(
            "T006", "银行借款", "loan",
            List.of("借款", "贷款", "融资", "借贷"),
            List.of(
                createEntry("1002", "银行存款", "debit", "amount", "取得银行借款"),
                createEntry("2501", "长期借款", "credit", "amount", "取得银行借款")
            )
        ));
        
        // 7. 归还借款
        addTemplate(createTemplate(
            "T007", "归还借款", "repay_loan",
            List.of("还款", "还贷", "归还借款", "偿还"),
            List.of(
                createEntry("2501", "长期借款", "debit", "amount", "归还银行借款"),
                createEntry("1002", "银行存款", "credit", "amount", "归还银行借款")
            )
        ));
        
        // 8. 提现
        addTemplate(createTemplate(
            "T008", "银行提现", "withdraw",
            List.of("提现", "取现", "取款", "提取现金"),
            List.of(
                createEntry("1001", "库存现金", "debit", "amount", "银行提现"),
                createEntry("1002", "银行存款", "credit", "amount", "银行提现")
            )
        ));
        
        // 9. 存现
        addTemplate(createTemplate(
            "T009", "现金存银行", "deposit",
            List.of("存现", "存款", "存入银行", "现金存银行"),
            List.of(
                createEntry("1002", "银行存款", "debit", "amount", "现金存银行"),
                createEntry("1001", "库存现金", "credit", "amount", "现金存银行")
            )
        ));
        
        // 10. 计提折旧
        addTemplate(createTemplate(
            "T010", "计提折旧", "depreciation",
            List.of("折旧", "计提折旧", "摊销"),
            List.of(
                createEntry("6602", "管理费用-折旧费", "debit", "amount", "计提本月折旧"),
                createEntry("1602", "累计折旧", "credit", "amount", "计提本月折旧")
            )
        ));
    }
    
    private void addTemplate(VoucherTemplate template) {
        templateMap.put(template.getId(), template);
        templates.add(template);
    }
    
    private VoucherTemplate createTemplate(String id, String name, String businessType,
                                           List<String> keywords, List<VoucherTemplate.TemplateEntry> entries) {
        VoucherTemplate template = new VoucherTemplate();
        template.setId(id);
        template.setName(name);
        template.setBusinessType(businessType);
        template.setKeywords(keywords);
        template.setEntries(entries);
        return template;
    }
    
    private VoucherTemplate.TemplateEntry createEntry(String accountCode, String accountName,
                                                       String direction, String amountExpr, String summaryTemplate) {
        VoucherTemplate.TemplateEntry entry = new VoucherTemplate.TemplateEntry();
        entry.setAccountCode(accountCode);
        entry.setAccountName(accountName);
        entry.setDirection(direction);
        entry.setAmountExpr(amountExpr);
        entry.setSummaryTemplate(summaryTemplate);
        return entry;
    }
    
    /**
     * 根据关键词匹配模板
     */
    public Optional<VoucherTemplate> matchTemplate(String description) {
        String lowerDesc = description.toLowerCase();
        
        // 计算每个模板的匹配分数
        VoucherTemplate bestMatch = null;
        int bestScore = 0;
        
        for (VoucherTemplate template : templates) {
            int score = 0;
            for (String keyword : template.getKeywords()) {
                if (lowerDesc.contains(keyword.toLowerCase())) {
                    score++;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                bestMatch = template;
            }
        }
        
        return Optional.ofNullable(bestMatch);
    }
    
    /**
     * 获取所有模板
     */
    public List<VoucherTemplate> getAllTemplates() {
        return new ArrayList<>(templates);
    }
    
    /**
     * 根据ID获取模板
     */
    public Optional<VoucherTemplate> getById(String id) {
        return Optional.ofNullable(templateMap.get(id));
    }
}
