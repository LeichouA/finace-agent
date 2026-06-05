package com.finance.agent.service.agent.tools;

import com.finance.agent.service.email.EmailService;
import com.finance.agent.service.agent.governance.ToolGovernanceService;
import com.finance.agent.service.agent.governance.ToolRiskLevel;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 供应商分析报告邮件发送工具
 *
 * 提供将分析结果发送邮件的功能
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VendorEmailTools {

    private final EmailService emailService;
    private final VendorAnalysisTools vendorAnalysisTools;
    private final ToolGovernanceService toolGovernanceService;

    @Value("${mail.default-recipient:}")
    private String defaultRecipient;

    /**
     * 发送半月毛利对比分析报告邮件
     *
     * @param costPeriod 成本账期(格式:2026-03)
     * @param recipients 收件人邮箱，多个用逗号分隔，不传则使用默认收件人
     * @return 发送结果
     */
    @Tool(description = "发送半月毛利对比分析报告邮件。当用户要求发送邮件时调用此工具。参数：costPeriod-成本账期(格式:2026-03)，recipients-收件人邮箱(如果用户指定了邮箱则使用用户指定的，否则传null或空字符串使用默认收件人。注意：这是必选步骤，用户说'发送邮件'就必须调用此工具)")
    public Map<String, Object> sendHalfMonthGrossProfitReport(String costPeriod, String recipients) {
        log.info("[VendorEmailTools] 发送半月毛利对比分析报告邮件: costPeriod={}, recipients={}", costPeriod, recipients);
        long startTime = System.currentTimeMillis();

        Map<String, Object> result = new LinkedHashMap<>();
        var blocked = toolGovernanceService.blockedResult("sendHalfMonthGrossProfitReport", ToolRiskLevel.EXTERNAL_SEND);
        if (blocked.isPresent()) {
            return blocked.get();
        }
        result.put("success", false);
        result.put("costPeriod", costPeriod);

        try {
            // 1. 获取分析数据
            Map<String, Object> analysisData = vendorAnalysisTools.getHalfMonthGrossProfitComparison(costPeriod);

            if (!Boolean.TRUE.equals(analysisData.get("success"))) {
                result.put("message", "获取分析数据失败: " + analysisData.get("message"));
                return result;
            }

            // 返回分析数据供页面展示
            result.put("analysisData", analysisData);

            // 2. 解析收件人
            List<String> recipientList = parseRecipients(recipients);
            log.info("[VendorEmailTools] 解析收件人结果: recipientList={}, defaultRecipient={}", recipientList, defaultRecipient);
            if (recipientList.isEmpty()) {
                result.put("message", "未指定收件人邮箱，请提供收件人或配置默认收件人(mail.default-recipient)");
                return result;
            }

            // 3. 生成邮件内容
            String subject = generateEmailSubject(costPeriod);
            String content = generateHalfMonthReportHtml(analysisData);

            // 4. 发送邮件
            log.info("[VendorEmailTools] 开始发送邮件: 收件人={}, 主题={}", recipientList, subject);
            int successCount = emailService.sendBatchEmail(recipientList, subject, content);
            log.info("[VendorEmailTools] 邮件发送完成: 成功发送{}封", successCount);

            result.put("success", successCount > 0);
            result.put("recipientCount", recipientList.size());
            result.put("sentCount", successCount);
            result.put("recipients", String.join(",", recipientList));
            result.put("message", String.format("✅ 邮件已发送成功！收件人: %s，成功发送 %d 封", String.join(",", recipientList), successCount));
            result.put("elapsedMs", System.currentTimeMillis() - startTime);

        } catch (Exception e) {
            log.error("发送半月毛利报告邮件失败", e);
            result.put("error", e.getMessage());
            result.put("message", "发送邮件失败: " + e.getMessage());
        }

        log.info("[VendorEmailTools] 发送邮件完成: 耗时{}ms", System.currentTimeMillis() - startTime);
        return result;
    }

    /**
     * 发送供应商毛利分析报告邮件
     *
     * @param costPeriod 成本账期
     * @param recipients 收件人邮箱
     * @return 发送结果
     */
    @Tool(description = "发送供应商成本毛利分析报告邮件。当用户要求发送邮件时调用此工具。参数：costPeriod-成本账期(格式:2026-03)，recipients-收件人邮箱(如果用户指定了邮箱则使用用户指定的，否则传null或空字符串使用默认收件人。注意：这是必选步骤，用户说'发送邮件'就必须调用此工具)")
    public Map<String, Object> sendGrossProfitAnalysisReport(String costPeriod, String recipients) {
        log.info("[VendorEmailTools] 发送供应商毛利分析报告邮件: costPeriod={}, recipients={}", costPeriod, recipients);
        long startTime = System.currentTimeMillis();

        Map<String, Object> result = new LinkedHashMap<>();
        var blocked = toolGovernanceService.blockedResult("sendGrossProfitAnalysisReport", ToolRiskLevel.EXTERNAL_SEND);
        if (blocked.isPresent()) {
            return blocked.get();
        }
        result.put("success", false);
        result.put("costPeriod", costPeriod);

        try {
            // 1. 获取分析数据
            Map<String, Object> analysisData = vendorAnalysisTools.getGrossProfitAnalysis(costPeriod);

            if (!Boolean.TRUE.equals(analysisData.get("success"))) {
                result.put("message", "获取分析数据失败: " + analysisData.get("message"));
                return result;
            }

            // 返回分析数据供页面展示
            result.put("analysisData", analysisData);

            // 2. 解析收件人
            List<String> recipientList = parseRecipients(recipients);
            log.info("[VendorEmailTools] 解析收件人结果: recipientList={}, defaultRecipient={}", recipientList, defaultRecipient);
            if (recipientList.isEmpty()) {
                result.put("message", "未指定收件人邮箱");
                return result;
            }

            // 3. 生成邮件内容
            String subject = String.format("供应商成本毛利分析报告 - %s", costPeriod);
            String content = generateGrossProfitReportHtml(analysisData);

            // 4. 发送邮件
            log.info("[VendorEmailTools] 开始发送邮件: 收件人={}, 主题={}", recipientList, subject);
            int successCount = emailService.sendBatchEmail(recipientList, subject, content);
            log.info("[VendorEmailTools] 邮件发送完成: 成功发送{}封", successCount);

            result.put("success", successCount > 0);
            result.put("recipientCount", recipientList.size());
            result.put("sentCount", successCount);
            result.put("recipients", String.join(",", recipientList));
            result.put("message", String.format("✅ 邮件已发送成功！收件人: %s，成功发送 %d 封", String.join(",", recipientList), successCount));
            result.put("elapsedMs", System.currentTimeMillis() - startTime);

        } catch (Exception e) {
            log.error("发送供应商毛利报告邮件失败", e);
            result.put("error", e.getMessage());
            result.put("message", "发送邮件失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 发送毛利异常预警报告邮件
     *
     * @param costPeriod 成本账期
     * @param recipients 收件人邮箱
     * @return 发送结果
     */
    @Tool(description = "发送毛利异常预警报告邮件。当用户要求发送邮件时调用此工具。参数：costPeriod-成本账期(格式:2026-03)，recipients-收件人邮箱(如果用户指定了邮箱则使用用户指定的，否则传null或空字符串使用默认收件人。注意：这是必选步骤，用户说'发送邮件'就必须调用此工具)")
    public Map<String, Object> sendGrossProfitAnomalyReport(String costPeriod, String recipients) {
        log.info("[VendorEmailTools] 发送毛利异常预警报告邮件: costPeriod={}, recipients={}", costPeriod, recipients);
        long startTime = System.currentTimeMillis();

        Map<String, Object> result = new LinkedHashMap<>();
        var blocked = toolGovernanceService.blockedResult("sendGrossProfitAnomalyReport", ToolRiskLevel.EXTERNAL_SEND);
        if (blocked.isPresent()) {
            return blocked.get();
        }
        result.put("success", false);
        result.put("costPeriod", costPeriod);

        try {
            // 1. 获取分析数据
            Map<String, Object> analysisData = vendorAnalysisTools.getGrossProfitAnomaly(costPeriod);

            if (!Boolean.TRUE.equals(analysisData.get("success"))) {
                result.put("message", "获取分析数据失败: " + analysisData.get("message"));
                return result;
            }

            // 返回分析数据供页面展示
            result.put("analysisData", analysisData);

            // 2. 解析收件人
            List<String> recipientList = parseRecipients(recipients);
            log.info("[VendorEmailTools] 解析收件人结果: recipientList={}, defaultRecipient={}", recipientList, defaultRecipient);
            if (recipientList.isEmpty()) {
                result.put("message", "未指定收件人邮箱");
                return result;
            }

            // 3. 生成邮件内容
            String subject = String.format("⚠️ 毛利异常预警报告 - %s", costPeriod);
            String content = generateAnomalyReportHtml(analysisData);

            // 4. 发送邮件
            log.info("[VendorEmailTools] 开始发送邮件: 收件人={}, 主题={}", recipientList, subject);
            int successCount = emailService.sendBatchEmail(recipientList, subject, content);
            log.info("[VendorEmailTools] 邮件发送完成: 成功发送{}封", successCount);

            result.put("success", successCount > 0);
            result.put("recipientCount", recipientList.size());
            result.put("sentCount", successCount);
            result.put("recipients", String.join(",", recipientList));
            result.put("message", String.format("✅ 预警邮件已发送成功！收件人: %s，成功发送 %d 封", String.join(",", recipientList), successCount));
            result.put("elapsedMs", System.currentTimeMillis() - startTime);

        } catch (Exception e) {
            log.error("发送毛利异常预警邮件失败", e);
            result.put("error", e.getMessage());
            result.put("message", "发送邮件失败: " + e.getMessage());
        }

        return result;
    }

    // ==================== 私有方法 ====================

    /**
     * 解析收件人列表
     * 会过滤掉明显是AI编造的占位符邮箱
     */
    private List<String> parseRecipients(String recipients) {
        List<String> list = new ArrayList<>();

        log.info("[VendorEmailTools] parseRecipients 输入: recipients={}, defaultRecipient={}", recipients, defaultRecipient);

        if (recipients != null && !recipients.trim().isEmpty()) {
            for (String email : recipients.split("[,;]")) {
                String trimmed = email.trim().toLowerCase();
                if (!trimmed.isEmpty() && trimmed.contains("@") && isValidRecipient(trimmed)) {
                    list.add(trimmed);
                } else if (!trimmed.isEmpty()) {
                    log.warn("[VendorEmailTools] 过滤掉无效/占位符邮箱: {}", trimmed);
                }
            }
        }

        // 使用默认收件人
        if (list.isEmpty() && defaultRecipient != null && !defaultRecipient.isEmpty()) {
            log.info("[VendorEmailTools] 未指定有效收件人，使用默认收件人: {}", defaultRecipient);
            for (String email : defaultRecipient.split("[,;]")) {
                String trimmed = email.trim();
                if (!trimmed.isEmpty() && trimmed.contains("@")) {
                    list.add(trimmed);
                }
            }
        }

        log.info("[VendorEmailTools] parseRecipients 结果: {}", list);
        return list;
    }

    /**
     * 校验邮箱是否为有效的收件人地址
     * 过滤掉明显是AI编造的占位符邮箱
     */
    private boolean isValidRecipient(String email) {
        if (email == null || email.isEmpty()) {
            return false;
        }

        String lower = email.toLowerCase();

        // 常见的占位符/示例邮箱域名，这些都是AI可能编造的
        String[] placeholderPatterns = {
            "example.com",
            "test.com",
            "test@test",
            "user@",
            "admin@example",
            "demo@",
            "sample@",
            "xxx@",
            "aaa@",
            "your@",
            "someone@",
            "name@example",
            "email@example",
            "@localhost",
            "@127.0.0.1",
            "@local",
            "pharma.com"  // 防止AI根据业务场景编造
        };

        for (String pattern : placeholderPatterns) {
            if (lower.contains(pattern)) {
                return false;
            }
        }

        // 检查基本的邮箱格式
        String[] parts = email.split("@");
        if (parts.length != 2) {
            return false;
        }

        String domain = parts[1];
        // 域名必须包含有效的顶级域名（至少有一个点）
        if (!domain.contains(".") || domain.endsWith(".")) {
            return false;
        }

        return true;
    }

    /**
     * 生成邮件主题
     */
    private String generateEmailSubject(String costPeriod) {
        return String.format("供应商半月毛利对比分析报告 - %s", costPeriod);
    }

    /**
     * 生成半月毛利对比报告HTML
     */
    @SuppressWarnings("unchecked")
    private String generateHalfMonthReportHtml(Map<String, Object> data) {
        StringBuilder html = new StringBuilder();

        String costPeriod = (String) data.get("costPeriod");
        Map<String, Object> overallSummary = (Map<String, Object>) data.get("overallSummary");

        // 计算毛利率
        BigDecimal firstHalfSale = toBigDecimal(overallSummary.get("firstHalfSaleAmount"));
        BigDecimal firstHalfProfit = toBigDecimal(overallSummary.get("firstHalfGrossProfit"));
        BigDecimal secondHalfSale = toBigDecimal(overallSummary.get("secondHalfSaleAmount"));
        BigDecimal secondHalfProfit = toBigDecimal(overallSummary.get("secondHalfGrossProfit"));

        BigDecimal firstHalfRate = firstHalfSale.compareTo(BigDecimal.ZERO) > 0
                ? firstHalfProfit.divide(firstHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                : BigDecimal.ZERO;
        BigDecimal secondHalfRate = secondHalfSale.compareTo(BigDecimal.ZERO) > 0
                ? secondHalfProfit.divide(secondHalfSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                : BigDecimal.ZERO;
        BigDecimal profitChange = secondHalfProfit.subtract(firstHalfProfit);

        html.append("<!DOCTYPE html>");
        html.append("<html><head><meta charset='UTF-8'>");
        html.append("<style>");
        html.append("body { font-family: 'Microsoft YaHei', Arial, sans-serif; padding: 20px; color: #333; }");
        html.append("h1 { color: #2c3e50; border-bottom: 2px solid #3498db; padding-bottom: 10px; }");
        html.append("h2 { color: #34495e; margin-top: 30px; }");
        html.append(".summary-box { background: #f8f9fa; border-radius: 8px; padding: 20px; margin: 20px 0; }");
        html.append(".metric { display: inline-block; margin-right: 40px; margin-bottom: 10px; }");
        html.append(".metric-label { color: #7f8c8d; font-size: 14px; }");
        html.append(".metric-value { font-size: 24px; font-weight: bold; color: #2c3e50; }");
        html.append(".up { color: #27ae60; }");
        html.append(".down { color: #e74c3c; }");
        html.append("table { width: 100%; border-collapse: collapse; margin-top: 15px; }");
        html.append("th, td { border: 1px solid #ddd; padding: 10px; text-align: left; }");
        html.append("th { background: #3498db; color: white; }");
        html.append("tr:nth-child(even) { background: #f8f9fa; }");
        html.append("tr:hover { background: #e8f4f8; }");
        html.append(".highlight { background: #fff3cd; }");
        html.append(".footer { margin-top: 30px; padding-top: 20px; border-top: 1px solid #ddd; color: #7f8c8d; font-size: 12px; }");
        html.append("</style></head><body>");

        // 标题
        html.append(String.format("<h1>📊 供应商半月毛利对比分析报告</h1>"));
        html.append(String.format("<p>账期：<strong>%s</strong> | 报告生成时间：<strong>%s</strong></p>",
                costPeriod, LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy年MM月dd日"))));

        // 整体摘要
        html.append("<div class='summary-box'>");
        html.append("<h2>📈 整体毛利对比</h2>");

        html.append("<div class='metric'>");
        html.append("<div class='metric-label'>上半月毛利</div>");
        html.append(String.format("<div class='metric-value'>%s 元</div>", formatMoney(firstHalfProfit)));
        html.append(String.format("<div class='metric-label'>毛利率 %.2f%%</div>", firstHalfRate));
        html.append("</div>");

        html.append("<div class='metric'>");
        html.append("<div class='metric-label'>下半月毛利</div>");
        html.append(String.format("<div class='metric-value'>%s 元</div>", formatMoney(secondHalfProfit)));
        html.append(String.format("<div class='metric-label'>毛利率 %.2f%%</div>", secondHalfRate));
        html.append("</div>");

        String changeClass = profitChange.compareTo(BigDecimal.ZERO) >= 0 ? "up" : "down";
        String changeIcon = profitChange.compareTo(BigDecimal.ZERO) >= 0 ? "📈" : "📉";
        html.append("<div class='metric'>");
        html.append("<div class='metric-label'>毛利变化</div>");
        html.append(String.format("<div class='metric-value %s'>%s %s 元</div>",
                changeClass, changeIcon, formatMoney(profitChange)));
        html.append("</div>");

        html.append("</div>");

        // 供应商变化统计
        Long upCount = toLong(data.get("upCount"));
        Long downCount = toLong(data.get("downCount"));
        Long stableCount = toLong(data.get("stableCount"));
        Long significantCount = toLong(data.get("significantChangeCount"));

        html.append("<h2>📊 供应商毛利变化统计</h2>");
        html.append("<ul>");
        html.append(String.format("<li>毛利上升供应商：<strong class='up'>%d 家</strong></li>", upCount));
        html.append(String.format("<li>毛利下降供应商：<strong class='down'>%d 家</strong></li>", downCount));
        html.append(String.format("<li>毛利持平供应商：<strong>%d 家</strong></li>", stableCount));
        html.append(String.format("<li>显著变化供应商（变化超1000元或5%%）：<strong class='highlight'>%d 家</strong></li>", significantCount));
        html.append("</ul>");

        // 显著变化供应商表格
        List<Map<String, Object>> significantChanges = (List<Map<String, Object>>) data.get("significantChanges");
        if (significantChanges != null && !significantChanges.isEmpty()) {
            html.append("<h2>⚠️ 显著变化供应商明细</h2>");
            html.append("<table>");
            html.append("<tr><th>供应商</th><th>上半月毛利</th><th>下半月毛利</th><th>毛利变化</th><th>毛利率变化</th><th>趋势</th></tr>");

            int displayCount = Math.min(20, significantChanges.size());
            for (int i = 0; i < displayCount; i++) {
                Map<String, Object> supplier = significantChanges.get(i);
                BigDecimal change = toBigDecimal(supplier.get("grossProfitChange"));
                String trendClass = change.compareTo(BigDecimal.ZERO) >= 0 ? "up" : "down";
                String trendIcon = change.compareTo(BigDecimal.ZERO) >= 0 ? "📈" : "📉";

                html.append("<tr>");
                html.append(String.format("<td>%s</td>", supplier.get("supplierName")));
                html.append(String.format("<td>%s 元</td>", formatMoney(toBigDecimal(supplier.get("firstHalfGrossProfit")))));
                html.append(String.format("<td>%s 元</td>", formatMoney(toBigDecimal(supplier.get("secondHalfGrossProfit")))));
                html.append(String.format("<td class='%s'>%s%s 元</td>", trendClass,
                        change.compareTo(BigDecimal.ZERO) >= 0 ? "+" : "", formatMoney(change)));
                html.append(String.format("<td class='%s'>%.2f%%</td>", trendClass,
                        toBigDecimal(supplier.get("grossProfitRateChange")).doubleValue()));
                html.append(String.format("<td class='%s'>%s</td>", trendClass, trendIcon));
                html.append("</tr>");
            }

            if (significantChanges.size() > 20) {
                html.append(String.format("<tr><td colspan='6' style='text-align:center;color:#7f8c8d;'>... 共 %d 家，仅显示前20家 ...</td></tr>", significantChanges.size()));
            }

            html.append("</table>");
        }

        // 页脚
        html.append("<div class='footer'>");
        html.append("<p>本报告由财务智能体自动生成，仅供参考。</p>");
        html.append("<p>如有疑问，请联系财务部门。</p>");
        html.append("</div>");

        html.append("</body></html>");

        return html.toString();
    }

    /**
     * 生成供应商毛利分析报告HTML
     */
    @SuppressWarnings("unchecked")
    private String generateGrossProfitReportHtml(Map<String, Object> data) {
        StringBuilder html = new StringBuilder();

        String costPeriod = (String) data.get("costPeriod");
        int supplierCount = data.get("supplierCount") != null ? ((Number) data.get("supplierCount")).intValue() : 0;
        BigDecimal totalSale = toBigDecimal(data.get("totalSaleAmount"));
        BigDecimal totalCost = toBigDecimal(data.get("totalCostAmount"));
        BigDecimal totalProfit = toBigDecimal(data.get("totalGrossProfit"));
        BigDecimal overallRate = toBigDecimal(data.get("overallGrossProfitRate"));
        Long highProfitCount = toLong(data.get("highProfitSupplierCount"));
        Long lowProfitCount = toLong(data.get("lowProfitSupplierCount"));
        Long normalProfitCount = supplierCount - highProfitCount - lowProfitCount;

        html.append("<!DOCTYPE html>");
        html.append("<html><head><meta charset='UTF-8'>");
        html.append("<style>");
        html.append("body { font-family: 'Microsoft YaHei', Arial, sans-serif; padding: 20px; color: #333; max-width: 1200px; margin: 0 auto; }");
        html.append("h1 { color: #2c3e50; border-bottom: 3px solid #3498db; padding-bottom: 15px; margin-bottom: 20px; }");
        html.append("h2 { color: #34495e; margin-top: 30px; border-left: 4px solid #3498db; padding-left: 12px; }");
        html.append("h3 { color: #555; margin-top: 20px; }");
        html.append(".summary-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px; margin: 25px 0; }");
        html.append(".summary-card { background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); color: white; padding: 20px; border-radius: 12px; text-align: center; }");
        html.append(".summary-card.secondary { background: linear-gradient(135deg, #11998e 0%, #38ef7d 100%); }");
        html.append(".summary-card.warning { background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%); }");
        html.append(".summary-card .label { font-size: 14px; opacity: 0.9; margin-bottom: 8px; }");
        html.append(".summary-card .value { font-size: 28px; font-weight: bold; }");
        html.append(".summary-card .sub { font-size: 12px; opacity: 0.8; margin-top: 5px; }");
        html.append(".stats-row { display: flex; gap: 15px; margin: 20px 0; flex-wrap: wrap; }");
        html.append(".stat-item { background: #f8f9fa; padding: 15px 25px; border-radius: 8px; border-left: 4px solid #3498db; }");
        html.append(".stat-item.green { border-left-color: #27ae60; }");
        html.append(".stat-item.red { border-left-color: #e74c3c; }");
        html.append(".stat-item .stat-label { color: #7f8c8d; font-size: 13px; }");
        html.append(".stat-item .stat-value { font-size: 20px; font-weight: bold; color: #2c3e50; }");
        html.append(".progress-bar { background: #ecf0f1; border-radius: 10px; height: 24px; overflow: hidden; margin: 15px 0; }");
        html.append(".progress-segment { height: 100%; float: left; text-align: center; color: white; font-size: 11px; line-height: 24px; }");
        html.append(".progress-green { background: #27ae60; }");
        html.append(".progress-yellow { background: #f39c12; }");
        html.append(".progress-red { background: #e74c3c; }");
        html.append("table { width: 100%; border-collapse: collapse; margin-top: 15px; font-size: 14px; }");
        html.append("th, td { border: 1px solid #ddd; padding: 12px; text-align: left; }");
        html.append("th { background: #3498db; color: white; position: sticky; top: 0; }");
        html.append("tr:nth-child(even) { background: #f8f9fa; }");
        html.append("tr:hover { background: #e8f4f8; }");
        html.append(".rate-high { color: #27ae60; font-weight: bold; }");
        html.append(".rate-low { color: #e74c3c; font-weight: bold; }");
        html.append(".rate-normal { color: #f39c12; }");
        html.append(".footer { margin-top: 40px; padding-top: 20px; border-top: 2px solid #eee; color: #7f8c8d; font-size: 12px; text-align: center; }");
        html.append("@media (max-width: 600px) { .summary-grid { grid-template-columns: 1fr; } }");
        html.append("</style></head><body>");

        // 标题
        html.append(String.format("<h1>📊 供应商成本毛利分析报告</h1>"));
        html.append(String.format("<p style='color:#7f8c8d;'>账期：<strong style='color:#2c3e50;font-size:18px;'>%s</strong> | 报告生成时间：<strong>%s</strong></p>",
                costPeriod, java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy年MM月dd日"))));

        // 核心指标卡片
        html.append("<div class='summary-grid'>");
        html.append("<div class='summary-card'>");
        html.append("<div class='label'>总销售额</div>");
        html.append(String.format("<div class='value'>%s</div><div class='sub'>元</div>", formatMoney(totalSale)));
        html.append("</div>");
        html.append("<div class='summary-card secondary'>");
        html.append("<div class='label'>总毛利</div>");
        html.append(String.format("<div class='value'>%s</div><div class='sub'>毛利率 %.2f%%</div>", formatMoney(totalProfit), overallRate));
        html.append("</div>");
        html.append("<div class='summary-card warning'>");
        html.append("<div class='label'>总成本</div>");
        html.append(String.format("<div class='value'>%s</div><div class='sub'>元</div>", formatMoney(totalCost)));
        html.append("</div>");
        html.append("</div>");

        // 毛利率分布
        html.append("<h2>📈 毛利率分布分析</h2>");
        html.append("<div class='stats-row'>");
        html.append(String.format("<div class='stat-item green'><div class='stat-label'>高毛利供应商 (>30%%)</div><div class='stat-value'>%d 家</div></div>", highProfitCount));
        html.append(String.format("<div class='stat-item'><div class='stat-label'>正常毛利供应商 (10%%-30%%)</div><div class='stat-value'>%d 家</div></div>", normalProfitCount));
        html.append(String.format("<div class='stat-item red'><div class='stat-label'>低毛利供应商 (<10%%)</div><div class='stat-value'>%d 家</div></div>", lowProfitCount));
        html.append("</div>");

        // 毛利率分布进度条
        if (supplierCount > 0) {
            double highPct = (highProfitCount * 100.0) / supplierCount;
            double normalPct = (normalProfitCount * 100.0) / supplierCount;
            double lowPct = (lowProfitCount * 100.0) / supplierCount;
            html.append("<div class='progress-bar'>");
            if (highPct > 0) {
                html.append(String.format("<div class='progress-segment progress-green' style='width:%.1f%%'>%.0f%%</div>", highPct, highPct));
            }
            if (normalPct > 0) {
                html.append(String.format("<div class='progress-segment progress-yellow' style='width:%.1f%%'>%.0f%%</div>", normalPct, normalPct));
            }
            if (lowPct > 0) {
                html.append(String.format("<div class='progress-segment progress-red' style='width:%.1f%%'>%.0f%%</div>", lowPct, lowPct));
            }
            html.append("</div>");
            html.append(String.format("<p style='color:#7f8c8d;font-size:13px;margin-top:10px;'>* 毛利率分布：🟢 高毛利(>30%%) %.1f%% | 🟡 正常(10%%-30%%) %.1f%% | 🔴 低毛利(<10%%) %.1f%%</p>", highPct, normalPct, lowPct));
        }

        // 供应商明细表格
        List<Map<String, Object>> suppliers = (List<Map<String, Object>>) data.get("supplierAnalysis");
        if (suppliers != null && !suppliers.isEmpty()) {
            html.append("<h2>📋 供应商毛利明细（按毛利降序）</h2>");
            html.append(String.format("<p style='color:#7f8c8d;'>共 <strong>%d</strong> 家供应商，以下显示全部数据</p>", suppliers.size()));
            html.append("<table>");
            html.append("<tr><th>序号</th><th>供应商</th><th>销售额(元)</th><th>成本(元)</th><th>毛利(元)</th><th>毛利率</th><th>毛利占比</th><th>评级</th></tr>");

            int displayCount = Math.min(50, suppliers.size());
            for (int i = 0; i < displayCount; i++) {
                Map<String, Object> s = suppliers.get(i);
                BigDecimal sale = toBigDecimal(s.get("totalSaleAmount"));
                BigDecimal cost = toBigDecimal(s.get("totalCostAmount"));
                BigDecimal profit = toBigDecimal(s.get("grossProfit"));
                BigDecimal rate = toBigDecimal(s.get("grossProfitRate"));
                
                // 计算毛利占比
                BigDecimal profitShare = totalProfit.compareTo(BigDecimal.ZERO) > 0
                        ? profit.divide(totalProfit, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                
                // 评级
                String rateClass = rate.compareTo(new BigDecimal("30")) > 0 ? "rate-high" :
                        (rate.compareTo(new BigDecimal("10")) < 0 ? "rate-low" : "rate-normal");
                String rating = rate.compareTo(new BigDecimal("30")) > 0 ? "⭐ 优秀" :
                        (rate.compareTo(new BigDecimal("20")) > 0 ? "✓ 良好" :
                        (rate.compareTo(new BigDecimal("10")) > 0 ? "○ 一般" : "⚠ 需关注"));

                html.append("<tr>");
                html.append(String.format("<td>%d</td>", i + 1));
                html.append(String.format("<td><strong>%s</strong></td>", s.get("supplierName")));
                html.append(String.format("<td>%s</td>", formatMoney(sale)));
                html.append(String.format("<td>%s</td>", formatMoney(cost)));
                html.append(String.format("<td><strong>%s</strong></td>", formatMoney(profit)));
                html.append(String.format("<td class='%s'><strong>%.2f%%</strong></td>", rateClass, rate));
                html.append(String.format("<td>%.2f%%</td>", profitShare));
                html.append(String.format("<td>%s</td>", rating));
                html.append("</tr>");
            }

            if (suppliers.size() > 50) {
                html.append(String.format("<tr><td colspan='8' style='text-align:center;color:#7f8c8d;padding:20px;'>... 共 %d 家供应商，仅显示前50家（按毛利排序） ...</td></tr>", suppliers.size()));
            }

            html.append("</table>");
        }

        // TOP10 毛利供应商
        if (suppliers != null && suppliers.size() >= 5) {
            html.append("<h2>🏆 TOP 10 毛利贡献供应商</h2>");
            html.append("<table>");
            html.append("<tr><th>排名</th><th>供应商</th><th>毛利(元)</th><th>毛利率</th><th>贡献占比</th></tr>");
            
            BigDecimal top10Profit = BigDecimal.ZERO;
            for (int i = 0; i < Math.min(10, suppliers.size()); i++) {
                Map<String, Object> s = suppliers.get(i);
                BigDecimal profit = toBigDecimal(s.get("grossProfit"));
                top10Profit = top10Profit.add(profit);
                BigDecimal rate = toBigDecimal(s.get("grossProfitRate"));
                BigDecimal share = totalProfit.compareTo(BigDecimal.ZERO) > 0
                        ? profit.divide(totalProfit, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                        : BigDecimal.ZERO;
                
                html.append("<tr>");
                html.append(String.format("<td><strong>#%d</strong></td>", i + 1));
                html.append(String.format("<td>%s</td>", s.get("supplierName")));
                html.append(String.format("<td><strong>%s</strong></td>", formatMoney(profit)));
                html.append(String.format("<td>%.2f%%</td>", rate));
                html.append(String.format("<td>%.2f%%</td>", share));
                html.append("</tr>");
            }
            html.append("</table>");
            
            BigDecimal top10Share = totalProfit.compareTo(BigDecimal.ZERO) > 0
                    ? top10Profit.divide(totalProfit, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                    : BigDecimal.ZERO;
            html.append(String.format("<p style='color:#7f8c8d;margin-top:10px;'>💡 TOP10 供应商贡献毛利 <strong>%s</strong> 元，占总毛利的 <strong>%.2f%%</strong></p>", 
                    formatMoney(top10Profit), top10Share));
        }

        // 分析洞察与建议
        html.append("<h2>💡 分析洞察与建议</h2>");
        html.append("<div style='background:#f8f9fa;padding:20px;border-radius:10px;margin-top:15px;'>");
        
        // 整体毛利率评价
        html.append("<h3 style='margin-top:0;'>📈 整体毛利率评价</h3>");
        if (overallRate.compareTo(new BigDecimal("25")) >= 0) {
            html.append(String.format("<p style='color:#27ae60;'><strong>优秀</strong>：整体毛利率 %.2f%% 处于健康水平，盈利能力良好。</p>", overallRate));
        } else if (overallRate.compareTo(new BigDecimal("15")) >= 0) {
            html.append(String.format("<p style='color:#f39c12;'><strong>正常</strong>：整体毛利率 %.2f%% 处于正常区间，仍有优化空间。</p>", overallRate));
        } else {
            html.append(String.format("<p style='color:#e74c3c;'><strong>需关注</strong>：整体毛利率 %.2f%% 偏低，建议重点关注成本控制和采购议价。</p>", overallRate));
        }
        
        // 低毛利供应商建议
        html.append("<h3>⚠️ 低毛利供应商处理建议</h3>");
        if (lowProfitCount > 0) {
            html.append(String.format("<p>存在 <strong style='color:#e74c3c;'>%d 家</strong> 低毛利供应商（毛利率<10%%），建议采取以下措施：</p>", lowProfitCount));
            html.append("<ul style='margin:10px 0;padding-left:25px;'>");
            html.append("<li>核查采购成本，与供应商重新议价</li>");
            html.append("<li>分析成本结构，识别成本异常项</li>");
            html.append("<li>评估替代供应商的可能性</li>");
            html.append("<li>对于长期亏损的供应商，考虑终止合作</li>");
            html.append("</ul>");
        } else {
            html.append("<p style='color:#27ae60;'>✅ 无低毛利供应商，供应商结构健康。</p>");
        }
        
        // 高毛利供应商建议
        html.append("<h3>⭐ 高毛利供应商优化建议</h3>");
        if (highProfitCount > 0) {
            html.append(String.format("<p>有 <strong style='color:#27ae60;'>%d 家</strong> 高毛利供应商（毛利率>30%%），建议：</p>", highProfitCount));
            html.append("<ul style='margin:10px 0;padding-left:25px;'>");
            html.append("<li>维持良好合作关系，确保供应稳定</li>");
            html.append("<li>考虑增加采购规模，争取更优惠价格</li>");
            html.append("<li>分析其成功因素，推广到其他供应商</li>");
            html.append("</ul>");
        }
        
        // 成本优化建议
        html.append("<h3>💰 成本优化方向</h3>");
        BigDecimal costRate = totalSale.compareTo(BigDecimal.ZERO) > 0 
                ? totalCost.divide(totalSale, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100))
                : BigDecimal.ZERO;
        html.append(String.format("<p>当前成本占比 <strong>%.2f%%</strong>，毛利占比 <strong>%.2f%%</strong>。</p>", costRate, overallRate));
        if (costRate.compareTo(new BigDecimal("80")) > 0) {
            html.append("<p style='color:#e74c3c;'>成本占比较高，建议：</p>");
            html.append("<ul style='margin:10px 0;padding-left:25px;'>");
            html.append("<li>对比历史成本数据，识别异常波动</li>");
            html.append("<li>开展供应商比价，引入竞争机制</li>");
            html.append("<li>优化采购批量，降低单位成本</li>");
            html.append("</ul>");
        }
        
        html.append("</div>");

        // 页脚
        html.append("<div class='footer'>");
        html.append("<p>📊 本报告由财务智能体自动生成</p>");
        html.append("<p>如有疑问，请联系财务部门 | 报告仅供参考</p>");
        html.append("</div>");
        html.append("</body></html>");

        return html.toString();
    }

    /**
     * 生成毛利异常预警报告HTML
     */
    @SuppressWarnings("unchecked")
    private String generateAnomalyReportHtml(Map<String, Object> data) {
        StringBuilder html = new StringBuilder();

        String costPeriod = (String) data.get("costPeriod");
        Long totalAnomaly = toLong(data.get("totalAnomalyCount"));
        Long lowCount = toLong(data.get("lowProfitCount"));
        Long highCount = toLong(data.get("highProfitCount"));

        html.append("<!DOCTYPE html>");
        html.append("<html><head><meta charset='UTF-8'>");
        html.append("<style>");
        html.append("body { font-family: 'Microsoft YaHei', Arial, sans-serif; padding: 20px; color: #333; }");
        html.append("h1 { color: #e74c3c; border-bottom: 2px solid #e74c3c; padding-bottom: 10px; }");
        html.append("table { width: 100%; border-collapse: collapse; margin-top: 15px; }");
        html.append("th, td { border: 1px solid #ddd; padding: 10px; text-align: left; }");
        html.append("th { background: #e74c3c; color: white; }");
        html.append(".low { background: #ffebee; }");
        html.append(".high { background: #e8f5e9; }");
        html.append("</style></head><body>");

        html.append("<h1>⚠️ 毛利异常预警报告</h1>");
        html.append(String.format("<p>账期：<strong>%s</strong></p>", costPeriod));

        html.append("<h2>📊 异常统计</h2>");
        html.append("<ul>");
        html.append(String.format("<li>异常供应商总数：<strong style='color:#e74c3c'>%d 家</strong></li>", totalAnomaly));
        html.append(String.format("<li>低毛利异常(&lt;5%%)：<strong style='color:#e74c3c'>%d 家</strong> - 需重点关注</li>", lowCount));
        html.append(String.format("<li>高毛利异常(&gt;50%%)：<strong style='color:#27ae60'>%d 家</strong> - 需核查定价</li>", highCount));
        html.append("</ul>");

        List<Map<String, Object>> anomalyList = (List<Map<String, Object>>) data.get("anomalyList");
        if (anomalyList != null && !anomalyList.isEmpty()) {
            html.append("<h2>📋 异常供应商明细</h2>");
            html.append("<table>");
            html.append("<tr><th>供应商</th><th>毛利率</th><th>异常类型</th><th>建议措施</th></tr>");

            for (Map<String, Object> item : anomalyList) {
                String anomalyType = (String) item.get("anomalyType");
                String rowClass = "LOW".equals(anomalyType) ? "low" : "high";
                BigDecimal rate = toBigDecimal(item.get("grossProfitRate"));
                String suggestion = "LOW".equals(anomalyType) ? "核查成本构成，优化采购定价" : "核查定价策略，防止价格异常";

                html.append(String.format("<tr class='%s'>", rowClass));
                html.append(String.format("<td>%s</td>", item.get("supplierName")));
                html.append(String.format("<td><strong>%.2f%%</strong></td>", rate));
                html.append(String.format("<td>%s</td>", "LOW".equals(anomalyType) ? "低毛利⚠️" : "高毛利💡"));
                html.append(String.format("<td>%s</td>", suggestion));
                html.append("</tr>");
            }

            html.append("</table>");
        }

        html.append("<div style='margin-top:30px;padding-top:20px;border-top:1px solid #ddd;color:#7f8c8d;font-size:12px;'>");
        html.append("<p>此报告需要及时处理，请相关人员关注异常供应商情况。</p>");
        html.append("</div>");
        html.append("</body></html>");

        return html.toString();
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        if (value instanceof BigDecimal) return (BigDecimal) value;
        try {
            return new BigDecimal(value.toString());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private Long toLong(Object value) {
        if (value == null) return 0L;
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (Exception e) {
            return 0L;
        }
    }

    private String formatMoney(BigDecimal amount) {
        if (amount == null) return "0.00";
        return String.format("%,.2f", amount);
    }
}
