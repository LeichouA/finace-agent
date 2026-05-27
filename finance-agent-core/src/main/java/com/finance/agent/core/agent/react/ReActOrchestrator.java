package com.finance.agent.core.agent.react;

import org.springframework.ai.chat.model.ChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * ReAct 复杂问题求解器
 *
 * 整合三大核心能力：
 * 1. 任务分解 (CoT/ToT) - 将复杂问题拆解为可执行步骤
 * 2. ReAct 循环 (Reason + Act) - 逐步推理并执行
 * 3. 自我反思 (Reflection) - 评估结果并修正
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReActOrchestrator {

    private final TaskDecompositionEngine taskDecomposition;
    private final ReActAgent reactAgent;
    private final SelfReflection selfReflection;
    private final ChatModel chatModel;

    /**
     * 最大反思重试次数
     */
    private static final int MAX_REFLECTION_RETRIES = 2;

    /**
     * 解决复杂问题
     */
    public ReActResult solve(String question,
                             Function<ToolCall, ToolResult> toolExecutor,
                             String toolsDesc) {
        return solve(question, toolExecutor, toolsDesc, DecompositionStrategy.AUTO, null);
    }

    /**
     * 解决复杂问题（指定分解策略，带日志追踪）
     */
    public ReActResult solve(String question,
                             Function<ToolCall, ToolResult> toolExecutor,
                             String toolsDesc,
                             DecompositionStrategy strategy,
                             ReActTraceLogger traceLogger) {

        String traceId = traceLogger != null ? "provided" : UUID.randomUUID().toString().substring(0, 8);
        if (traceLogger == null) {
            traceLogger = new ReActTraceLogger(traceId);
        }

        log.info("\n╔{}\n║ 🎯 ReActOrchestrator 求解开始\n╚{}\n  TraceID: {}\n  问题: {}\n  策略: {}\n",
                "═".repeat(75), "═".repeat(75), traceId, question, strategy);

        traceLogger.phaseStart("ORCHESTRATION", "开始求解: " + question);

        try {
            // ========== Phase 1: 意图分析 ==========
            traceLogger.phaseStart("INTENT_ANALYSIS", "分析用户意图");
            double complexity = estimateComplexity(question);
            DecompositionStrategy actualStrategy = strategy;

            if (strategy == DecompositionStrategy.AUTO) {
                actualStrategy = complexity > 0.6 ? DecompositionStrategy.ToT : DecompositionStrategy.CoT;
                log.info("📊 [意图分析] 问题复杂度评分: {} → 自动选择策略: {}", complexity, actualStrategy);
            } else {
                log.info("📊 [意图分析] 使用指定策略: {} (复杂度: {})", strategy, complexity);
            }
            traceLogger.phaseEnd("INTENT_ANALYSIS", "策略: " + actualStrategy + ", 复杂度: " + complexity);

            // ========== Phase 2: 任务分解 ==========
            traceLogger.phaseStart("TASK_DECOMPOSITION", "使用 " + actualStrategy + " 分解任务");
            TaskPlan plan = decomposeTask(question, actualStrategy, traceLogger);
            log.info("📋 [任务分解] 计划摘要:\n{}", plan.generateSummary());
            traceLogger.phaseEnd("TASK_DECOMPOSITION", plan.getSteps().size() + " 个步骤");

            // ========== Phase 3: ReAct 执行循环 ==========
            traceLogger.phaseStart("REACT_EXECUTION", "开始 ReAct 推理循环");
            ReActResult currentResult = reactAgent.execute(question);
            traceLogger.phaseEnd("REACT_EXECUTION", "完成, 成功: " + currentResult.isSuccess());

            // ========== Phase 4: 自我反思 ==========
            traceLogger.phaseStart("SELF_REFLECTION", "评估答案质量");
            int reflectionRounds = 0;

            // 检查 finalAnswer 是否为空，如果为空则跳过反思
            if (currentResult.getFinalAnswer() == null || currentResult.getFinalAnswer().trim().isEmpty()) {
                log.warn("⚠️ [自我反思] 最终答案为，跳过反思阶段");
                traceLogger.phaseEnd("SELF_REFLECTION", "跳过 - 答案为空");
            } else {
                for (int retry = 0; retry <= MAX_REFLECTION_RETRIES; retry++) {
                    log.info("\n🔍 [自我反思] 第 {}/{} 轮", retry + 1, MAX_REFLECTION_RETRIES + 1);

                    SelfReflection.ReflectionResult reflection = selfReflection.evaluate(
                            question,
                            currentResult.getFinalAnswer(),
                            currentResult.generateMarkdownReport());

                    traceLogger.reflectionEvaluate(
                            retry + 1,
                            reflection.getScore(),
                            reflection.isPassed(),
                            reflection.getStrengths(),
                            reflection.getWeaknesses(),
                            reflection.getMissingInfo(),
                            reflection.getErrors());

                    // 通过或达到最大重试
                    if (reflection.isPassed() || retry >= MAX_REFLECTION_RETRIES) {
                        if (!reflection.isPassed()) {
                            log.info("⚠️ [自我反思] 达到最大反思次数，返回当前最佳结果");
                        } else {
                            log.info("✅ [自我反思] 评估通过!");
                        }
                        break;
                    }

                    // 需要重新执行
                    if (reflection.isNeedsReExecution()) {
                        reflectionRounds++;
                        log.info("\n🔄 [自我反思] 执行修正，第 {} 次反思", retry + 1);

                        SelfReflection.RevisedPlan revisedPlan = selfReflection.generateRevisedPlan(
                                question, plan.generateSummary(), reflection);

                        mergeRevisedPlan(plan, revisedPlan);

                        // 记录修正计划
                        traceLogger.planRevision(reflectionRounds,
                                revisedPlan.getSteps().stream()
                                        .map(s -> s.getTitle() + ": " + s.getAction())
                                        .toList());

                        log.info("🚀 [修正执行] 重新执行 ReAct 循环...");
                        currentResult = reactAgent.execute(
                                question + "\n\n修正要求: " + reflection.getImprovementPlan());
                    }
                }
            }

            traceLogger.phaseEnd("SELF_REFLECTION", "完成, 反思轮次: " + reflectionRounds);

            // ========== Phase 5: 最终输出 ==========
            if (currentResult != null) {
                currentResult.setThoughtCount((int) currentResult.getTraces().stream()
                        .filter(t -> t.getStepType() == ReActTrace.StepType.THOUGHT).count());
                currentResult.setToolCallCount((int) currentResult.getTraces().stream()
                        .filter(t -> t.getStepType() == ReActTrace.StepType.ACTION).count());
                currentResult.setMarkdownReport(currentResult.generateMarkdownReport());

                traceLogger.finalOutput(
                        currentResult.getFinalAnswer(),
                        currentResult.getThoughtCount(),
                        currentResult.getToolCallCount(),
                        reflectionRounds,
                        currentResult.getTotalElapsedMs());
            }

            traceLogger.phaseEnd("ORCHESTRATION", "求解完成");
            traceLogger.printSummary();

            return currentResult;

        } catch (Exception e) {
            log.error("❌ [ReActOrchestrator] 求解异常", e);
            traceLogger.error("ORCHESTRATION", e.getMessage(), e);
            traceLogger.printSummary();
            throw e;
        }
    }

    /**
     * 分解任务
     */
    private TaskPlan decomposeTask(String question, DecompositionStrategy strategy, ReActTraceLogger traceLogger) {
        return switch (strategy) {
            case CoT -> {
                log.info("🧩 [CoT分解] 使用思维链策略...");
                yield taskDecomposition.decomposeWithCoT(question);
            }
            case ToT -> {
                log.info("🧩 [ToT分解] 使用思维树策略...");
                yield taskDecomposition.decomposeWithToT(question);
            }
            case NONE -> createSimplePlan(question);
            default -> taskDecomposition.decomposeWithCoT(question);
        };
    }

    /**
     * 合并修正计划
     */
    private void mergeRevisedPlan(TaskPlan originalPlan, SelfReflection.RevisedPlan revisedPlan) {
        if (revisedPlan == null || revisedPlan.getSteps().isEmpty()) {
            return;
        }

        log.info("📝 [合并修正] 原计划 {} 步，新增 {} 步",
                originalPlan.getSteps().size(), revisedPlan.getSteps().size());

        int nextStepNumber = originalPlan.getSteps().size() + 1;
        for (SelfReflection.RevisedPlan.RevisedStep step : revisedPlan.getSteps()) {
            TaskStep taskStep = new TaskStep();
            taskStep.setStepNumber(nextStepNumber++);
            taskStep.setTitle("[修正] " + step.getTitle());
            taskStep.setAction(step.getAction());
            taskStep.setDescription(step.getReason());
            taskStep.setParallel(false);
            originalPlan.getSteps().add(taskStep);
        }
    }

    /**
     * 创建简单计划
     */
    private TaskPlan createSimplePlan(String question) {
        TaskPlan plan = new TaskPlan();
        plan.setOriginalQuestion(question);
        plan.setStrategy("Simple");

        TaskStep step = new TaskStep();
        step.setStepNumber(1);
        step.setTitle("直接回答");
        step.setDescription("基于现有知识直接回答问题");
        step.setAction("direct_answer");
        step.setExpectedOutput("答案");
        step.setParallel(false);
        plan.getSteps().add(step);

        return plan;
    }

    /**
     * 估算问题复杂度
     */
    private double estimateComplexity(String question) {
        double score = 0.0;

        String[] complexKeywords = {"分析", "对比", "趋势", "原因", "建议", "优化", "方案", "规划"};
        for (String keyword : complexKeywords) {
            if (question.contains(keyword)) {
                score += 0.15;
            }
        }

        if (question.length() > 50) score += 0.2;
        if (question.length() > 100) score += 0.1;

        if (question.contains("和") || question.contains("与") || question.contains("、")) {
            score += 0.2;
        }
        if (question.contains("？") || question.contains("?")) {
            long questionMarks = question.chars().filter(c -> c == '？' || c == '?').count();
            if (questionMarks > 1) score += 0.2;
        }

        return Math.min(score, 1.0);
    }

    /**
     * 分解策略枚举
     */
    public enum DecompositionStrategy {
        AUTO,  // 自动选择
        CoT,   // 思维链（线性分解）
        ToT,   // 思维树（多路径探索）
        NONE   // 不分解，直接回答
    }
}
