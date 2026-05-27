package com.finance.agent.core.agent;

/**
 * Ensures a stable output shape for vendor gross-profit analysis responses.
 */
public final class VendorGrossProfitFormatter {

    private VendorGrossProfitFormatter() {
    }

    public static String format(String rawContent, VendorQuerySpec spec) {
        if (rawContent == null || rawContent.isBlank()) {
            return "未返回有效分析结果，请重试。";
        }

        String content = rawContent.trim();
        if (containsStructuredSections(content)) {
            return content;
        }

        StringBuilder sb = new StringBuilder();
        sb.append("## 结论\n");
        sb.append(firstSentence(content)).append("\n\n");

        sb.append("## 关键指标\n");
        sb.append("- 分析类型: ").append(spec.getAnalysisType()).append('\n');
        sb.append("- 账期: ").append(spec.getCostPeriod() == null ? "最新账期" : spec.getCostPeriod()).append('\n');
        if (spec.getSupplierId() != null) {
            sb.append("- 供应商ID: ").append(spec.getSupplierId()).append('\n');
        } else if (spec.getSupplierName() != null && !spec.getSupplierName().isBlank()) {
            sb.append("- 供应商: ").append(spec.getSupplierName()).append('\n');
        }

        sb.append("\n## 异常点\n");
        sb.append("- 建议重点关注毛利率低于10%或半月变化超过5%的供应商。\n\n");

        sb.append("## 建议动作\n");
        sb.append("- 输出低毛利供应商TOP列表并复核采购价与销售价。\n");
        sb.append("- 对显著波动供应商做半月拆分，定位是成本变化还是销量变化。\n\n");

        sb.append("## 分析详情\n");
        sb.append(content);
        return sb.toString();
    }

    private static boolean containsStructuredSections(String content) {
        return content.contains("结论")
                && content.contains("关键")
                && (content.contains("建议") || content.contains("异常"));
    }

    private static String firstSentence(String content) {
        String cleaned = content.replace('\n', ' ').trim();
        if (cleaned.length() <= 100) {
            return cleaned;
        }
        return cleaned.substring(0, 100) + "...";
    }
}
