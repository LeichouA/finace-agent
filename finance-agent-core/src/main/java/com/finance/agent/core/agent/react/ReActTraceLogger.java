package com.finance.agent.core.agent.react;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ReAct 全流程日志追踪器
 *
 * 记录从用户提问到最终输出的完整链路：
 * 意图识别 → 任务分解 → 规划 → 执行(ReAct循环) → 工具调用 → 反思 → 修正 → 输出
 */
@Slf4j
public class ReActTraceLogger {

    private static final String SEPARATOR = "═".repeat(80);
    private static final String SUB_SEPARATOR = "─".repeat(60);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    /**
     * 追踪ID
     */
    private final String traceId;

    /**
     * 开始时间
     */
    private final long startTime;

    /**
     * 日志条目
     */
    public record LogEntry(LocalDateTime time, String phase, String step, String detail, Map<String, Object> context) {
    }

    private final List<LogEntry> entries = new ArrayList<>();

    public ReActTraceLogger(String traceId) {
        this.traceId = traceId;
        this.startTime = System.currentTimeMillis();
    }

    /**
     * 记录阶段开始
     */
    public void phaseStart(String phase, String description) {
        String msg = buildPhaseMessage(phase, description, "▶ START");
        log.info("\n{}\n{}\n{}", SEPARATOR, msg, SEPARATOR);
        entries.add(new LogEntry(LocalDateTime.now(), phase, "START", description, null));
    }

    /**
     * 记录阶段结束
     */
    public void phaseEnd(String phase, String result) {
        String msg = buildPhaseMessage(phase, result, "✓ END");
        log.info("\n{}\n{}\n{}", SEPARATOR, msg, SEPARATOR);
        entries.add(new LogEntry(LocalDateTime.now(), phase, "END", result, null));
    }

