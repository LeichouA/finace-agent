package com.finance.agent.core.workflow.action;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.reflection.ReflectionResult;
import com.finance.agent.core.reflection.VoucherReflectionAgent;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 凭证反思动作
 *
 * 使用 LLM 对生成的凭证分录进行自我审查：
 * 1. 构造反思 prompt，将分录信息传给反思 Agent
 * 2. 解析反思结果
 * 3. 如果通过 → REFLECTION_PASSED
 * 4. 如果不通过且未超最大轮次 → REFLECTION_FAILED（回到修正）
 * 5. 如果不通过且已达最大轮次 → REFLECTION_PASSED（强制通过，记录警告）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherReflectionAction extends BaseWorkflowAction {

    private final VoucherReflectionAgent reflectionAgent;
    private final ObjectMapper objectMapper;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        ctx.setReflectionRound(ctx.getReflectionRound() + 1);
        updateProgress(ctx, "AI反思审查(第" + ctx.getReflectionRound() + "轮)");

        log.info("========== 开始反思审查 ==========");
        log.info("反思轮次: {}/{}", ctx.getReflectionRound(), ctx.getMaxReflectionRounds());

        try {
            // 构造反思输入
            String reflectionInput = buildReflectionInput(ctx);

            // 调用反思 Agent
            long startTime = System.currentTimeMillis();
            String reflectionOutput = reflectionAgent.reflect(reflectionInput);
            long elapsed = System.currentTimeMillis() - startTime;

            log.info("反思Agent返回 (耗时{}ms): {}", elapsed, reflectionOutput);

            // 解析反思结果
            ReflectionResult result = parseReflectionResult(reflectionOutput, ctx.getReflectionRound(), elapsed);

            // 记录到上下文
            ctx.setReflectionScore(result.getScore());
            ctx.setReflectionPassed(result.isPassed());
            ctx.setReflectionSuggestion(result.getSuggestion());

            if (result.getIssues() != null && !result.getIssues().isEmpty()) {
                ctx.setReflectionIssuesJson(objectMapper.writeValueAsString(result.getIssues()));
            }

            // 记录反思历史
            String historyEntry = String.format("第%d轮: score=%d, passed=%s, issues=%d",
                result.getRound(), result.getScore(), result.isPassed(),
                result.getIssues() != null ? result.getIssues().size() : 0);
            if (ctx.getReflectionHistory() == null) {
                ctx.setReflectionHistory(new ArrayList<>());
            }
            ctx.getReflectionHistory().add(historyEntry);

            log.info("反思结果: score={}, passed={}, criticalIssues={}",
                result.getScore(), result.isPassed(), result.hasCriticalIssues());

            // 如果反思修正了分录，更新上下文
            if (result.getRevisedOutput() != null && !result.getRevisedOutput().isEmpty()) {
                ctx.setEntriesJson(result.getRevisedOutput());
                log.info("反思Agent提供了修正后的分录");
            }

            saveWorkflowContext(context, ctx);

            if (result.isPassed()) {
                log.info("反思通过！");
                sendEvent(context, WorkflowEvent.REFLECTION_PASSED);
            } else if (ctx.getReflectionRound() >= ctx.getMaxReflectionRounds()) {
                // 已达最大轮次，强制通过但记录警告
                log.warn("已达最大反思轮次({})，强制通过。最终得分: {}",
                    ctx.getMaxReflectionRounds(), result.getScore());
                ctx.setReflectionPassed(true);
                ctx.setReflectionSuggestion("警告：已达最大反思轮次，仍有以下问题未解决：" + result.getSuggestion());
                saveWorkflowContext(context, ctx);
                sendEvent(context, WorkflowEvent.REFLECTION_PASSED);
            } else {
                log.info("反思未通过，需要修正（当前第{}轮）", ctx.getReflectionRound());
                sendEvent(context, WorkflowEvent.REFLECTION_FAILED);
            }

        } catch (Exception e) {
            log.error("反思过程异常，跳过反思继续流程", e);
            // 反思异常不阻塞主流程，标记为通过
            ctx.setReflectionPassed(true);
            ctx.setReflectionSuggestion("反思异常: " + e.getMessage());
            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.REFLECTION_PASSED);
        }
    }

    /**
     * 构造反思输入
     */
    private String buildReflectionInput(WorkflowContext ctx) {
        StringBuilder sb = new StringBuilder();

        sb.append("## 用户原始需求\n");
        sb.append(ctx.getUserInput()).append("\n\n");

        sb.append("## 识别的意图\n");
        sb.append(ctx.getIntent()).append("\n\n");

        sb.append("## 提取的信息\n");
        sb.append("- 金额: ").append(ctx.getAmount()).append("\n");
        sb.append("- 往来方: ").append(ctx.getCounterparty()).append("\n");
        sb.append("- 摘要: ").append(ctx.getSummary()).append("\n");
        sb.append("- 模板: ").append(ctx.getTemplateName()).append("\n\n");

        sb.append("## 生成的分录\n");
        sb.append(ctx.getEntriesJson()).append("\n\n");

        sb.append("## 借贷合计\n");
        sb.append("- 借方: ").append(ctx.getDebitTotal()).append("\n");
        sb.append("- 贷方: ").append(ctx.getCreditTotal()).append("\n\n");

        // 如果有之前的反思建议，一并传入
        if (ctx.getReflectionRound() > 1 && ctx.getReflectionSuggestion() != null) {
            sb.append("## 上一轮反思意见\n");
            sb.append(ctx.getReflectionSuggestion()).append("\n\n");
            sb.append("请结合上一轮反思意见，重新审查分录是否已经改进。\n");
        }

        return sb.toString();
    }

    /**
     * 解析反思结果 JSON
     */
    private ReflectionResult parseReflectionResult(String output, int round, long elapsed) {
        try {
            // 提取 JSON（可能被 markdown 代码块包裹）
            String json = extractJson(output);
            JsonNode root = objectMapper.readTree(json);

            boolean passed = root.path("passed").asBoolean(false);
            int score = root.path("score").asInt(0);
            String suggestion = root.path("suggestion").asText("");

            // 解析修正后的分录
            String revisedOutput = null;
            JsonNode revisedEntries = root.path("revisedEntries");
            if (revisedEntries != null && !revisedEntries.isNull() && !revisedEntries.isMissingNode()) {
                revisedOutput = objectMapper.writeValueAsString(revisedEntries);
            }

            // 解析问题列表
            List<ReflectionResult.Issue> issues = new ArrayList<>();
            JsonNode issuesNode = root.path("issues");
            if (issuesNode.isArray()) {
                for (JsonNode issueNode : issuesNode) {
                    ReflectionResult.Issue issue = ReflectionResult.Issue.builder()
                        .severity(parseSeverity(issueNode.path("severity").asText("INFO")))
                        .category(issueNode.path("category").asText(""))
                        .description(issueNode.path("description").asText(""))
                        .fix(issueNode.path("fix").asText(""))
                        .build();
                    issues.add(issue);
                }
            }

            return ReflectionResult.builder()
                .passed(passed)
                .score(score)
                .round(round)
                .issues(issues)
                .suggestion(suggestion)
                .revisedOutput(revisedOutput)
                .originalOutput(output)
                .elapsedMs(elapsed)
                .build();

        } catch (Exception e) {
            log.warn("解析反思结果失败，标记为通过: {}", e.getMessage());
            return ReflectionResult.builder()
                .passed(true)
                .score(60)
                .round(round)
                .suggestion("反思结果解析失败: " + e.getMessage())
                .originalOutput(output)
                .elapsedMs(elapsed)
                .build();
        }
    }

    /**
     * 从可能包含 markdown 的文本中提取 JSON
     */
    private String extractJson(String text) {
        // 去除 markdown 代码块标记
        String trimmed = text.trim();

        // ```json ... ``` 格式
        if (trimmed.contains("```json")) {
            int start = trimmed.indexOf("```json") + 7;
            int end = trimmed.indexOf("```", start);
            if (end > start) {
                return trimmed.substring(start, end).trim();
            }
        }

        // ``` ... ``` 格式
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('\n') + 1;
            int end = trimmed.lastIndexOf("```");
            if (end > start) {
                return trimmed.substring(start, end).trim();
            }
        }

        // 直接找 { ... } 范围
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }

        return trimmed;
    }

    /**
     * 解析严重程度
     */
    private ReflectionResult.Severity parseSeverity(String text) {
        try {
            return ReflectionResult.Severity.valueOf(text.toUpperCase());
        } catch (Exception e) {
            return ReflectionResult.Severity.INFO;
        }
    }
}
