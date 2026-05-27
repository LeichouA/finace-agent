package com.finance.agent.core.agent.react;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 任务分解引擎
 *
 * 实现 CoT（Chain of Thought）和 ToT（Tree of Thoughts）两种分解策略
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskDecompositionEngine {

    private final ChatModel chatModel;

    private static final String COT_PROMPT = """
        你是一位任务分解专家，擅长将复杂问题拆解为可执行的步骤。

        ## 任务
        将用户的复杂问题分解为 3-7 个具体的、可执行的子步骤。

        ## 分解原则
        1. MECE原则: 各步骤相互独立、完全穷尽
        2. 可执行性: 每个步骤必须是具体可操作的动作
        3. 递进关系: 后一步骤可以依赖前一步骤的结果
        4. 完整闭环: 所有步骤执行完毕后能完整回答用户问题

        ## 输出格式
        请输出严格的 JSON 格式：
        {
          "originalQuestion": "原始问题",
          "steps": [
            {
              "stepNumber": 1,
              "title": "步骤标题",
              "description": "详细描述这一步要做什么",
              "action": "使用的工具或方法",
              "dependsOn": [0],
              "expectedOutput": "期望得到什么信息"
            }
          ],
          "estimatedSteps": 步骤总数
        }

        ## 问题
        %s

        请分解以上问题：
        """;

    private static final String TOT_PROMPT = """
        你是一位多维度思考的专家，擅长从多个角度探索问题的解决方案。

        ## 任务
        针对用户的复杂问题，生成 2-4 种不同的解决思路（思维分支）。

        ## 要求
        1. 每个思路代表不同的分析视角或方法
        2. 各思路之间应相互独立
        3. 每个思路包含 2-3 个具体步骤
        4. 评估每个思路的可行性和信息需求

        ## 输出格式
        请输出严格的 JSON 格式：
        {
          "originalQuestion": "原始问题",
          "branches": [
            {
              "branchId": "A",
              "perspective": "分析视角",
              "description": "该思路的说明",
              "steps": [
                {
                  "stepNumber": 1,
                  "action": "具体动作",
                  "tool": "使用的工具",
                  "expectedInsight": "期望获得什么洞察"
                }
              ],
              "confidence": 0.8,
              "priority": 1
            }
          ],
          "recommendedBranch": "推荐优先执行的分支ID",
          "synthesis": "如何综合各分支结果得出最终结论"
        }

        ## 问题
        %s

        请生成多个解决思路：
        """;

    /**
     * 使用 CoT 进行任务分解
     */
    public TaskPlan decomposeWithCoT(String question) {
        return decomposeWithCoT(question, null);
    }

    public TaskPlan decomposeWithCoT(String question, ReActTraceLogger traceLogger) {
        log.info("\n{}\n🧩 [CoT 思维链] 开始线性任务分解\n{}\n  问题: {}\n{}",
                "═".repeat(60), "═".repeat(60), question, "─".repeat(60));

        String prompt = String.format(COT_PROMPT, question);

        try {
            log.info("⏳ [CoT] 请求大模型生成任务分解...");
            long start = System.currentTimeMillis();
            String rawResponse = ChatClient.create(chatModel).prompt()
                    .user(prompt)
                    .call()
                    .content();
            log.info("✅ [CoT] 大模型响应完成，耗时: {}ms", System.currentTimeMillis() - start);

            String json = cleanJson(rawResponse);
            log.debug("📝 [CoT JSON]\n{}", json);

            CoTResult result = parseCoTResult(json);
            TaskPlan plan = convertToTaskPlan(result);

            log.info("📋 [CoT] 分解完成，共 {} 个步骤:", result.getSteps().size());
            for (int i = 0; i < result.getSteps().size(); i++) {
                CoTStep s = result.getSteps().get(i);
                log.info("  {}. {} - {}", i + 1, s.getTitle(), s.getDescription());
            }

            if (traceLogger != null) {
                traceLogger.taskDecomposed("CoT", question, plan.getSteps().size(),
                        plan.getSteps().stream().map(TaskStep::getTitle).toList());
            }

            return plan;

        } catch (Exception e) {
            log.error("❌ [CoT] 分解失败: {}", e.getMessage(), e);
            return createFallbackPlan(question);
        }
    }

    /**
     * 使用 ToT 进行任务分解
     */
    public TaskPlan decomposeWithToT(String question) {
        return decomposeWithToT(question, null);
    }

    public TaskPlan decomposeWithToT(String question, ReActTraceLogger traceLogger) {
        log.info("\n{}\n🧩 [ToT 思维树] 开始多路径任务分解\n{}\n  问题: {}\n{}",
                "═".repeat(60), "═".repeat(60), question, "─".repeat(60));

        String prompt = String.format(TOT_PROMPT, question);

        try {
            log.info("⏳ [ToT] 请求大模型生成多路径分解...");
            long start = System.currentTimeMillis();
            String rawResponse = ChatClient.create(chatModel).prompt()
                    .user(prompt)
                    .call()
                    .content();
            log.info("✅ [ToT] 大模型响应完成，耗时: {}ms", System.currentTimeMillis() - start);

            String json = cleanJson(rawResponse);
            log.debug("📝 [ToT JSON]\n{}", json);

            ToTResult result = parseToTResult(json);
            TaskPlan plan = convertToTaskPlan(result);

            log.info("📋 [ToT] 分解完成，共 {} 个分支:", result.getBranches().size());
            for (ToTBranch branch : result.getBranches()) {
                log.info("  分支 {} [{}] 优先级:{} 信心:{} - {}",
                        branch.getBranchId(), branch.getPerspective(),
                        branch.getPriority(), branch.getConfidence(),
                        branch.getDescription());
            }
            log.info("  推荐分支: {} - {}", result.getRecommendedBranch(), result.getSynthesis());

            if (traceLogger != null) {
                traceLogger.taskDecomposed("ToT", question, plan.getSteps().size(),
                        plan.getSteps().stream().map(TaskStep::getTitle).toList());
            }

            return plan;

        } catch (Exception e) {
            log.error("❌ [ToT] 分解失败: {}", e.getMessage(), e);
            return createFallbackPlan(question);
        }
    }

    // ========== 解析和转换方法（保持不变） ==========

    private String cleanJson(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) json = json.substring(7);
        else if (json.startsWith("```")) json = json.substring(3);
        if (json.endsWith("```")) json = json.substring(0, json.length() - 3);
        return json.trim();
    }

    private CoTResult parseCoTResult(String json) {
        CoTResult result = new CoTResult();
        result.setOriginalQuestion(extractField(json, "originalQuestion"));
        result.setEstimatedSteps(parseInt(extractField(json, "estimatedSteps"), 5));

        String stepsJson = extractArray(json, "steps");
        if (stepsJson != null) {
            String[] stepBlocks = splitJsonArray(stepsJson);
            for (String stepJson : stepBlocks) {
                CoTStep step = new CoTStep();
                step.setStepNumber(parseInt(extractField(stepJson, "stepNumber"), 1));
                step.setTitle(extractField(stepJson, "title"));
                step.setDescription(extractField(stepJson, "description"));
                step.setAction(extractField(stepJson, "action"));
                step.setExpectedOutput(extractField(stepJson, "expectedOutput"));
                result.getSteps().add(step);
            }
        }
        return result;
    }

    private ToTResult parseToTResult(String json) {
        ToTResult result = new ToTResult();
        result.setOriginalQuestion(extractField(json, "originalQuestion"));
        result.setRecommendedBranch(extractField(json, "recommendedBranch"));
        result.setSynthesis(extractField(json, "synthesis"));

        String branchesJson = extractArray(json, "branches");
        if (branchesJson != null) {
            String[] branchBlocks = splitJsonArray(branchesJson);
            for (String branchJson : branchBlocks) {
                ToTBranch branch = new ToTBranch();
                branch.setBranchId(extractField(branchJson, "branchId"));
                branch.setPerspective(extractField(branchJson, "perspective"));
                branch.setDescription(extractField(branchJson, "description"));
                branch.setConfidence(parseFloat(extractField(branchJson, "confidence"), 0.5));
                branch.setPriority(parseInt(extractField(branchJson, "priority"), 99));
                result.getBranches().add(branch);
            }
        }
        return result;
    }

    private TaskPlan convertToTaskPlan(CoTResult result) {
        TaskPlan plan = new TaskPlan();
        plan.setOriginalQuestion(result.getOriginalQuestion());
        plan.setStrategy("CoT");

        for (int i = 0; i < result.getSteps().size(); i++) {
            CoTStep step = result.getSteps().get(i);
            TaskStep taskStep = new TaskStep();
            taskStep.setStepNumber(i + 1);
            taskStep.setTitle(step.getTitle());
            taskStep.setDescription(step.getDescription());
            taskStep.setAction(step.getAction());
            taskStep.setExpectedOutput(step.getExpectedOutput());
            taskStep.setParallel(false);
            plan.getSteps().add(taskStep);
        }
        return plan;
    }

    private TaskPlan convertToTaskPlan(ToTResult result) {
        TaskPlan plan = new TaskPlan();
        plan.setOriginalQuestion(result.getOriginalQuestion());
        plan.setStrategy("ToT");
        plan.setSynthesis(result.getSynthesis());

        List<ToTBranch> sortedBranches = result.getBranches().stream()
                .sorted(java.util.Comparator.comparingInt(ToTBranch::getPriority))
                .collect(Collectors.toList());

        int stepNumber = 1;
        for (ToTBranch branch : sortedBranches) {
            TaskStep step = new TaskStep();
            step.setStepNumber(stepNumber++);
            step.setTitle("[" + branch.getPerspective() + "] " + branch.getBranchId());
            step.setDescription(branch.getDescription());
            step.setParallel(true);
            step.setConfidence(branch.getConfidence());
            step.setPriority(branch.getPriority());
            plan.getSteps().add(step);
        }
        return plan;
    }

    private TaskPlan createFallbackPlan(String question) {
        log.warn("⚠️ [降级计划] 使用简单计划");
        TaskPlan plan = new TaskPlan();
        plan.setOriginalQuestion(question);
        plan.setStrategy("Fallback");

        TaskStep step = new TaskStep();
        step.setStepNumber(1);
        step.setTitle("直接回答");
        step.setDescription("基于现有知识直接回答");
        step.setAction("direct_answer");
        step.setExpectedOutput("答案");
        step.setParallel(false);
        plan.getSteps().add(step);

        return plan;
    }

    // ========== JSON 解析辅助方法 ==========

    private String extractField(String json, String fieldName) {
        String pattern = "\"" + fieldName + "\"\\s*:\\s*\"";
        int startIdx = json.indexOf(pattern);
        if (startIdx < 0) return "";
        startIdx = json.indexOf("\"", startIdx + pattern.length() - 1) + 1;
        int endIdx = findMatchingQuote(json, startIdx);
        if (endIdx < 0) return "";
        return json.substring(startIdx, endIdx).replace("\\\"", "\"");
    }

    private int findMatchingQuote(String json, int startIdx) {
        for (int i = startIdx; i < json.length(); i++) {
            if (json.charAt(i) == '"' && (i == 0 || json.charAt(i - 1) != '\\')) {
                return i;
            }
        }
        return -1;
    }

    private String extractArray(String json, String fieldName) {
        String pattern = "\"" + fieldName + "\"\\s*:\\s*\\[";
        int startIdx = json.indexOf(pattern);
        if (startIdx < 0) return null;
        startIdx = json.indexOf("[", startIdx) + 1;
        int depth = 1;
        for (int i = startIdx; i < json.length() && depth > 0; i++) {
            char c = json.charAt(i);
            if (c == '[') depth++;
            else if (c == ']') depth--;
            if (depth == 0) return json.substring(startIdx, i);
        }
        return null;
    }

    private String[] splitJsonArray(String arrayContent) {
        List<String> blocks = new ArrayList<>();
        int depth = 0;
        int startIdx = 0;
        for (int i = 0; i < arrayContent.length(); i++) {
            char c = arrayContent.charAt(i);
            if (c == '{') {
                if (depth == 0) startIdx = i;
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) blocks.add(arrayContent.substring(startIdx, i + 1));
            }
        }
        return blocks.toArray(new String[0]);
    }

    private int parseInt(String value, int defaultValue) {
        try {
            return value.isEmpty() ? defaultValue : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private double parseFloat(String value, double defaultValue) {
        try {
            return value.isEmpty() ? defaultValue : Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    // ========== 内部数据结构 ==========

    @Data
    public static class CoTResult {
        private String originalQuestion;
        private List<CoTStep> steps = new ArrayList<>();
        private int estimatedSteps;
    }

    @Data
    public static class CoTStep {
        private int stepNumber;
        private String title;
        private String description;
        private String action;
        private List<Integer> dependsOn = new ArrayList<>();
        private String expectedOutput;
    }

    @Data
    public static class ToTResult {
        private String originalQuestion;
        private List<ToTBranch> branches = new ArrayList<>();
        private String recommendedBranch;
        private String synthesis;
    }

    @Data
    public static class ToTBranch {
        private String branchId;
        private String perspective;
        private String description;
        private double confidence;
        private int priority;
    }
}
