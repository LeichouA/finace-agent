package com.finance.agent.core.planning;

import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.planning.model.TaskResult;
import com.finance.agent.core.planning.executor.TaskExecutorRegistry;
import com.finance.agent.core.planning.executor.TaskExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * 计划执行器
 *
 * 负责执行ExecutionPlan，支持并行执行、超时控制、结果收集
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlanExecutor {

    private final TaskExecutorRegistry executorRegistry;
    private final PlanAdjuster planAdjuster;

    /**
     * 执行线程池
     */
    private final ExecutorService executorService = Executors.newFixedThreadPool(
            Runtime.getRuntime().availableProcessors(),
            new ThreadFactory() {
                private int counter = 0;
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "plan-executor-" + counter++);
                    t.setDaemon(true);
                    return t;
                }
            }
    );

    /**
     * 执行计划
     *
     * @param plan 执行计划
     * @return 执行结果
     */
    public ExecutionPlan execute(ExecutionPlan plan) {
        log.info("[PlanExecutor] 开始执行计划: {}", plan.getPlanId());

        plan.setStatus(ExecutionPlan.PlanStatus.RUNNING);
        plan.setStartTime(LocalDateTime.now());

        try {
            // 按层级执行（支持并行）
            executeByLevels(plan);

            // 判断最终状态
            determineFinalStatus(plan);

        } catch (Exception e) {
            log.error("[PlanExecutor] 计划执行异常", e);
            plan.setStatus(ExecutionPlan.PlanStatus.FAILED);
            plan.setContextValue("error", e.getMessage());
        } finally {
            plan.setEndTime(LocalDateTime.now());
        }

        log.info("[PlanExecutor] 计划执行完成: {}, 状态: {}", plan.getPlanId(), plan.getStatus());
        return plan;
    }

    /**
     * 按层级执行（支持并行）
     */
    private void executeByLevels(ExecutionPlan plan) {
        // 获取并行层级信息
        @SuppressWarnings("unchecked")
        Map<Integer, List<SubTask>> levelMap = plan.getContextValue("parallelGroups");

        if (levelMap == null || levelMap.isEmpty()) {
            // 如果没有层级信息，按拓扑顺序串行执行
            executeSequentially(plan);
            return;
        }

        // 按层级顺序执行
        int maxLevel = levelMap.keySet().stream().max(Integer::compare).orElse(0);

        for (int level = 0; level <= maxLevel; level++) {
            List<SubTask> tasksAtLevel = levelMap.get(level);
            if (tasksAtLevel == null || tasksAtLevel.isEmpty()) {
                continue;
            }

            log.info("[PlanExecutor] 执行第{}层任务，共{}个", level, tasksAtLevel.size());

            // 同层任务并行执行
            executeParallelTasks(plan, tasksAtLevel);

            // 检查是否需要调整计划
            if (needsPlanAdjustment(plan)) {
                boolean adjusted = planAdjuster.adjust(plan);
                if (adjusted) {
                    // 重新计算层级
                    recalculateLevels(plan);
                    // 更新maxLevel
                    levelMap = plan.getContextValue("parallelGroups");
                    maxLevel = levelMap.keySet().stream().max(Integer::compare).orElse(maxLevel);
                }
            }

            // 检查是否有必须任务失败导致无法继续
            if (hasCriticalFailure(plan, tasksAtLevel)) {
                log.warn("[PlanExecutor] 检测到关键任务失败，停止执行");
                break;
            }
        }
    }

    /**
     * 并行执行一组任务
     */
    private void executeParallelTasks(ExecutionPlan plan, List<SubTask> tasks) {
        List<Future<SubTask>> futures = new ArrayList<>();

        for (SubTask task : tasks) {
            if (task.getStatus().isTerminal()) {
                continue; // 跳过已完成/失败的任务
            }

            Future<SubTask> future = executorService.submit(() -> executeTask(plan, task));
            futures.add(future);
        }

        // 等待所有任务完成
        for (Future<SubTask> future : futures) {
            try {
                future.get(); // 等待任务完成
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("任务执行被中断", e);
            } catch (ExecutionException e) {
                log.error("任务执行异常", e.getCause());
            }
        }
    }

    /**
     * 串行执行（无并行信息时使用）
     */
    private void executeSequentially(ExecutionPlan plan) {
        List<SubTask> sortedTasks = plan.getSubTasks().stream()
                .sorted(Comparator.comparingInt(SubTask::getPriority))
                .toList();

        for (SubTask task : sortedTasks) {
            if (task.getStatus().isTerminal()) {
                continue;
            }

            // 检查依赖是否满足
            if (!plan.areDependenciesMet(task.getTaskId())) {
                task.markSkipped("依赖任务未完成");
                continue;
            }

            executeTask(plan, task);

            // 检查是否需要调整计划
            if (needsPlanAdjustment(plan)) {
                planAdjuster.adjust(plan);
            }
        }
    }

    /**
     * 执行单个任务
     */
    private SubTask executeTask(ExecutionPlan plan, SubTask task) {
        log.info("[PlanExecutor] 开始执行任务: {} - {}", task.getTaskId(), task.getName());

        task.markStarted();

        try {
            // 获取任务执行器
            TaskExecutor executor = executorRegistry.getExecutor(task.getExecutorType());

            if (executor == null) {
                throw new RuntimeException("找不到执行器: " + task.getExecutorType());
            }

            // 准备执行上下文
            Map<String, Object> context = buildExecutionContext(plan, task);

            // 执行任务（带超时控制）
            TaskResult result = executeWithTimeout(executor, task, context);

            // 更新任务状态
            if (result.isSuccess()) {
                task.markSuccess(result.getOutput());
                // 将结果写入计划上下文
                plan.setContextValue(task.getTaskId() + "_result", result.getOutput());
            } else {
                task.markFailed(result.getErrorMessage(), null);
                task.getResult().setErrorType(result.getErrorType());

                // 判断是否可以跳过
                if (task.isSkippable()) {
                    task.markSkipped("执行失败但允许跳过: " + result.getErrorMessage());
                }
            }

        } catch (TimeoutException e) {
            log.warn("[PlanExecutor] 任务执行超时: {}", task.getTaskId());
            task.markFailed("执行超时", e);
            task.getResult().setErrorType(TaskResult.ErrorType.TIMEOUT);

            if (task.isSkippable()) {
                task.markSkipped("执行超时但允许跳过");
            }

        } catch (Exception e) {
            log.error("[PlanExecutor] 任务执行异常: {}", task.getTaskId(), e);
            task.markFailed(e.getMessage(), e);

            if (task.isSkippable()) {
                task.markSkipped("执行异常但允许跳过: " + e.getMessage());
            }
        }

        log.info("[PlanExecutor] 任务执行完成: {}, 状态: {}", task.getTaskId(), task.getStatus());
        return task;
    }

    /**
     * 带超时控制的任务执行
     */
    private TaskResult executeWithTimeout(TaskExecutor executor, SubTask task, Map<String, Object> context)
            throws TimeoutException, Exception {

        int timeout = task.getTimeoutSeconds();

        Future<TaskResult> future = executorService.submit(() -> {
            try {
                return executor.execute(task, context);
            } catch (Exception e) {
                return TaskResult.failure(e.getMessage(), e);
            }
        });

        try {
            return future.get(timeout, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw e;
        }
    }

    /**
     * 构建执行上下文
     */
    private Map<String, Object> buildExecutionContext(ExecutionPlan plan, SubTask task) {
        Map<String, Object> context = new HashMap<>();

        // 添加任务输入参数
        if (task.getInputParams() != null) {
            context.putAll(task.getInputParams());
        }

        // 添加计划上下文
        if (plan.getContext() != null) {
            context.put("planContext", plan.getContext());
        }

        // 添加依赖任务的输出
        List<String> deps = plan.getDependencies(task.getTaskId());
        Map<String, Object> dependencyOutputs = new HashMap<>();
        for (String depId : deps) {
            Object output = plan.getContextValue(depId + "_result");
            if (output != null) {
                dependencyOutputs.put(depId, output);
            }
        }
        context.put("dependencyOutputs", dependencyOutputs);

        // 添加原始请求
        context.put("originalRequest", plan.getOriginalRequest());

        return context;
    }

    /**
     * 判断是否需要调整计划
     */
    private boolean needsPlanAdjustment(ExecutionPlan plan) {
        // 有任务失败且需要恢复
        boolean hasFailedTask = plan.getSubTasks().stream()
                .anyMatch(t -> t.getStatus() == SubTask.TaskStatus.FAILED && t.isRequired());

        // 有条件分支任务
        boolean hasConditionTask = plan.getSubTasks().stream()
                .anyMatch(t -> t.getType() == SubTask.TaskType.CONDITION
                        && t.getStatus() == SubTask.TaskStatus.SUCCESS);

        return hasFailedTask || hasConditionTask;
    }

    /**
     * 检查是否有严重失败
     */
    private boolean hasCriticalFailure(ExecutionPlan plan, List<SubTask> tasks) {
        return tasks.stream()
                .anyMatch(t -> t.getStatus() == SubTask.TaskStatus.FAILED
                        && t.isRequired()
                        && !t.canRetry());
    }

    /**
     * 重新计算层级
     */
    private void recalculateLevels(ExecutionPlan plan) {
        Map<Integer, List<SubTask>> levelMap = new HashMap<>();

        for (SubTask task : plan.getSubTasks()) {
            if (!task.getStatus().isTerminal()) {
                int level = calculateTaskLevel(plan, task.getTaskId());
                levelMap.computeIfAbsent(level, k -> new ArrayList<>()).add(task);
            }
        }

        plan.setContextValue("parallelGroups", levelMap);
    }

    /**
     * 计算任务层级
     */
    private int calculateTaskLevel(ExecutionPlan plan, String taskId) {
        List<String> deps = plan.getDependencies(taskId);
        if (deps.isEmpty()) {
            return 0;
        }

        int maxDepLevel = 0;
        for (String depId : deps) {
            SubTask depTask = plan.getSubTask(depId);
            if (depTask != null && !depTask.getStatus().isTerminal()) {
                maxDepLevel = Math.max(maxDepLevel, calculateTaskLevel(plan, depId));
            }
        }

        return maxDepLevel + 1;
    }

    /**
     * 确定最终状态
     */
    private void determineFinalStatus(ExecutionPlan plan) {
        long successCount = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.SUCCESS)
                .count();

        long failedCount = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.FAILED)
                .count();

        long skippedCount = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.SKIPPED)
                .count();

        int total = plan.getSubTasks().size();

        if (successCount + skippedCount == total) {
            plan.setStatus(ExecutionPlan.PlanStatus.COMPLETED);
        } else if (successCount > 0) {
            plan.setStatus(ExecutionPlan.PlanStatus.PARTIAL_SUCCESS);
        } else {
            plan.setStatus(ExecutionPlan.PlanStatus.FAILED);
        }
    }

    /**
     * 取消计划执行
     */
    public void cancel(ExecutionPlan plan) {
        log.info("[PlanExecutor] 取消计划执行: {}", plan.getPlanId());
        plan.setStatus(ExecutionPlan.PlanStatus.CANCELLED);

        // 标记所有未完成任务为已取消
        plan.getSubTasks().stream()
                .filter(t -> !t.getStatus().isTerminal())
                .forEach(t -> {
                    t.setStatus(SubTask.TaskStatus.CANCELLED);
                    t.addLog("任务被取消");
                });
    }
}
