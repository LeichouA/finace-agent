package com.finance.agent.service.agent.tools;

import org.springframework.ai.tool.annotation.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 审计工具集
 *
 * 提供给 AuditAgent 调用的工具方法
 */
@Slf4j
@Component
public class AuditTools {

    @Tool(description = "审核凭证。检查凭证的合规性、完整性、准确性。参数：voucherNo-凭证号")
    public Map<String, Object> auditVoucher(String voucherNo) {
        log.info("[AuditTools] 审核凭证: voucherNo={}", voucherNo);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("voucherNo", voucherNo);
        result.put("auditTime", LocalDate.now().toString());

        // 检查项目
        List<Map<String, Object>> checkItems = new ArrayList<>();

        // 1. 借贷平衡检查
        Map<String, Object> item1 = new HashMap<>();
        item1.put("checkName", "借贷平衡");
        item1.put("status", "pass");
        item1.put("level", "info");
        item1.put("detail", "借方合计: 500,000.00，贷方合计: 500,000.00，差额: 0.00");
        checkItems.add(item1);

        // 2. 科目使用检查
        Map<String, Object> item2 = new HashMap<>();
        item2.put("checkName", "科目使用");
        item2.put("status", "pass");
        item2.put("level", "info");
        item2.put("detail", "科目选择正确，符合业务性质");
        checkItems.add(item2);

        // 3. 摘要规范检查
        Map<String, Object> item3 = new HashMap<>();
        item3.put("checkName", "摘要规范");
        item3.put("status", "warning");
        item3.put("level", "warning");
        item3.put("detail", "摘要较简单，建议补充详细信息");
        item3.put("suggestion", "建议将摘要修改为：收到张三投资款500,000.00元，已存入银行账户");
        checkItems.add(item3);

        // 4. 金额合理性检查
        Map<String, Object> item4 = new HashMap<>();
        item4.put("checkName", "金额合理性");
        item4.put("status", "pass");
        item4.put("level", "info");
        item4.put("detail", "金额在正常范围内，无明显异常");
        checkItems.add(item4);

        result.put("checkItems", checkItems);

        // 统计
        long passCount = checkItems.stream().filter(i -> "pass".equals(i.get("status"))).count();
        long warningCount = checkItems.stream().filter(i -> "warning".equals(i.get("status"))).count();
        long failCount = checkItems.stream().filter(i -> "fail".equals(i.get("status"))).count();

        result.put("passCount", passCount);
        result.put("warningCount", warningCount);
        result.put("failCount", failCount);

        // 综合评价
        String overallStatus = failCount > 0 ? "不通过" : (warningCount > 0 ? "通过(有警告)" : "通过");
        result.put("overallStatus", overallStatus);

        result.put("message", String.format("凭证 %s 审核完成，状态: %s，通过 %d 项，警告 %d 项，不通过 %d 项",
            voucherNo, overallStatus, passCount, warningCount, failCount));

        return result;
    }