    /**
     * 记录意图识别
     */
    public void intentRecognized(String rawInput, String detectedIntent, double confidence, List<String> keywords) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n🔍 [意图识别]\n");
        sb.append("  原始输入: ").append(truncate(rawInput, 100)).append("\n");
        sb.append("  识别意图: ").append(detectedIntent).append("\n");
        sb.append("  置信度:   ").append(String.format("%.2f%%", confidence * 100)).append("\n");
        sb.append("  关键词:   ").append(String.join(", ", keywords)).append("\n");
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "INTENT", "RECOGNIZED",
                detectedIntent, Map.of("input", rawInput, "confidence", confidence)));
    }

    /**
     * 记录任务分解
     */
    public void taskDecomposed(String strategy, String originalQuestion, int stepCount, List<String> steps) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n🧩 [任务分解] 策略: ").append(strategy).append("\n");
        sb.append("  原始问题: ").append(truncate(originalQuestion, 100)).append("\n");
        sb.append("  分解步骤数: ").append(stepCount).append("\n");
        sb.append("  步骤详情:\n");
        for (int i = 0; i < steps.size(); i++) {
            sb.append("    ").append(i + 1).append(". ").append(steps.get(i)).append("\n");
        }
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "DECOMPOSITION", "COMPLETED",
                strategy + ": " + stepCount + " steps",
                Map.of("strategy", strategy, "stepCount", stepCount)));
    }

    /**
     * 记录 ReAct 循环 - 思考步
     */
    public void reactThought(int stepNumber, String thought) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n💭 [ReAct 思考] 步骤 #").append(stepNumber).append("\n");
        sb.append(SUB_SEPARATOR).append("\n");
        sb.append(thought).append("\n");
        sb.append(SUB_SEPARATOR);
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "REACT", "THOUGHT",
                thought, Map.of("stepNumber", stepNumber)));
    }

    /**
     * 记录 ReAct 循环 - 行动步
     */
    public void reactAction(int stepNumber, String toolName, Map<String, Object> params) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n🔧 [ReAct 行动] 步骤 #").append(stepNumber).append("\n");
        sb.append("  工具名称: ").append(toolName).append("\n");
        sb.append("  工具参数: ").append(params != null ? params.toString() : "无").append("\n");
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "REACT", "ACTION",
                toolName, Map.of("stepNumber", stepNumber, "tool", toolName, "params", params)));
    }

    /**
     * 记录 ReAct 循环 - 观察步
     */
    public void reactObservation(int stepNumber, long elapsedMs, boolean success, String observation) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n👁️ [ReAct 观察] 步骤 #").append(stepNumber).append("\n");
        sb.append("  执行状态: ").append(success ? "✅ 成功" : "❌ 失败").append("\n");
        sb.append("  执行耗时: ").append(elapsedMs).append("ms\n");
        sb.append("  返回结果: ").append(truncate(observation, 300)).append("\n");
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "REACT", "OBSERVATION",
                (success ? "SUCCESS" : "FAILED") + " in " + elapsedMs + "ms",
                Map.of("stepNumber", stepNumber, "success", success, "elapsedMs", elapsedMs)));
    }

    /**
     * 记录工具调用详情
     */
    public void toolCallDetail(String toolName, Map<String, Object> input, String output, long elapsedMs, boolean success) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n📦 [工具调用详情]\n");
        sb.append(SUB_SEPARATOR).append("\n");
        sb.append("  工具:     ").append(toolName).append("\n");
        sb.append("  输入参数:\n");
        if (input != null) {
            input.forEach((k, v) -> sb.append("    ").append(k).append(": ").append(v).append("\n"));
        }
        sb.append("  输出结果: ").append(truncate(output, 500)).append("\n");
        sb.append("  耗时:     ").append(elapsedMs).append("ms\n");
        sb.append("  状态:     ").append(success ? "✅ 成功" : "❌ 失败").append("\n");
        sb.append(SUB_SEPARATOR);
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "TOOL", "CALLED",
                toolName + " (" + elapsedMs + "ms)",
                Map.of("tool", toolName, "input", input, "success", success)));
    }

    /**
     * 记录上下文记忆
     */
    public void contextMemory(String sessionId, int messageCount, List<String> recentMessages) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n🧠 [上下文记忆]\n");
        sb.append("  会话ID:   ").append(sessionId).append("\n");
        sb.append("  消息数量: ").append(messageCount).append("\n");
        sb.append("  最近消息:\n");
        for (int i = 0; i < Math.min(3, recentMessages.size()); i++) {
            sb.append("    ").append(i + 1).append(". ").append(truncate(recentMessages.get(i), 80)).append("\n");
        }
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "MEMORY", "SNAPSHOT",
                sessionId + " (" + messageCount + " messages)",
                Map.of("sessionId", sessionId, "messageCount", messageCount)));
    }

    /**
     * 记录反思评估
     */
    public void reflectionEvaluate(int round, int score, boolean passed, List<String> strengths,
                                    List<String> weaknesses, List<String> missingInfo, List<String> errors) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n🔍 [自我反思] 第 ").append(round).append(" 轮\n");
        sb.append(SUB_SEPARATOR).append("\n");
        sb.append("  评分:     ").append(score).append("/100\n");
        sb.append("  是否通过: ").append(passed ? "✅ 通过" : "❌ 未通过").append("\n");

        if (!strengths.isEmpty()) {
            sb.append("  优点:\n");
            strengths.forEach(s -> sb.append("    + ").append(s).append("\n"));
        }
        if (!weaknesses.isEmpty()) {
            sb.append("  不足:\n");
            weaknesses.forEach(w -> sb.append("    - ").append(w).append("\n"));
        }
        if (!missingInfo.isEmpty()) {
            sb.append("  缺失信息:\n");
            missingInfo.forEach(m -> sb.append("    ? ").append(m).append("\n"));
        }
        if (!errors.isEmpty()) {
            sb.append("  发现的错误:\n");
            errors.forEach(e -> sb.append("    ✖ ").append(e).append("\n"));
        }
        sb.append(SUB_SEPARATOR);
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "REFLECTION", "EVALUATED",
                "Score: " + score + ", Passed: " + passed,
                Map.of("round", round, "score", score, "passed", passed)));
    }

    /**
     * 记录修正计划
     */
    public void planRevision(int revisionCount, List<String> newSteps) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n🔄 [计划修正] 第 ").append(revisionCount).append(" 次修正\n");
        sb.append("  新增步骤:\n");
        for (int i = 0; i < newSteps.size(); i++) {
            sb.append("    ").append(i + 1).append(". ").append(newSteps.get(i)).append("\n");
        }
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "REVISION", "CREATED",
                revisionCount + " revisions, " + newSteps.size() + " new steps",
                Map.of("revisionCount", revisionCount, "newSteps", newSteps.size())));
    }

    /**
     * 记录最终输出
     */
    public void finalOutput(String finalAnswer, int totalSteps, int toolCalls, int reflectionRounds, long totalElapsedMs) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append(SEPARATOR).append("\n");
        sb.append("              ✅ 最终输出\n");
        sb.append(SEPARATOR).append("\n");
        sb.append("  思考步数:    ").append(totalSteps).append("\n");
        sb.append("  工具调用:    ").append(toolCalls).append(" 次\n");
        sb.append("  反思轮次:    ").append(reflectionRounds).append("\n");
        sb.append("  总耗时:      ").append(totalElapsedMs).append("ms (").append(String.format("%.2f", totalElapsedMs / 1000.0)).append("秒)\n");
        sb.append(SUB_SEPARATOR).append("\n");
        sb.append("  答案摘要:\n").append(truncate(finalAnswer, 500)).append("\n");
        sb.append(SEPARATOR);
        log.info(sb.toString());
        entries.add(new LogEntry(LocalDateTime.now(), "OUTPUT", "FINAL",
                "Completed in " + totalElapsedMs + "ms",
                Map.of("steps", totalSteps, "toolCalls", toolCalls,
                        "reflections", reflectionRounds, "elapsedMs", totalElapsedMs)));
    }

    /**
     * 记录异常
     */
    public void error(String phase, String message, Throwable cause) {
        log.error("\n❌ [异常] 阶段: {}\n  消息: {}\n  详情: {}",
                phase, message, cause != null ? cause.getMessage() : "无", cause);
        entries.add(new LogEntry(LocalDateTime.now(), "ERROR", phase,
                message, Map.of("cause", cause != null ? cause.getMessage() : "unknown")));
    }

    /**
     * 打印执行摘要
     */
    public void printSummary() {
        long elapsed = System.currentTimeMillis() - startTime;
        long intentCount = entries.stream().filter(e -> "INTENT".equals(e.phase())).count();
        long reactCount = entries.stream().filter(e -> "REACT".equals(e.phase())).count();
        long toolCount = entries.stream().filter(e -> "TOOL".equals(e.phase())).count();
        long reflectionCount = entries.stream().filter(e -> "REFLECTION".equals(e.phase())).count();

        StringBuilder sb = new StringBuilder();
        sb.append("\n");
        sb.append("╔").append("═".repeat(78)).append("╗\n");
        sb.append("║").append(padCenter("📊 ReAct 执行摘要", 78)).append("║\n");
        sb.append("╠").append("═".repeat(78)).append("╣\n");
        sb.append("║").append(padRight("  追踪ID:", 38)).append(padLeft(String.valueOf(traceId), 40)).append("║\n");
        sb.append("║").append(padRight("  总耗时:", 38)).append(padLeft(elapsed + "ms (" + String.format("%.2f秒", elapsed / 1000.0), 40)).append("║\n");
        sb.append("║").append(padRight("  意图识别:", 38)).append(padLeft(String.valueOf(intentCount) + " 次", 40)).append("║\n");
        sb.append("║").append(padRight("  ReAct循环:", 38)).append(padLeft(String.valueOf(reactCount / 3) + " 轮", 40)).append("║\n");
        sb.append("║").append(padRight("  工具调用:", 38)).append(padLeft(String.valueOf(toolCount) + " 次", 40)).append("║\n");
        sb.append("║").append(padRight("  自我反思:", 38)).append(padLeft(String.valueOf(reflectionCount) + " 轮", 40)).append("║\n");
        sb.append("║").append(padRight("  日志条目:", 38)).append(padLeft(String.valueOf(entries.size()) + " 条", 40)).append("║\n");
        sb.append("╚").append("═".repeat(78)).append("╝");
        log.info(sb.toString());
    }

    /**
     * 获取完整日志
     */
    public List<LogEntry> getEntries() {
        return List.copyOf(entries);
    }

    // ========== 辅助方法 ==========

    private String buildPhaseMessage(String phase, String description, String status) {
        return String.format("  [%s] %s | %s | %s  ",
                status,
                now(),
                phase,
                description);
    }

    private String now() {
        return LocalDateTime.now().format(TIME_FMT);
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...(truncated)";
    }

    private String padRight(String s, int n) {
        return String.format("%-" + n + "s", s);
    }

    private String padLeft(String s, int n) {
        return String.format("%" + n + "s", s);
    }

    private String padCenter(String s, int n) {
        if (s.length() >= n) return s.substring(0, n);
        int padding = (n - s.length()) / 2;
        return " ".repeat(padding) + s + " ".repeat(n - s.length() - padding);
    }
}
