package com.finance.agent.core.planning;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.planning.model.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 计划调整器
 *
 * 根据执行结果动态调整计划：重试、补偿、分支、重组
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlanAdjuster {

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;

    /**
     * 调整计划
     *
     * @param plan 执行计划
     * @return 是否进行了调整
     */
    public boolean adjust(ExecutionPlan plan) {
        log.info("[PlanAdjuster] 检查是否需要调整计划: {}", plan.getPlanId());

        // 1. 收集需要调整的情况
        List<AdjustmentSituation> situations = analyzeAdjustmentNeeds(plan);

        if (situations.isEmpty()) {
            log.info("[PlanAdjuster] 无需调整计划");
            return false;
        }

        // 2. 对每种情况生成调整方案
        boolean adjusted = false;
        for (AdjustmentSituation situation : situations) {
            if (handleSituation(plan, situation)) {
                adjusted = true;
            }
        }

        // 3. 如果进行了调整，更新计划版本
        if (adjusted) {
            plan.setVersion(plan.getVersion() + 1);
            log.info("[PlanAdjuster] 计划已调整，新版本: {}", plan.getVersion());
        }

        return adjusted;
    }

    /**
     * 分析需要调整的情况
     */
    private List<AdjustmentSituation> analyzeAdjustmentNeeds(ExecutionPlan plan) {
        List<AdjustmentSituation> situations = new ArrayList<>();

        for (SubTask task : plan.getSubTasks()) {
            // 情况1: 任务失败且可重试
            if (task.getStatus() == SubTask.TaskStatus.FAILED && task.canRetry()) {
                situations.add(new AdjustmentSituation(
                        PlanAdjustment.AdjustmentTrigger.TASK_FAILED,
                        task,
                        "任务失败，可重试"
                ));
            }

            // 情况2: 任务失败且需要补偿
            if (task.getStatus() == SubTask.TaskStatus.FAILED
                    && !task.canRetry()
                    && task.isRequired()) {
                situations.add(new AdjustmentSituation(
                        PlanAdjustment.AdjustmentTrigger.ERROR_RECOVERY,
                        task,
                        "关键任务失败，需要补偿或替代方案"
                ));
            }

            // 情况3: 条件分支判断
            if (task.getType() == SubTask.TaskType.CONDITION
                    && task.getStatus() == SubTask.TaskStatus.SUCCESS) {
                situations.add(new AdjustmentSituation(
                        PlanAdjustment.AdjustmentTrigger.CONDITION_EVALUATION,
                        task,
                        "条件分支判断完成，需要根据结果调整后续任务"
                ));
            }

            // 情况4: 依赖任务失败
            if (task.getStatus() == SubTask.TaskStatus.PENDING) {
                boolean hasFailedDependency = plan.getDependencies(task.getTaskId()).stream()
                        .anyMatch(depId -> {
                            SubTask depTask = plan.getSubTask(depId);
                            return depTask != null && depTask.getStatus() == SubTask.TaskStatus.FAILED;
                        });

                if (hasFailedDependency) {
                    situations.add(new AdjustmentSituation(
                            PlanAdjustment.AdjustmentTrigger.DEPENDENCY_FAILED,
                            task,
                            "依赖任务失败，需要调整此任务"
                    ));
                }
            }
        }

        return situations;
    }

    /**
     * 处理调整情况
     */
    private boolean handleSituation(ExecutionPlan plan, AdjustmentSituation situation) {
        PlanAdjustment.AdjustmentTrigger trigger = situation.trigger();
        SubTask task = situation.task();

        switch (trigger) {
            case TASK_FAILED:
                return handleTaskFailure(plan, task);

            case ERROR_RECOVERY:
                return handleErrorRecovery(plan, task);

            case CONDITION_EVALUATION:
                return handleConditionEvaluation(plan, task);

            case DEPENDENCY_FAILED:
                return handleDependencyFailure(plan, task);

            default:
                log.warn("[PlanAdjuster] 未处理的调整触发类型: {}", trigger);
                return false;
        }
    }

    /**
     * 处理任务失败（重试）
     */
    private boolean handleTaskFailure(ExecutionPlan plan, SubTask failedTask) {
        log.info("[PlanAdjuster] 处理任务失败: {}", failedTask.getTaskId());

        if (!failedTask.canRetry()) {
            return false;
        }

        // 创建调整记录
        PlanAdjustment adjustment = PlanAdjustment.forTaskFailure(
                failedTask.getTaskId(),
                failedTask.getResult()
        );
        adjustment.setType(PlanAdjustment.AdjustmentType.RETRY_TASK);
        adjustment.setDescription("重试失败任务");
        adjustment.setPreviousVersion(plan.getVersion());
        adjustment.setNewVersion(plan.getVersion() + 1);

        // 重置任务状态
        failedTask.incrementRetry();
        failedTask.setStatus(SubTask.TaskStatus.PENDING);
        failedTask.setStartTime(null);
        failedTask.setEndTime(null);
        failedTask.setResult(null);
        failedTask.addLog("准备第" + failedTask.getRetryCount() + "次重试");

        plan.getAdjustmentHistory().add(adjustment);
        return true;
    }

    /**
     * 处理错误恢复（补偿或替代方案）
     */
    private boolean handleErrorRecovery(ExecutionPlan plan, SubTask failedTask) {
        log.info("[PlanAdjuster] 处理错误恢复: {}", failedTask.getTaskId());

        // 使用LLM生成补偿方案
        CompensationPlan compensationPlan = generateCompensationPlan(plan, failedTask);

        if (compensationPlan == null || compensationPlan.tasks().isEmpty()) {
            log.warn("[PlanAdjuster] 无法生成补偿方案");
            return false;
        }

        // 创建调整记录
        PlanAdjustment adjustment = PlanAdjustment.forTaskFailure(
                failedTask.getTaskId(),
                failedTask.getResult()
        );
        adjustment.setType(PlanAdjustment.AdjustmentType.COMPENSATION);
        adjustment.setDescription("添加补偿任务");
        adjustment.setPreviousVersion(plan.getVersion());
        adjustment.setNewVersion(plan.getVersion() + 1);

        // 添加补偿任务
        for (SubTask compensationTask : compensationPlan.tasks()) {
            // 生成新的任务ID
            compensationTask.setTaskId("compensate_" + failedTask.getTaskId() + "_" + UUID.randomUUID().toString().substring(0, 4));
            compensationTask.setStatus(SubTask.TaskStatus.PENDING);
            compensationTask.setCreateTime(LocalDateTime.now());

            plan.addSubTask(compensationTask);
            adjustment.addAddedTask(compensationTask);

            // 设置依赖关系：补偿任务依赖失败任务
            plan.addDependency(compensationTask.getTaskId(), failedTask.getTaskId());

            // 更新后续任务的依赖：让它们依赖补偿任务
            for (SubTask subsequentTask : plan.getSubTasks()) {
                if (plan.getDependencies(subsequentTask.getTaskId()).contains(failedTask.getTaskId())
                        && !subsequentTask.getTaskId().equals(compensationTask.getTaskId())) {
                    plan.addDependency(subsequentTask.getTaskId(), compensationTask.getTaskId());
                }
            }
        }

        plan.getAdjustmentHistory().add(adjustment);
        return true;
    }

    /**
     * 使用LLM生成补偿方案
     */
    private CompensationPlan generateCompensationPlan(ExecutionPlan plan, SubTask failedTask) {
        String prompt = buildCompensationPrompt(plan, failedTask);

        try {
            String response = ChatClient.create(chatModel).prompt()
                    .user(prompt)
                    .call()
                    .content();
            return parseCompensationResponse(response);
        } catch (Exception e) {
            log.error("[PlanAdjuster] 生成补偿方案失败", e);
            return null;
        }
    }

    /**
     * 构建补偿方案Prompt
     */
    private String buildCompensationPrompt(ExecutionPlan plan, SubTask failedTask) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("## 任务规划调整\n\n");
        prompt.append("原始请求: ").append(plan.getOriginalRequest()).append("\n\n");

        prompt.append("### 失败任务\n");
        prompt.append("- 任务ID: ").append(failedTask.getTaskId()).append("\n");
        prompt.append("- 任务名称: ").append(failedTask.getName()).append("\n");
        prompt.append("- 任务描述: ").append(failedTask.getDescription()).append("\n");
        prompt.append("- 失败原因: ").append(failedTask.getResult().getErrorMessage()).append("\n\n");

        prompt.append("### 当前计划状态\n");
        for (SubTask task : plan.getSubTasks()) {
            prompt.append(String.format("- %s: %s (%s)\n",
                    task.getTaskId(), task.getName(), task.getStatus().getLabel()));
        }
        prompt.append("\n");

        prompt.append("### 请生成补偿方案\n");
        prompt.append("输出JSON格式：\n");
        prompt.append("""
            {
              "strategy": "补偿策略说明",
              "tasks": [
                {
                  "name": "补偿任务名称",
                  "description": "任务描述",
                  "type": "QUERY|VOUCHER|PROCESS|ANALYSIS",
                  "executorType": "QUERY_AGENT|VOUCHER_AGENT|LLM",
                  "targetTool": "工具名称（可选）",
                  "inputParams": {"key": "value"},
                  "required": true,
                  "skippable": false
                }
              ]
            }
            """);

        return prompt.toString();
    }

    /**
     * 解析补偿方案响应
     */
    @SuppressWarnings("unchecked")
    private CompensationPlan parseCompensationResponse(String response) {
        try {
            String json = cleanJsonResponse(response);
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});

            String strategy = (String) map.get("strategy");
            List<Map<String, Object>> tasksList = (List<Map<String, Object>>) map.get("tasks");

            List<SubTask> tasks = new ArrayList<>();
            if (tasksList != null) {
                for (Map<String, Object> taskMap : tasksList) {
                    SubTask task = SubTask.builder()
                            .name((String) taskMap.get("name"))
                            .description((String) taskMap.get("description"))
                            .type(parseTaskType((String) taskMap.get("type")))
                            .executorType(parseExecutorType((String) taskMap.get("executorType")))
                            .targetTool((String) taskMap.get("targetTool"))
                            .inputParams((Map<String, Object>) taskMap.get("inputParams"))
                            .required(getBool(taskMap, "required", true))
                            .skippable(getBool(taskMap, "skippable", false))
                            .build();
                    tasks.add(task);
                }
            }

            return new CompensationPlan(strategy, tasks);

        } catch (Exception e) {
            log.error("解析补偿方案失败: {}", response, e);
            return null;
        }
    }

    /**
     * 处理条件分支评估
     */
    @SuppressWarnings("unchecked")
    private boolean handleConditionEvaluation(ExecutionPlan plan, SubTask conditionTask) {
        log.info("[PlanAdjuster] 处理条件分支: {}", conditionTask.getTaskId());

        Object result = conditionTask.getResult().getOutput();
        if (!(result instanceof Map)) {
            return false;
        }

        Map<String, Object> resultMap = (Map<String, Object>) result;
        Boolean conditionResult = (Boolean) resultMap.get("result");

        if (conditionResult == null) {
            return false;
        }

        // 创建调整记录
        PlanAdjustment adjustment = PlanAdjustment.builder()
                .adjustmentId("ADJ-" + System.currentTimeMillis())
                .adjustmentTime(LocalDateTime.now())
                .trigger(PlanAdjustment.AdjustmentTrigger.CONDITION_EVALUATION)
                .triggerTaskId(conditionTask.getTaskId())
                .type(PlanAdjustment.AdjustmentType.SKIP_TASK)
                .description("根据条件判断结果调整后续任务")
                .previousVersion(plan.getVersion())
                .newVersion(plan.getVersion() + 1)
                .build();

        // 根据条件结果跳过或保留后续任务
        // 这里假设任务命名约定包含 "_if_true" 或 "_if_false" 后缀
        for (SubTask task : plan.getSubTasks()) {
            if (task.getStatus() != SubTask.TaskStatus.PENDING) {
                continue;
            }

            String taskName = task.getName().toLowerCase();
            if (conditionResult && taskName.contains("_if_false")) {
                task.markSkipped("条件不满足: " + conditionResult);
                adjustment.addRemovedTaskId(task.getTaskId());
            } else if (!conditionResult && taskName.contains("_if_true")) {
                task.markSkipped("条件不满足: " + conditionResult);
                adjustment.addRemovedTaskId(task.getTaskId());
            }
        }

        plan.getAdjustmentHistory().add(adjustment);
        return true;
    }

    /**
     * 处理依赖任务失败
     */
    private boolean handleDependencyFailure(ExecutionPlan plan, SubTask affectedTask) {
        log.info("[PlanAdjuster] 处理依赖失败: {}", affectedTask.getTaskId());

        // 如果任务可跳过，直接跳过
        if (affectedTask.isSkippable()) {
            affectedTask.markSkipped("依赖任务失败");
            return true;
        }

        // 否则需要人工干预或生成替代方案
        log.warn("[PlanAdjuster] 任务 {} 依赖失败且不可跳过，需要人工干预", affectedTask.getTaskId());
        return false;
    }

    // ==================== 辅助方法 ====================

    private String cleanJsonResponse(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }
        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }
        return json.trim();
    }

    private SubTask.TaskType parseTaskType(String type) {
        if (type == null) return SubTask.TaskType.PROCESS;
        try {
            return SubTask.TaskType.valueOf(type.toUpperCase());
        } catch (Exception e) {
            return SubTask.TaskType.PROCESS;
        }
    }

    private SubTask.ExecutorType parseExecutorType(String type) {
        if (type == null) return SubTask.ExecutorType.LLM;
        try {
            return SubTask.ExecutorType.valueOf(type.toUpperCase());
        } catch (Exception e) {
            return SubTask.ExecutorType.LLM;
        }
    }

    private boolean getBool(Map<String, Object> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Boolean) return (Boolean) value;
        return defaultValue;
    }

    // ==================== 内部类 ====================

    /**
     * 调整情况记录
     */
    private record AdjustmentSituation(
            PlanAdjustment.AdjustmentTrigger trigger,
            SubTask task,
            String reason
    ) {}

    /**
     * 补偿方案
     */
    private record CompensationPlan(
            String strategy,
            List<SubTask> tasks
    ) {}
}