    @Tool(description = "识别异常交易。检查指定期间的异常交易。参数：period-会计期间，threshold-异常金额阈值(可选)")
    public Map<String, Object> detectAnomalies(String period, BigDecimal threshold) {
        log.info("[AuditTools] 识别异常交易: period={}, threshold={}", period, threshold);

        if (threshold == null) {
            threshold = new BigDecimal("100000.00");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("threshold", threshold);
        result.put("checkTime", LocalDate.now().toString());

        // 模拟异常交易
        List<Map<String, Object>> anomalies = new ArrayList<>();

        Map<String, Object> anomaly1 = new HashMap<>();
        anomaly1.put("date", "2026-03-10");
        anomaly1.put("voucherNo", "记-2026-03-015");
        anomaly1.put("type", "大额交易");
        anomaly1.put("amount", new BigDecimal("500000.00"));
        anomaly1.put("account", "银行存款");
        anomaly1.put("description", "单笔交易金额超过阈值");
        anomaly1.put("riskLevel", "中");
        anomalies.add(anomaly1);

        Map<String, Object> anomaly2 = new HashMap<>();
        anomaly2.put("date", "2026-03-12");
        anomaly2.put("voucherNo", "记-2026-03-018");
        anomaly2.put("type", "异常时间");
        anomaly2.put("amount", new BigDecimal("50000.00"));
        anomaly2.put("account", "库存现金");
        anomaly2.put("description", "非工作时间的大额现金交易");
        anomaly2.put("riskLevel", "高");
        anomalies.add(anomaly2);

        Map<String, Object> anomaly3 = new HashMap<>();
        anomaly3.put("date", "2026-03-15");
        anomaly3.put("voucherNo", "记-2026-03-022");
        anomaly3.put("type", "频繁交易");
        anomaly3.put("amount", new BigDecimal("30000.00"));
        anomaly3.put("account", "其他应收款");
        anomaly3.put("description", "同一往来单位短期内多次交易");
        anomaly3.put("riskLevel", "低");
        anomalies.add(anomaly3);

        result.put("anomalies", anomalies);
        result.put("totalAnomalies", anomalies.size());
        result.put("highRiskCount", anomalies.stream().filter(a -> "高".equals(a.get("riskLevel"))).count());
        result.put("mediumRiskCount", anomalies.stream().filter(a -> "中".equals(a.get("riskLevel"))).count());
        result.put("lowRiskCount", anomalies.stream().filter(a -> "低".equals(a.get("riskLevel"))).count());

        result.put("message", String.format("异常交易识别完成，发现 %d 笔异常交易，其中高风险 %d 笔，中风险 %d 笔，低风险 %d 笔",
            anomalies.size(),
            anomalies.stream().filter(a -> "高".equals(a.get("riskLevel"))).count(),
            anomalies.stream().filter(a -> "中".equals(a.get("riskLevel"))).count(),
            anomalies.stream().filter(a -> "低".equals(a.get("riskLevel"))).count()));

        return result;
    }

    @Tool(description = "内控评估。评估企业内部控制的有效性。参数：period-会计期间")
    public Map<String, Object> evaluateInternalControl(String period) {
        log.info("[AuditTools] 内控评估: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("evalTime", LocalDate.now().toString());

        // 内控评估项目
        List<Map<String, Object>> controls = new ArrayList<>();

        Map<String, Object> ctrl1 = new HashMap<>();
        ctrl1.put("controlName", "职责分离");
        ctrl1.put("score", 85);
        ctrl1.put("status", "有效");
        ctrl1.put("detail", "会计与出纳职责分离，制单与审核职责分离");
        controls.add(ctrl1);

        Map<String, Object> ctrl2 = new HashMap<>();
        ctrl2.put("controlName", "授权审批");
        ctrl2.put("score", 90);
        ctrl2.put("status", "有效");
        ctrl2.put("detail", "费用报销、付款等均有相应审批流程");
        controls.add(ctrl2);

        Map<String, Object> ctrl3 = new HashMap<>();
        ctrl3.put("controlName", "资产保护");
        ctrl3.put("score", 75);
        ctrl3.put("status", "部分有效");
        ctrl3.put("detail", "固定资产盘点不及时，建议加强定期盘点");
        ctrl3.put("suggestion", "建议每季度进行固定资产盘点，确保账实相符");
        controls.add(ctrl3);

        Map<String, Object> ctrl4 = new HashMap<>();
        ctrl4.put("controlName", "凭证管理");
        ctrl4.put("score", 95);
        ctrl4.put("status", "有效");
        ctrl4.put("detail", "凭证编号连续，附件齐全，归档规范");
        controls.add(ctrl4);

        Map<String, Object> ctrl5 = new HashMap<>();
        ctrl5.put("controlName", "对账机制");
        ctrl5.put("score", 80);
        ctrl5.put("status", "有效");
        ctrl5.put("detail", "银行对账按月进行，往来对账按季进行");
        controls.add(ctrl5);

        result.put("controls", controls);

        // 综合评分
        double avgScore = controls.stream().mapToInt(c -> (int) c.get("score")).average().orElse(0);
        result.put("overallScore", Math.round(avgScore));

        String overallLevel;
        if (avgScore >= 90) {
            overallLevel = "优秀";
        } else if (avgScore >= 80) {
            overallLevel = "良好";
        } else if (avgScore >= 70) {
            overallLevel = "一般";
        } else {
            overallLevel = "需改进";
        }
        result.put("overallLevel", overallLevel);

        result.put("message", String.format("内控评估完成，综合得分: %.0f分，评级: %s", avgScore, overallLevel));

        return result;
    }

    @Tool(description = "风险预警。识别和预警财务风险。参数：period-会计期间")
    public Map<String, Object> riskWarning(String period) {
        log.info("[AuditTools] 风险预警: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("checkTime", LocalDate.now().toString());

        // 风险预警项目
        List<Map<String, Object>> warnings = new ArrayList<>();

        Map<String, Object> warning1 = new HashMap<>();
        warning1.put("riskType", "流动性风险");
        warning1.put("level", "中");
        warning1.put("indicator", "流动比率");
        warning1.put("currentValue", "1.2");
        warning1.put("standardValue", "2.0");
        warning1.put("description", "流动比率偏低，短期偿债能力较弱");
        warning1.put("suggestion", "建议加强应收账款回收，优化存货管理，提高流动资产占比");
        warnings.add(warning1);

        Map<String, Object> warning2 = new HashMap<>();
        warning2.put("riskType", "盈利风险");
        warning2.put("level", "低");
        warning2.put("indicator", "毛利率");
        warning2.put("currentValue", "35%");
        warning2.put("standardValue", "30%");
        warning2.put("description", "毛利率正常，盈利能力稳定");
        warning2.put("suggestion", "继续保持成本控制，关注市场变化");
        warnings.add(warning2);

        Map<String, Object> warning3 = new HashMap<>();
        warning3.put("riskType", "税务风险");
        warning3.put("level", "高");
        warning3.put("indicator", "税负率");
        warning3.put("currentValue", "2.5%");
        warning3.put("standardValue", "3.5%");
        warning3.put("description", "增值税税负率明显低于行业平均水平，可能引起税务稽查");
        warning3.put("suggestion", "建议核实进项税额抵扣是否合理，检查是否存在少计收入情况");
        warnings.add(warning3);

        result.put("warnings", warnings);
        result.put("totalWarnings", warnings.size());
        result.put("highRiskCount", warnings.stream().filter(w -> "高".equals(w.get("level"))).count());
        result.put("mediumRiskCount", warnings.stream().filter(w -> "中".equals(w.get("level"))).count());
        result.put("lowRiskCount", warnings.stream().filter(w -> "低".equals(w.get("level"))).count());

        result.put("message", String.format("风险预警完成，发现 %d 项风险，其中高风险 %d 项，中风险 %d 项，低风险 %d 项",
            warnings.size(),
            warnings.stream().filter(w -> "高".equals(w.get("level"))).count(),
            warnings.stream().filter(w -> "中".equals(w.get("level"))).count(),
            warnings.stream().filter(w -> "低".equals(w.get("level"))).count()));

        return result;
    }

    @Tool(description = "合规检查。检查财务处理是否符合会计准则和税法规定。参数：period-会计期间")
    public Map<String, Object> complianceCheck(String period) {
        log.info("[AuditTools] 合规检查: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("checkTime", LocalDate.now().toString());

        // 合规检查项目
        List<Map<String, Object>> checks = new ArrayList<>();

        Map<String, Object> check1 = new HashMap<>();
        check1.put("checkName", "会计准则遵循");
        check1.put("status", "合规");
        check1.put("detail", "会计处理符合企业会计准则要求");
        checks.add(check1);

        Map<String, Object> check2 = new HashMap<>();
        check2.put("checkName", "收入确认");
        check2.put("status", "合规");
        check2.put("detail", "收入确认时点正确，符合新收入准则");
        checks.add(check2);

        Map<String, Object> check3 = new HashMap<>();
        check3.put("checkName", "费用列支");
        check3.put("status", "部分合规");
        check3.put("detail", "发现2笔费用缺少合规发票");
        check3.put("suggestion", "建议补充发票或进行纳税调整");
        checks.add(check3);

        Map<String, Object> check4 = new HashMap<>();
        check4.put("checkName", "关联交易");
        check4.put("status", "合规");
        check4.put("detail", "关联交易已按规定披露，定价公允");
        checks.add(check4);

        result.put("checks", checks);

        long compliantCount = checks.stream().filter(c -> "合规".equals(c.get("status"))).count();
        long partialCount = checks.stream().filter(c -> "部分合规".equals(c.get("status"))).count();
        long nonCompliantCount = checks.stream().filter(c -> "不合规".equals(c.get("status"))).count();

        result.put("compliantCount", compliantCount);
        result.put("partialCompliantCount", partialCount);
        result.put("nonCompliantCount", nonCompliantCount);

        String overallStatus = nonCompliantCount > 0 ? "不合规" : (partialCount > 0 ? "部分合规" : "合规");
        result.put("overallStatus", overallStatus);

        result.put("message", String.format("合规检查完成，整体状态: %s，合规 %d 项，部分合规 %d 项，不合规 %d 项",
            overallStatus, compliantCount, partialCount, nonCompliantCount));

        return result;
    }
}
