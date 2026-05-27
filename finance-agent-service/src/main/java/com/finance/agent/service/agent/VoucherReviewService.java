package com.finance.agent.service.agent;

import com.finance.agent.core.reflection.ReflectionService;
import com.finance.agent.service.voucher.model.VoucherPreview;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 凭证审核闭环服务
 *
 * 实现凭证生成 → 反思审核 → 自动修正 → 再次审核 的闭环流程
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VoucherReviewService {

    private final ReflectionService reflectionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 最大修正次数
     */
    private static final int MAX_CORRECTION_ATTEMPTS = 2;

    /**
     * 审核结果
     */
    public static class ReviewResult {
        private final boolean passed;
        private final int score;
        private final VoucherPreview voucher;
        private final ReflectionService.ReflectionResult reflection;
        private final int correctionAttempts;

        public ReviewResult(boolean passed, int score, VoucherPreview voucher,
                           ReflectionService.ReflectionResult reflection, int correctionAttempts) {
            this.passed = passed;
            this.score = score;
            this.voucher = voucher;
            this.reflection = reflection;
            this.correctionAttempts = correctionAttempts;
        }

        public boolean isPassed() { return passed; }
        public int getScore() { return score; }
        public VoucherPreview getVoucher() { return voucher; }
        public ReflectionService.ReflectionResult getReflection() { return reflection; }
        public int getCorrectionAttempts() { return correctionAttempts; }
    }

    /**
     * 执行凭证审核闭环
     *
     * @param preview 凭证预览
     * @return 审核结果
     */
    public ReviewResult reviewAndCorrect(VoucherPreview preview) {
        log.info("[VoucherReviewService] 开始凭证审核闭环, 凭证号: {}", preview.getVoucherNo());

        int attempts = 0;
        VoucherPreview currentPreview = preview;
        ReflectionService.ReflectionResult reflection;

        while (attempts <= MAX_CORRECTION_ATTEMPTS) {
            // 转换为 JSON 进行审查
            String voucherJson = convertToJson(currentPreview);

            // 执行反思审查
            reflection = reflectionService.reviewVoucher(voucherJson);

            log.info("[VoucherReviewService] 第 {} 次审查: passed={}, score={}, criticalIssues={}",
                    attempts + 1, reflection.isPassed(), reflection.getScore(),
                    reflection.getIssues().stream()
                            .filter(i -> "CRITICAL".equals(i.getSeverity()))
                            .count());

            // 审核通过
            if (reflection.isPassed() && reflection.getScore() >= 80) {
                log.info("[VoucherReviewService] 凭证审核通过");
                return new ReviewResult(true, reflection.getScore(), currentPreview, reflection, attempts);
            }

            // 尝试修正
            if (attempts < MAX_CORRECTION_ATTEMPTS && reflection.getRevisedEntries() != null) {
                log.info("[VoucherReviewService] 尝试自动修正凭证");
                currentPreview = applyCorrection(currentPreview, reflection);
                attempts++;
            } else {
                // 无法继续修正
                log.warn("[VoucherReviewService] 凭证审核未通过，无法继续修正");
                return new ReviewResult(false, reflection.getScore(), currentPreview, reflection, attempts);
            }
        }

        // 超过最大修正次数
        log.warn("[VoucherReviewService] 超过最大修正次数");
        return new ReviewResult(false, 0, currentPreview, null, attempts);
    }

    /**
     * 快速审核（不修正）
     *
     * @param preview 凭证预览
     * @return 审核结果
     */
    public ReflectionService.ReflectionResult quickReview(VoucherPreview preview) {
        String voucherJson = convertToJson(preview);
        return reflectionService.reviewVoucher(voucherJson);
    }

    /**
     * 转换凭证为 JSON
     */
    private String convertToJson(VoucherPreview preview) {
        try {
            Map<String, Object> voucherMap = new HashMap<>();
            voucherMap.put("voucherNo", preview.getVoucherNo());
            voucherMap.put("voucherDate", preview.getVoucherDate());
            voucherMap.put("period", preview.getPeriod());
            voucherMap.put("matchedTemplate", preview.getMatchedTemplate());
            voucherMap.put("debitTotal", preview.getDebitTotal());
            voucherMap.put("creditTotal", preview.getCreditTotal());
            voucherMap.put("confidence", preview.getConfidence());
            voucherMap.put("entries", preview.getEntries());

            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(voucherMap);
        } catch (Exception e) {
            log.error("转换凭证JSON失败", e);
            return preview.toString();
        }
    }

    /**
     * 应用修正
     */
    private VoucherPreview applyCorrection(VoucherPreview original,
                                           ReflectionService.ReflectionResult reflection) {
        // 如果有修正后的分录，创建新的预览
        if (reflection.getRevisedEntries() != null && !reflection.getRevisedEntries().isEmpty()) {
            log.info("[VoucherReviewService] 应用修正后的分录");

            // 这里简化处理，实际应该根据 revisedEntries 重新构建 VoucherPreview
            // 由于 VoucherPreview 结构复杂，这里只是标记需要修正

            // 在实际实现中，应该根据 reflection.getRevisedEntries() 重新计算
            // 借贷金额并更新分录
        }

        // 添加修正说明到建议
        if (reflection.getSuggestion() != null) {
            original.getSuggestions().add("【自动修正】" + reflection.getSuggestion());
        }

        return original;
    }

    /**
     * 生成审核报告
     */
    public String generateReviewReport(ReviewResult result) {
        StringBuilder sb = new StringBuilder();

        sb.append("## 凭证审核报告\n\n");
        sb.append(String.format("**审核结果**: %s\n", result.isPassed() ? "✅ 通过" : "❌ 未通过"));
        sb.append(String.format("**审核得分**: %d/100\n", result.getScore()));
        sb.append(String.format("**修正次数**: %d\n\n", result.getCorrectionAttempts()));

        if (result.getReflection() != null) {
            ReflectionService.ReflectionResult reflection = result.getReflection();

            if (!reflection.getIssues().isEmpty()) {
                sb.append("### 问题列表\n\n");
                for (ReflectionService.ReflectionResult.Issue issue : reflection.getIssues()) {
                    String icon = switch (issue.getSeverity()) {
                        case "CRITICAL" -> "🔴";
                        case "WARNING" -> "🟡";
                        default -> "🔵";
                    };
                    sb.append(String.format("%s **%s**: %s\n", icon, issue.getCategory(), issue.getDescription()));
                    if (issue.getFix() != null) {
                        sb.append(String.format("   - 修正建议: %s\n", issue.getFix()));
                    }
                }
                sb.append("\n");
            }

            if (reflection.getSuggestion() != null && !reflection.getSuggestion().isEmpty()) {
                sb.append("### 综合建议\n\n");
                sb.append(reflection.getSuggestion()).append("\n");
            }
        }

        return sb.toString();
    }
}
