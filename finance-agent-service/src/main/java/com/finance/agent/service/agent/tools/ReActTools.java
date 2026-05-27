package com.finance.agent.service.agent.tools;

import com.finance.agent.core.agent.react.*;
import com.finance.agent.service.mapper.VendorRawBillMapper;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * ReAct 复杂问题求解工具
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReActTools {

    private final ReActOrchestrator reactOrchestrator;
    private final VendorAnalysisTools vendorAnalysisTools;
    private final VendorRawBillMapper vendorRawBillMapper;

    @Tool(description = "复杂问题求解器。使用ReAct框架解决复杂的、多步骤的分析问题。参数：question-复杂问题描述，strategy-分解策略(AUTO/CoT/ToT/NONE)")
    public Map<String, Object> solveComplexProblem(String question, String strategy) {
        String traceId = java.util.UUID.randomUUID().toString().substring(0, 8);
        ReActTraceLogger traceLogger = new ReActTraceLogger(traceId);

        log.info("\n╔{}\n║ 🎯 [ReActTools] 复杂问题求解\n╚{}\n  TraceID: {}\n  问题: {}\n  策略: {}\n",
                "═".repeat(70), "═".repeat(70), traceId, question, strategy);

        traceLogger.phaseStart("REACT_TOOLS", "求解: " + question);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("question", question);
        result.put("traceId", traceId);

        try {
            // 构建工具执行器（带日志）
            Function<ToolCall, ToolResult> toolExecutor = buildToolExecutor(traceLogger);

            // 构建工具描述
            String toolsDesc = buildToolsDescription();

            // 解析策略
            ReActOrchestrator.DecompositionStrategy strat = parseStrategy(strategy);

            log.info("📋 [工具配置] 可用工具:\n{}", toolsDesc);

            // 执行求解
            ReActResult reactResult = reactOrchestrator.solve(
                    question, toolExecutor, toolsDesc, strat, traceLogger);

            result.put("finalAnswer", reactResult.getFinalAnswer());
            result.put("success_conclusion", reactResult.isSuccess());
            result.put("thoughtCount", reactResult.getThoughtCount());
            result.put("toolCallCount", reactResult.getToolCallCount());
            result.put("elapsedMs", reactResult.getTotalElapsedMs());
            result.put("markdownReport", reactResult.getMarkdownReport());
            result.put("traceSummary", buildTraceSummary(reactResult));

            traceLogger.phaseEnd("REACT_TOOLS", "求解完成");
            traceLogger.printSummary();

        } catch (Exception e) {
            log.error("❌ [ReActTools] 求解失败", e);
            traceLogger.error("SOLVE", e.getMessage(), e);
            traceLogger.printSummary();
            result.put("success", false);
            result.put("error", e.getMessage());
        }

        return result;
    }

    /**
     * 构建工具执行器（带详细日志）
     */
    private Function<ToolCall, ToolResult> buildToolExecutor(ReActTraceLogger traceLogger) {
        return toolCall -> {
            String toolName = toolCall.getToolName();
            Map<String, Object> input = toolCall.getInput();

            log.info("\n📦 [工具执行] 调用: {}", toolName);
            log.info("  参数: {}", input);

            long start = System.currentTimeMillis();
            try {
                ToolResult toolResult = switch (toolName) {
                    case "getSupplierSummary" -> {
                        String costPeriod = safeString(input, "costPeriod", "");
                        yield toJsonResult(vendorAnalysisTools.getSupplierSummary(costPeriod));
                    }
                    case "getGrossProfitAnalysis" -> {
                        String costPeriod = safeString(input, "costPeriod", "");
                        yield toJsonResult(vendorAnalysisTools.getGrossProfitAnalysis(costPeriod));
                    }
                    case "getHalfMonthGrossProfitComparison" -> {
                        String costPeriod = safeString(input, "costPeriod", "");
                        yield toJsonResult(vendorAnalysisTools.getHalfMonthGrossProfitComparison(costPeriod));
                    }
                    case "getSupplierHalfMonthGrossProfitDetail" -> {
                        String costPeriod = safeString(input, "costPeriod", "");
                        String supplierId = safeString(input, "supplierId", "");
                        yield toJsonResult(vendorAnalysisTools.getSupplierHalfMonthGrossProfitDetail(costPeriod, supplierId));
                    }
                    case "getMedicineRanking" -> {
                        String costPeriod = safeString(input, "costPeriod", "");
                        String topN = safeString(input, "topN", "10");
                        yield toJsonResult(vendorAnalysisTools.getMedicineRanking(costPeriod, topN));
                    }
                    case "getTopGrossProfitChangeSuppliers" -> {
                        String costPeriod = safeString(input, "costPeriod", "");
                        String topN = safeString(input, "topN", "10");
                        yield toJsonResult(vendorAnalysisTools.getTopGrossProfitChangeSuppliers(costPeriod, topN));
                    }
                    case "getAvailablePeriods" ->
                            toJsonResult(vendorAnalysisTools.getAvailablePeriods());
                    default -> ToolResult.error("未知工具: " + toolName);
                };

                long elapsed = System.currentTimeMillis() - start;
                log.info("✅ [工具执行] {} 完成，耗时: {}ms, 成功: {}",
                        toolName, elapsed, toolResult.isSuccess());

                if (traceLogger != null) {
                    traceLogger.toolCallDetail(toolName, input, toolResult.getOutput(),
                            elapsed, toolResult.isSuccess());
                }

                return toolResult;

            } catch (Exception e) {
                long elapsed = System.currentTimeMillis() - start;
                log.error("❌ [工具执行] {} 异常，耗时: {}ms", toolName, elapsed, e);
                return ToolResult.error("工具执行异常: " + e.getMessage());
            }
        };
    }

    /**
     * 安全获取字符串
     */
    private String safeString(Map<String, Object> input, String key, String defaultValue) {
        if (input == null) return defaultValue;
        Object val = input.get(key);
        return val != null ? val.toString() : defaultValue;
    }

    private String buildToolsDescription() {
        return """
            可用工具：
            1. getSupplierSummary(costPeriod) - 获取供应商销售汇总
            2. getGrossProfitAnalysis(costPeriod) - 获取成本毛利分析
            3. getHalfMonthGrossProfitComparison(costPeriod) - 获取半月毛利对比分析
            4. getSupplierHalfMonthGrossProfitDetail(costPeriod, supplierId) - 获取供应商半月毛利详情
            5. getMedicineRanking(costPeriod, topN) - 获取药材销售排名
            6. getTopGrossProfitChangeSuppliers(costPeriod, topN) - 获取毛利变化TOP供应商
            7. getAvailablePeriods() - 获取可用账期列表
            """;
    }

    private ReActOrchestrator.DecompositionStrategy parseStrategy(String strategy) {
        if (strategy == null || strategy.isEmpty()) {
            return ReActOrchestrator.DecompositionStrategy.AUTO;
        }
        try {
            return ReActOrchestrator.DecompositionStrategy.valueOf(strategy.toUpperCase());
        } catch (IllegalArgumentException e) {
            return ReActOrchestrator.DecompositionStrategy.AUTO;
        }
    }

    private ToolResult toJsonResult(Map<String, Object> data) {
        if (data == null) return ToolResult.error("工具返回空");

        Object successObj = data.get("success");
        boolean success = successObj == null || (successObj instanceof Boolean && (Boolean) successObj);
        if (!success) {
            return ToolResult.error("工具执行失败: " + data.get("error"));
        }

        String message = (String) data.get("message");
        return ToolResult.success(message != null ? message : data.toString());
    }

    private String buildTraceSummary(ReActResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("执行轨迹:\n");

        for (ReActTrace trace : result.getTraces()) {
            switch (trace.getStepType()) {
                case THOUGHT ->
                        sb.append("  💭 思考: ").append(truncate(trace.getThought(), 100)).append("\n");
                case ACTION ->
                        sb.append("  🔧 行动: ").append(trace.getAction()).append("\n");
                case OBSERVATION ->
                        sb.append("  👁️ 观察: ").append(truncate(trace.getObservation(), 80)).append("\n");
                case FINAL_ANSWER ->
                        sb.append("  ✅ 结论: ").append(truncate(trace.getThought(), 100)).append("\n");
                default -> {
                }
            }
        }

        return sb.toString();
    }

    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        return text.length() <= maxLength ? text : text.substring(0, maxLength) + "...";
    }
}
