package com.finance.agent.core.planning;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.planning.model.SubTask;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 任务规划器
 *
 * 使用LLM将复杂任务分解为子任务，识别依赖关系，生成执行计划
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskPlanner {

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;

    /**
     * 可用的Agent和工具列表（用于指导LLM生成合理的任务分配）
     */
    private static final String AVAILABLE_AGENTS = """
        ## 可用的Agent和工具

        ### VoucherAgent (凭证专家)
        - generateVoucher: 生成会计凭证
        - generateAndSaveVoucher: 生成并保存凭证
        - queryVoucher: 查询凭证
        - deleteVoucher: 删除凭证
        - auditVoucher: 审核凭证

        ### QueryAgent (查询专家)
        - queryAccountBalance: 查询科目余额
        - queryDetailAccount: 查询明细账
        - queryGeneralLedger: 查询总账
        - queryTrialBalance: 查询试算平衡表
        - analyzeByDimension: 多维度分析

        ### ReportAgent (报表专家)
        - generateBalanceSheet: 生成资产负债表
        - generateIncomeStatement: 生成利润表
        - generateCashFlowStatement: 生成现金流量表
        - generateCustomReport: 生成自定义报表

        ### AuditAgent (审计专家)
        - auditVoucher: 审计凭证
        - checkCompliance: 合规检查
        - identifyAnomalies: 异常识别
        - generateAuditReport: 生成审计报告

        ### TaxAgent (税务专家)
        - calculateVAT: 计算增值税
        - calculateIncomeTax: 计算企业所得税
        - taxPlanningAdvice: 税务筹划建议
        - generateTaxReport: 生成税务报表
        """;

    /**
     * 规划任务
     *
     * @param userRequest 用户请求
     * @return 执行计划
     */
    public ExecutionPlan plan(String userRequest) {
        log.info("[TaskPlanner] 开始规划任务: {}", userRequest);

        // 1. 构建规划Prompt
        String prompt = buildPlanningPrompt(userRequest);

        // 2. 调用LLM生成计划
        String response = ChatClient.create(chatModel).prompt()
                .user(prompt)
                .call()
                .content();

        // 3. 解析LLM响应
        ExecutionPlan plan = parsePlanResponse(response, userRequest);

        // 4. 验证和优化计划
        validateAndOptimizePlan(plan);

        log.info("[TaskPlanner] 任务规划完成: {}个子任务", plan.getSubTasks().size());
        return plan;
    }

    /**
     * 构建规划Prompt
     */
    private String buildPlanningPrompt(String userRequest) {
        return """
            你是一个专业的任务规划专家，负责将用户的复杂请求分解为可执行的子任务。

            %s

            ## 任务分解规则

            1. **原子性**: 每个子任务应该是一个独立的、可执行的单元
            2. **依赖识别**: 明确标注任务之间的依赖关系
            3. **合理分配**: 根据任务性质选择合适的Agent和工具
            4. **顺序合理**: 确保依赖任务先执行
            5. **容错考虑**: 标记哪些任务可以跳过、哪些必须成功

            ## 用户请求

            %s

            ## 输出格式

            请严格按照以下JSON格式输出（不要包含```json标记）：

            {
              "planName": "计划名称",
              "subTasks": [
                {
                  "taskId": "task_1",
                  "name": "任务名称",
                  "description": "任务详细描述",
                  "type": "QUERY|VOUCHER|REPORT|AUDIT|TAX|PROCESS|ANALYSIS",
                  "executorType": "VOUCHER_AGENT|QUERY_AGENT|AUDIT_AGENT|TAX_AGENT|REPORT_AGENT|LLM|SYSTEM",
                  "targetAgent": "Agent名称",
                  "targetTool": "工具名称（可选）",
                  "inputParams": {"key": "value"},
                  "dependencies": ["依赖的taskId"],
                  "priority": 100,
                  "required": true,
                  "skippable": false,
                  "timeoutSeconds": 60,
                  "expectedOutput": "预期输出描述"
                }
              ],
              "executionStrategy": {
                "parallelGroups": [["task_1", "task_2"], ["task_3"]],
                "estimatedTotalTime": 180
              }
            }

            ## 重要提示

            1. taskId使用 task_1, task_2, task_3... 格式
            2. dependencies数组列出该任务依赖的所有前置任务taskId
            3. 没有依赖的任务可以并行执行
            4. 确保没有循环依赖
            5. 每个任务必须有明确的执行器

            请输出任务规划：
            """.formatted(AVAILABLE_AGENTS, userRequest);
    }

    /**
     * 解析LLM响应
     */
    private ExecutionPlan parsePlanResponse(String response, String originalRequest) {
        try {
            // 清理响应
            String json = cleanJsonResponse(response);

            // 解析JSON
            Map<String, Object> planMap = objectMapper.readValue(json, new TypeReference<>() {});

            // 构建ExecutionPlan
            ExecutionPlan plan = ExecutionPlan.builder()
                    .planId("PLAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .name((String) planMap.getOrDefault("planName", "执行计划"))
                    .originalRequest(originalRequest)
                    .status(ExecutionPlan.PlanStatus.CREATED)
                    .createTime(LocalDateTime.now())
                    .build();

            // 解析子任务
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> tasksList = (List<Map<String, Object>>) planMap.get("subTasks");
            if (tasksList != null) {
                for (Map<String, Object> taskMap : tasksList) {
                    SubTask subTask = parseSubTask(taskMap);
                    plan.addSubTask(subTask);

                    // 解析依赖关系
                    @SuppressWarnings("unchecked")
                    List<String> deps = (List<String>) taskMap.get("dependencies");
                    if (deps != null) {
                        for (String depId : deps) {
                            plan.addDependency(subTask.getTaskId(), depId);
                        }
                    }
                }
            }

            return plan;

        } catch (Exception e) {
            log.error("解析计划响应失败: {}", response, e);
            throw new RuntimeException("解析计划响应失败: " + e.getMessage(), e);
        }
    }

    /**
     * 解析子任务
     */
    @SuppressWarnings("unchecked")
    private SubTask parseSubTask(Map<String, Object> taskMap) {
        return SubTask.builder()
                .taskId((String) taskMap.get("taskId"))
                .name((String) taskMap.get("name"))
                .description((String) taskMap.get("description"))
                .type(parseTaskType((String) taskMap.get("type")))
                .executorType(parseExecutorType((String) taskMap.get("executorType")))
                .targetAgent((String) taskMap.get("targetAgent"))
                .targetTool((String) taskMap.get("targetTool"))
                .inputParams((Map<String, Object>) taskMap.getOrDefault("inputParams", new HashMap<>()))
                .priority(getInt(taskMap, "priority", 100))
                .required(getBool(taskMap, "required", true))
                .skippable(getBool(taskMap, "skippable", false))
                .timeoutSeconds(getInt(taskMap, "timeoutSeconds", 60))
                .expectedOutput((String) taskMap.get("expectedOutput"))
                .status(SubTask.TaskStatus.PENDING)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 验证和优化计划
     */
    private void validateAndOptimizePlan(ExecutionPlan plan) {
        // 1. 检查循环依赖
        checkCyclicDependencies(plan);

        // 2. 验证所有依赖的任务都存在
        validateDependencies(plan);

        // 3. 计算拓扑排序，验证计划可执行
        computeTopologicalOrder(plan);

        // 4. 优化并行执行
        optimizeParallelExecution(plan);
    }

    /**
     * 检查循环依赖
     */
    private void checkCyclicDependencies(ExecutionPlan plan) {
        Set<String> visited = new HashSet<>();
        Set<String> recursionStack = new HashSet<>();

        for (SubTask task : plan.getSubTasks()) {
            if (hasCycle(plan, task.getTaskId(), visited, recursionStack)) {
                throw new RuntimeException("检测到循环依赖，任务ID: " + task.getTaskId());
            }
        }
    }

    private boolean hasCycle(ExecutionPlan plan, String taskId, Set<String> visited, Set<String> recursionStack) {
        if (recursionStack.contains(taskId)) {
            return true;
        }
        if (visited.contains(taskId)) {
            return false;
        }

        visited.add(taskId);
        recursionStack.add(taskId);

        List<String> deps = plan.getDependencies(taskId);
        for (String depId : deps) {
            if (hasCycle(plan, depId, visited, recursionStack)) {
                return true;
            }
        }

        recursionStack.remove(taskId);
        return false;
    }

    /**
     * 验证依赖任务存在
     */
    private void validateDependencies(ExecutionPlan plan) {
        Set<String> taskIds = new HashSet<>();
        for (SubTask task : plan.getSubTasks()) {
            taskIds.add(task.getTaskId());
        }

        for (SubTask task : plan.getSubTasks()) {
            List<String> deps = plan.getDependencies(task.getTaskId());
            for (String depId : deps) {
                if (!taskIds.contains(depId)) {
                    log.warn("任务 {} 依赖的任务 {} 不存在，移除该依赖", task.getTaskId(), depId);
                    plan.getDependencies(task.getTaskId()).remove(depId);
                }
            }
        }
    }

    /**
     * 计算拓扑排序
     */
    private void computeTopologicalOrder(ExecutionPlan plan) {
        // 使用Kahn算法计算拓扑排序
        Map<String, Integer> inDegree = new HashMap<>();
        for (SubTask task : plan.getSubTasks()) {
            inDegree.putIfAbsent(task.getTaskId(), 0);
            for (String depId : plan.getDependencies(task.getTaskId())) {
                inDegree.merge(task.getTaskId(), 1, Integer::sum);
            }
        }

        Queue<String> queue = new LinkedList<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.offer(entry.getKey());
            }
        }

        List<String> sortedTasks = new ArrayList<>();
        while (!queue.isEmpty()) {
            String taskId = queue.poll();
            sortedTasks.add(taskId);

            for (SubTask task : plan.getSubTasks()) {
                if (plan.getDependencies(task.getTaskId()).contains(taskId)) {
                    int newDegree = inDegree.get(task.getTaskId()) - 1;
                    inDegree.put(task.getTaskId(), newDegree);
                    if (newDegree == 0) {
                        queue.offer(task.getTaskId());
                    }
                }
            }
        }

        if (sortedTasks.size() != plan.getSubTasks().size()) {
            throw new RuntimeException("任务依赖存在环，无法计算执行顺序");
        }

        // 更新任务优先级（按拓扑顺序）
        int order = 1;
        for (String taskId : sortedTasks) {
            SubTask task = plan.getSubTask(taskId);
            if (task != null) {
                task.setPriority(order);
                order++;
            }
        }
    }

    /**
     * 优化并行执行
     */
    private void optimizeParallelExecution(ExecutionPlan plan) {
        // 识别可以并行执行的任务组
        Map<Integer, List<SubTask>> levelMap = new HashMap<>();

        for (SubTask task : plan.getSubTasks()) {
            int level = calculateTaskLevel(plan, task.getTaskId());
            levelMap.computeIfAbsent(level, k -> new ArrayList<>()).add(task);
        }

        // 设置并行组信息到上下文
        plan.setContextValue("parallelGroups", levelMap);

        log.info("[TaskPlanner] 并行优化完成，共{}层", levelMap.size());
    }

    /**
     * 计算任务层级（用于并行执行）
     */
    private int calculateTaskLevel(ExecutionPlan plan, String taskId) {
        List<String> deps = plan.getDependencies(taskId);
        if (deps.isEmpty()) {
            return 0;
        }

        int maxDepLevel = 0;
        for (String depId : deps) {
            maxDepLevel = Math.max(maxDepLevel, calculateTaskLevel(plan, depId));
        }

        return maxDepLevel + 1;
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

    private int getInt(Map<String, Object> map, String key, int defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return defaultValue;
    }

    private boolean getBool(Map<String, Object> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return defaultValue;
    }
}
