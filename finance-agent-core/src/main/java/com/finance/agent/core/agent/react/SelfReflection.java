package com.finance.agent.core.agent.react;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 自我反思与纠错机制
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SelfReflection {

    private final ChatModel chatModel;

    private static final String REFLECTION_PROMPT = """
        你是一位严格的质量审核员，负责评估 AI 智能体的回答质量。

        ## 评估维度
        1. 完整性: 是否完整回答了用户的问题？有无遗漏？
        2. 准确性: 数据、计算、推理是否准确？有无错误？
        3. 逻辑性: 推理过程是否严密？有无逻辑漏洞？
        4. 可操作性: 结论是否清晰可执行？
        5. 深度: 分析是否足够深入？还是仅停留在表面？

        ## 评分标准
        - 90-100: 优秀，无需修改
        - 70-89: 良好，有小改进空间
        - 50-69: 一般，需要补充信息
        - 0-49: 不合格，需要重新分析

        ## 输出格式
        请输出严格的 JSON 格式：
        {
          "score": 0到100的整数,
          "passed": true或false,
          "strengths": ["优点1", "优点2"],
          "weaknesses": ["不足1", "不足2"],
          "missingInfo": ["缺失的信息1", "缺失的信息2"],
          "errors": ["发现的错误1", "发现的错误2"],
          "improvementPlan": "具体的改进计划",
          "needsReExecution": true或false,
          "nextAction": "下一步应该做什么"
        }

        ## 用户问题
        %s

        ## AI 的回答
        %s

        ## 执行轨迹
        %s

        请进行评估：
        """;

    private static final String REVISE_PLAN_PROMPT = """
        你需要根据反思结果修正之前的执行计划。

        ## 原问题
        %s

        ## 原执行计划
        %s

        ## 反思发现的问题
        - 优点: %s
        - 不足: %s
        - 缺失信息: %s
        - 错误: %s

        ## 改进建议
        %s

        ## 任务
        请制定修正后的执行计划，要求：
        1. 补充缺失的信息获取步骤
        2. 修正发现的错误
        3. 深化不足之处

        请输出修正后的步骤（JSON 数组）：
        [
          {
            "stepNumber": 1,
            "title": "步骤标题",
            "action": "具体动作",
            "reason": "为什么要做这一步"
          }
        ]
        """;

    /**
     * 评估答案质量
     */
    public ReflectionResult evaluate(String question, String answer, String executionTrace) {
        return evaluate(question, answer, executionTrace, null);
    }

    public ReflectionResult evaluate(String question, String answer, String executionTrace,
                                     ReActTraceLogger traceLogger) {
        log.info("\n{}\n🔍 [自我反思] 开始评估答案质量\n{}",
                "═".repeat(60), "─".repeat(60));

        String prompt = String.format(REFLECTION_PROMPT,
                truncate(question, 500),
                truncate(answer, 2000),
                truncate(executionTrace, 3000));

        try {
            log.info("⏳ [反思] 请求大模型评估...");
            long start = System.currentTimeMillis();
            String rawResponse = ChatClient.create(chatModel).prompt()
                    .user(prompt)
                    .call()
                    .content();
            log.info("✅ [反思] 评估响应完成，耗时: {}ms", System.currentTimeMillis() - start);

            String json = cleanJson(rawResponse);
            log.debug("📝 [反思 JSON]\n{}", json);

            ReflectionResult result = parseReflectionResult(json);

            log.info("\n📊 [反思结果]");
            log.info("  评分:     {}/100", result.getScore());
            log.info("  是否通过: {}", result.isPassed() ? "✅ 是" : "❌ 否");
            log.info("  需重执行: {}", result.isNeedsReExecution() ? "是" : "否");

            if (!result.getStrengths().isEmpty()) {
                log.info("  优点:");
                result.getStrengths().forEach(s -> log.info("    + {}", s));
            }
            if (!result.getWeaknesses().isEmpty()) {
                log.info("  不足:");
                result.getWeaknesses().forEach(w -> log.info("    - {}", w));
            }
            if (!result.getMissingInfo().isEmpty()) {
                log.info("  缺失信息:");
                result.getMissingInfo().forEach(m -> log.info("    ? {}", m));
            }
            if (!result.getErrors().isEmpty()) {
                log.info("  发现的错误:");
                result.getErrors().forEach(e -> log.info("    ✖ {}", e));
            }
            log.info("  改进计划: {}", truncate(result.getImprovementPlan(), 200));

            if (traceLogger != null) {
                traceLogger.reflectionEvaluate(1, result.getScore(), result.isPassed(),
                        result.getStrengths(), result.getWeaknesses(),
                        result.getMissingInfo(), result.getErrors());
            }

            return result;

        } catch (Exception e) {
            log.error("❌ [反思] 评估失败: {}", e.getMessage(), e);
            return ReflectionResult.defaultPass();
        }
    }

    /**
     * 生成修正计划
     */
    public RevisedPlan generateRevisedPlan(String question, String originalPlan,
                                           ReflectionResult reflection) {
        log.info("\n{}\n🔄 [修正计划] 开始生成\n{}",
                "═".repeat(60), "─".repeat(60));

        String prompt = String.format(REVISE_PLAN_PROMPT,
                truncate(question, 500),
                originalPlan,
                String.join(", ", reflection.getStrengths()),
                String.join(", ", reflection.getWeaknesses()),
                String.join(", ", reflection.getMissingInfo()),
                reflection.getErrors().isEmpty() ? "无" : String.join(", ", reflection.getErrors()),
                reflection.getImprovementPlan());

        try {
            log.info("⏳ [修正] 请求大模型生成修正计划...");
            long start = System.currentTimeMillis();
            String rawResponse = ChatClient.create(chatModel).prompt()
                    .user(prompt)
                    .call()
                    .content();
            log.info("✅ [修正] 响应完成，耗时: {}ms", System.currentTimeMillis() - start);

            String json = cleanJson(rawResponse);
            log.debug("📝 [修正 JSON]\n{}", json);

            RevisedPlan plan = parseRevisedPlan(json);

            log.info("📋 [修正计划] 共 {} 个新步骤:", plan.getSteps().size());
            plan.getSteps().forEach(s -> log.info("  {}. {} - {}", s.getStepNumber(), s.getTitle(), s.getAction()));

            return plan;

        } catch (Exception e) {
            log.error("❌ [修正] 计划生成失败: {}", e.getMessage(), e);
            return RevisedPlan.empty();
        }
    }

    // ========== 解析方法 ==========

    private ReflectionResult parseReflectionResult(String json) {
        ReflectionResult result = new ReflectionResult();
        result.setScore(parseInt(extractField(json, "score"), 60));
        result.setPassed(parseBoolean(extractField(json, "passed"), false));
        result.setImprovementPlan(extractField(json, "improvementPlan"));
        result.setNeedsReExecution(parseBoolean(extractField(json, "needsReExecution"), false));
        result.setNextAction(extractField(json, "nextAction"));

        result.setStrengths(parseStringArray(extractJsonArray(json, "strengths")));
        result.setWeaknesses(parseStringArray(extractJsonArray(json, "weaknesses")));
        result.setMissingInfo(parseStringArray(extractJsonArray(json, "missingInfo")));
        result.setErrors(parseStringArray(extractJsonArray(json, "errors")));

        return result;
    }

    private RevisedPlan parseRevisedPlan(String json) {
        RevisedPlan plan = new RevisedPlan();
        String stepsJson = extractJsonArray(json, null);
        if (stepsJson == null || stepsJson.isEmpty()) return plan;

        String[] stepBlocks = splitJsonObjects(stepsJson);
        for (String stepJson : stepBlocks) {
            RevisedPlan.RevisedStep step = new RevisedPlan.RevisedStep();
            step.setStepNumber(parseInt(extractField(stepJson, "stepNumber"), plan.getSteps().size() + 1));
            step.setTitle(extractField(stepJson, "title"));
            step.setAction(extractField(stepJson, "action"));
            step.setReason(extractField(stepJson, "reason"));
            plan.getSteps().add(step);
        }
        return plan;
    }

    // ========== JSON 辅助方法 ==========

    private String cleanJson(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) json = json.substring(7);
        else if (json.startsWith("```")) json = json.substring(3);
        if (json.endsWith("```")) json = json.substring(0, json.length() - 3);
        return json.trim();
    }

    private String extractField(String json, String fieldName) {
        String pattern = "\"" + fieldName + "\"\\s*:\\s*\"";
        int startIdx = json.indexOf(pattern);
        if (startIdx < 0) return "";
        startIdx = json.indexOf("\"", startIdx + pattern.length() - 1) + 1;
        int endIdx = findMatchingQuote(json, startIdx);
        if (endIdx < 0) return "";
        return json.substring(startIdx, endIdx).replace("\\\"", "\"").replace("\\n", "\n");
    }

    private int findMatchingQuote(String json, int startIdx) {
        for (int i = startIdx; i < json.length(); i++) {
            if (json.charAt(i) == '"' && (i == 0 || json.charAt(i - 1) != '\\')) {
                return i;
            }
        }
        return -1;
    }

    private String extractJsonArray(String json, String fieldName) {
        int startIdx;
        if (fieldName != null) {
            String pattern = "\"" + fieldName + "\"\\s*:\\s*\\[";
            int patternIdx = json.indexOf(pattern);
            if (patternIdx < 0) return null;
            startIdx = json.indexOf("[", patternIdx) + 1;
        } else {
            startIdx = json.indexOf("[");
            if (startIdx < 0) return null;
            startIdx = startIdx + 1;
        }
        int depth = 1;
        for (int i = startIdx; i < json.length() && depth > 0; i++) {
            char c = json.charAt(i);
            if (c == '[') depth++;
            else if (c == ']') depth--;
            if (depth == 0) return json.substring(startIdx, i);
        }
        return null;
    }

    private String[] splitJsonObjects(String content) {
        List<String> blocks = new ArrayList<>();
        int depth = 0;
        int startIdx = 0;
        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (c == '{') {
                if (depth == 0) startIdx = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) blocks.add(content.substring(startIdx, i + 1));
            }
        }
        return blocks.toArray(new String[0]);
    }

    private List<String> parseStringArray(String arrayContent) {
        List<String> list = new ArrayList<>();
        if (arrayContent == null || arrayContent.isEmpty()) return list;
        String[] items = arrayContent.split(",");
        for (String item : items) {
            String cleaned = item.trim().replace("\"", "");
            if (!cleaned.isEmpty()) list.add(cleaned);
        }
        return list;
    }

    private int parseInt(String value, int defaultValue) {
        try {
            return value.isEmpty() ? defaultValue : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private boolean parseBoolean(String value, boolean defaultValue) {
        if (value.isEmpty()) return defaultValue;
        return "true".equalsIgnoreCase(value.trim());
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }

    // ========== 内部类 ==========

    @Data
    public static class ReflectionResult {
        private int score;
        private boolean passed;
        private List<String> strengths = new ArrayList<>();
        private List<String> weaknesses = new ArrayList<>();
        private List<String> missingInfo = new ArrayList<>();
        private List<String> errors = new ArrayList<>();
        private String improvementPlan;
        private boolean needsReExecution;
        private String nextAction;

        public static ReflectionResult defaultPass() {
            ReflectionResult result = new ReflectionResult();
            result.setScore(70);
            result.setPassed(true);
            result.setNeedsReExecution(false);
            result.setImprovementPlan("评估服务异常，默认通过");
            return result;
        }

        public boolean hasCriticalIssues() {
            return score < 50 || !errors.isEmpty();
        }
    }

    @Data
    public static class RevisedPlan {
        private List<RevisedStep> steps = new ArrayList<>();

        @Data
        public static class RevisedStep {
            private int stepNumber;
            private String title;
            private String action;
            private String reason;
        }

        public static RevisedPlan empty() {
            return new RevisedPlan();
        }
    }
}
