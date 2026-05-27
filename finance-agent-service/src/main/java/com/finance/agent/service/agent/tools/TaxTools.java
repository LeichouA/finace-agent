package com.finance.agent.service.agent.tools;

import org.springframework.ai.tool.annotation.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * 税务工具集
 *
 * 提供给 TaxAgent 调用的工具方法
 */
@Slf4j
@Component
public class TaxTools {

    @Tool(description = "计算增值税。根据销售额和进项税额计算应交增值税。参数：salesAmount-销售额(含税)，inputTax-进项税额，taxRate-税率(默认0.13)")
    public Map<String, Object> calculateVat(BigDecimal salesAmount, BigDecimal inputTax, BigDecimal taxRate) {
        log.info("[TaxTools] 计算增值税: salesAmount={}, inputTax={}, taxRate={}", salesAmount, inputTax, taxRate);

        if (taxRate == null) {
            taxRate = new BigDecimal("0.13");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("salesAmount", salesAmount);
        result.put("inputTax", inputTax);
        result.put("taxRate", taxRate);

        // 计算销项税额（含税销售额 / (1 + 税率) * 税率）
        BigDecimal outputTax = salesAmount
                .divide(BigDecimal.ONE.add(taxRate), 4, RoundingMode.HALF_UP)
                .multiply(taxRate)
                .setScale(2, RoundingMode.HALF_UP);

        // 计算应交增值税
        BigDecimal payableVat = outputTax.subtract(inputTax != null ? inputTax : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        result.put("outputTax", outputTax);
        result.put("payableVat", payableVat);

        if (payableVat.compareTo(BigDecimal.ZERO) >= 0) {
            result.put("status", "应交");
            result.put("message", String.format(
                "销项税额: %,.2f元，进项税额: %,.2f元，应交增值税: %,.2f元",
                outputTax, inputTax != null ? inputTax : BigDecimal.ZERO, payableVat
            ));
        } else {
            result.put("status", "留抵");
            result.put("message", String.format(
                "销项税额: %,.2f元，进项税额: %,.2f元，留抵税额: %,.2f元",
                outputTax, inputTax != null ? inputTax : BigDecimal.ZERO, payableVat.abs()
            ));
        }

        return result;
    }

    @Tool(description = "计算企业所得税。根据应纳税所得额计算应交企业所得税。参数：profit-利润总额，isHighTech-是否高新技术企业，isSmall-是否小微企业")
    public Map<String, Object> calculateIncomeTax(BigDecimal profit, Boolean isHighTech, Boolean isSmall) {
        log.info("[TaxTools] 计算企业所得税: profit={}, isHighTech={}, isSmall={}", profit, isHighTech, isSmall);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("profit", profit);
        result.put("isHighTech", isHighTech != null && isHighTech);
        result.put("isSmall", isSmall != null && isSmall);

        BigDecimal taxRate;
        BigDecimal taxAmount;
        String policy;

        if (isHighTech != null && isHighTech) {
            // 高新技术企业 15%
            taxRate = new BigDecimal("0.15");
            taxAmount = profit.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
            policy = "高新技术企业优惠税率15%";
        } else if (isSmall != null && isSmall && profit.compareTo(new BigDecimal("3000000")) <= 0) {
            // 小微企业：年应纳税所得额不超过300万元的部分，减按25%计入，按20%税率缴纳
            // 实际税负 = 25% * 20% = 5%
            taxRate = new BigDecimal("0.05");
            taxAmount = profit.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
            policy = "小微企业优惠：减按25%计入应纳税所得额，按20%税率缴纳，实际税负5%";
        } else {
            // 一般企业 25%
            taxRate = new BigDecimal("0.25");
            taxAmount = profit.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
            policy = "一般企业税率25%";
        }

        result.put("taxRate", taxRate);
        result.put("taxAmount", taxAmount);
        result.put("policy", policy);
        result.put("message", String.format("利润总额: %,.2f元，适用政策: %s，应交企业所得税: %,.2f元",
            profit, policy, taxAmount));

        return result;
    }

    @Tool(description = "计算个人所得税（工资薪金）。参数：monthlySalary-月工资，socialInsurance-社保公积金扣除，specialDeduction-专项附加扣除")
    public Map<String, Object> calculatePersonalIncomeTax(BigDecimal monthlySalary, BigDecimal socialInsurance, BigDecimal specialDeduction) {
        log.info("[TaxTools] 计算个人所得税: salary={}, socialInsurance={}, specialDeduction={}",
            monthlySalary, socialInsurance, specialDeduction);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("monthlySalary", monthlySalary);
        result.put("socialInsurance", socialInsurance != null ? socialInsurance : BigDecimal.ZERO);
        result.put("specialDeduction", specialDeduction != null ? specialDeduction : BigDecimal.ZERO);

        // 起征点 5000
        BigDecimal threshold = new BigDecimal("5000");

        // 应纳税所得额 = 工资 - 社保公积金 - 专项附加扣除 - 起征点
        BigDecimal taxableIncome = monthlySalary
                .subtract(socialInsurance != null ? socialInsurance : BigDecimal.ZERO)
                .subtract(specialDeduction != null ? specialDeduction : BigDecimal.ZERO)
                .subtract(threshold);

        if (taxableIncome.compareTo(BigDecimal.ZERO) <= 0) {
            result.put("taxableIncome", BigDecimal.ZERO);
            result.put("taxAmount", BigDecimal.ZERO);
            result.put("taxRate", "0%");
            result.put("quickDeduction", BigDecimal.ZERO);
            result.put("message", "应纳税所得额为0，无需缴纳个人所得税");
            return result;
        }

        // 税率表
        BigDecimal taxAmount;
        BigDecimal taxRate;
        BigDecimal quickDeduction;

        if (taxableIncome.compareTo(new BigDecimal("3000")) <= 0) {
            taxRate = new BigDecimal("0.03");
            quickDeduction = BigDecimal.ZERO;
        } else if (taxableIncome.compareTo(new BigDecimal("12000")) <= 0) {
            taxRate = new BigDecimal("0.10");
            quickDeduction = new BigDecimal("210");
        } else if (taxableIncome.compareTo(new BigDecimal("25000")) <= 0) {
            taxRate = new BigDecimal("0.20");
            quickDeduction = new BigDecimal("1410");
        } else if (taxableIncome.compareTo(new BigDecimal("35000")) <= 0) {
            taxRate = new BigDecimal("0.25");
            quickDeduction = new BigDecimal("2660");
        } else if (taxableIncome.compareTo(new BigDecimal("55000")) <= 0) {
            taxRate = new BigDecimal("0.30");
            quickDeduction = new BigDecimal("4410");
        } else if (taxableIncome.compareTo(new BigDecimal("80000")) <= 0) {
            taxRate = new BigDecimal("0.35");
            quickDeduction = new BigDecimal("7160");
        } else {
            taxRate = new BigDecimal("0.45");
            quickDeduction = new BigDecimal("15160");
        }

        taxAmount = taxableIncome.multiply(taxRate).subtract(quickDeduction).setScale(2, RoundingMode.HALF_UP);

        result.put("taxableIncome", taxableIncome.setScale(2, RoundingMode.HALF_UP));
        result.put("taxRate", taxRate.multiply(new BigDecimal("100")).intValue() + "%");
        result.put("quickDeduction", quickDeduction);
        result.put("taxAmount", taxAmount);
        result.put("afterTaxIncome", monthlySalary.subtract(socialInsurance != null ? socialInsurance : BigDecimal.ZERO).subtract(taxAmount));

        result.put("message", String.format(
            "应纳税所得额: %,.2f元，税率: %s，速算扣除数: %,.2f元，应交个税: %,.2f元，税后收入: %,.2f元",
            taxableIncome, taxRate.multiply(new BigDecimal("100")).intValue() + "%", quickDeduction, taxAmount,
            monthlySalary.subtract(socialInsurance != null ? socialInsurance : BigDecimal.ZERO).subtract(taxAmount)
        ));

        return result;
    }

    @Tool(description = "计算附加税费。根据增值税计算城建税、教育费附加、地方教育附加。参数：vatAmount-增值税额，cityType-城市类型(市区/县镇/其他)")
    public Map<String, Object> calculateSurtax(BigDecimal vatAmount, String cityType) {
        log.info("[TaxTools] 计算附加税费: vatAmount={}, cityType={}", vatAmount, cityType);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("vatAmount", vatAmount);
        result.put("cityType", cityType != null ? cityType : "市区");

        // 城建税率
        BigDecimal cityTaxRate;
        if ("县镇".equals(cityType)) {
            cityTaxRate = new BigDecimal("0.05");
        } else if ("其他".equals(cityType)) {
            cityTaxRate = new BigDecimal("0.01");
        } else {
            cityTaxRate = new BigDecimal("0.07");
        }

        // 教育费附加 3%，地方教育附加 2%
        BigDecimal educationRate = new BigDecimal("0.03");
        BigDecimal localEducationRate = new BigDecimal("0.02");

        BigDecimal cityTax = vatAmount.multiply(cityTaxRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal educationTax = vatAmount.multiply(educationRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal localEducationTax = vatAmount.multiply(localEducationRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalSurtax = cityTax.add(educationTax).add(localEducationTax);

        result.put("cityTaxRate", cityTaxRate);
        result.put("cityTax", cityTax);
        result.put("educationTax", educationTax);
        result.put("localEducationTax", localEducationTax);
        result.put("totalSurtax", totalSurtax);

        result.put("message", String.format(
            "城建税: %,.2f元(税率%.0f%%)，教育费附加: %,.2f元，地方教育附加: %,.2f元，附加税合计: %,.2f元",
            cityTax, cityTaxRate.multiply(new BigDecimal("100")), educationTax, localEducationTax, totalSurtax
        ));

        return result;
    }

    @Tool(description = "税务风险检查。检查指定期间的税务风险。参数：period-会计期间")
    public Map<String, Object> checkTaxRisk(String period) {
        log.info("[TaxTools] 税务风险检查: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("checkTime", LocalDate.now().toString());

        // 风险检查项
        java.util.List<Map<String, Object>> risks = new java.util.ArrayList<>();

        // 模拟风险检查结果
        Map<String, Object> risk1 = new HashMap<>();
        risk1.put("level", "中");
        risk1.put("type", "增值税税负率偏低");
        risk1.put("description", "本期增值税税负率为2.5%，低于行业平均水平3.5%");
        risk1.put("suggestion", "建议核实进项税额抵扣是否合理，是否存在少计收入情况");
        risks.add(risk1);

        Map<String, Object> risk2 = new HashMap<>();
        risk2.put("level", "低");
        risk2.put("type", "存货周转率下降");
        risk2.put("description", "存货周转率较上期下降15%");
        risk2.put("suggestion", "关注存货积压情况，核实存货真实性");
        risks.add(risk2);

        result.put("risks", risks);
        result.put("riskCount", risks.size());
        result.put("highRiskCount", 0);
        result.put("mediumRiskCount", 1);
        result.put("lowRiskCount", 1);

        result.put("message", "税务风险检查完成，发现1个中等风险、1个低风险，建议关注处理");

        return result;
    }
}
