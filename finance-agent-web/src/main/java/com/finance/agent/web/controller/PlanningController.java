package com.finance.agent.web.controller;

import com.finance.agent.api.dto.ChatRequest;
import com.finance.agent.api.vo.ChatResponse;
import com.finance.agent.common.result.Result;
import com.finance.agent.core.planning.PlanningService;
import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.planning.model.SubTask;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 任务规划控制器
 *
 * 提供复杂任务的规划、执行、监控接口
 */
@Slf4j
@Tag(name = "任务规划", description = "复杂任务的智能规划与执行")
@RestController
@RequestMapping("/api/planning")
@RequiredArgsConstructor
public class PlanningController {

    private final PlanningService planningService;

    @Operation(summary = "规划并执行任务", description = "将复杂任务分解为子任务并执行")
    @PostMapping("/execute")
    public Result<ExecutionPlanVO> planAndExecute(@RequestBody PlanningRequest request) {
        log.info("[PlanningController] 收到规划执行请求: {}", request.getUserRequest());

        try {
            ExecutionPlan plan = planningService.planAndExecute(request.getUserRequest());
            return Result.success(toVO(plan));
        } catch (Exception e) {
            log.error("[PlanningController] 规划执行失败", e);
            return Result.error("规划执行失败: " + e.getMessage());
        }
    }

    @Operation(summary = "仅规划任务", description = "只生成执行计划，不执行")
    @PostMapping("/plan")
    public Result<ExecutionPlanVO> planOnly(@RequestBody PlanningRequest request) {
        log.info("[PlanningController] 收到规划请求: {}", request.getUserRequest());

        try {
            ExecutionPlan plan = planningService.planOnly(request.getUserRequest());
            return Result.success(toVO(plan));
        } catch (Exception e) {
            log.error("[PlanningController] 规划失败", e);
            return Result.error("规划失败: " + e.getMessage());
        }
    }

    @Operation(summary = "获取执行报告", description = "获取计划的执行报告")
    @GetMapping("/report/{planId}")
    public Result<PlanningService.ExecutionReport> getReport(@PathVariable String planId) {
        // 这里需要从缓存或持久化存储中获取plan
        // 暂时返回提示
        return Result.error("请使用返回的ExecutionPlan对象获取报告");
    }

    /**
     * 转换为VO
     */
    private ExecutionPlanVO toVO(ExecutionPlan plan) {
        ExecutionPlanVO vo = new ExecutionPlanVO();
        vo.setPlanId(plan.getPlanId());
        vo.setName(plan.getName());
        vo.setOriginalRequest(plan.getOriginalRequest());
        vo.setStatus(plan.getStatus().getLabel());
        vo.setProgress(plan.getProgress());
        vo.setVersion(plan.getVersion());

        // 转换子任务
        List<SubTaskVO> subTaskVOs = plan.getSubTasks().stream()
                .map(this::toSubTaskVO)
                .collect(Collectors.toList());
        vo.setSubTasks(subTaskVOs);

        // 执行摘要
        vo.setSummary(plan.getSummary());

        // 调整历史
        vo.setAdjustmentCount(plan.getAdjustmentHistory().size());

        return vo;
    }

    /**
     * 转换子任务为VO
     */
    private SubTaskVO toSubTaskVO(SubTask task) {
        SubTaskVO vo = new SubTaskVO();
        vo.setTaskId(task.getTaskId());
        vo.setName(task.getName());
        vo.setDescription(task.getDescription());
        vo.setType(task.getType().getLabel());
        vo.setExecutorType(task.getExecutorType().getLabel());
        vo.setStatus(task.getStatus().getLabel());
        vo.setPriority(task.getPriority());
        vo.setRequired(task.isRequired());
        vo.setSkippable(task.isSkippable());

        if (task.getStartTime() != null) {
            vo.setStartTime(task.getStartTime().toString());
        }
        if (task.getEndTime() != null) {
            vo.setEndTime(task.getEndTime().toString());
        }
        if (task.getDuration() != null) {
            vo.setDurationMs(task.getDuration().toMillis());
        }

        if (task.getResult() != null) {
            vo.setSuccess(task.getResult().isSuccess());
            if (task.getResult().getOutput() != null) {
                vo.setOutput(task.getResult().getOutput());
            }
            if (task.getResult().getErrorMessage() != null) {
                vo.setErrorMessage(task.getResult().getErrorMessage());
            }
        }

        return vo;
    }

    // ==================== DTO/VO ====================

    @lombok.Data
    public static class PlanningRequest {
        private String userRequest;
    }

    @lombok.Data
    public static class ExecutionPlanVO {
        private String planId;
        private String name;
        private String originalRequest;
        private String status;
        private double progress;
        private int version;
        private List<SubTaskVO> subTasks;
        private String summary;
        private int adjustmentCount;
    }

    @lombok.Data
    public static class SubTaskVO {
        private String taskId;
        private String name;
        private String description;
        private String type;
        private String executorType;
        private String status;
        private int priority;
        private boolean required;
        private boolean skippable;
        private String startTime;
        private String endTime;
        private long durationMs;
        private boolean success;
        private Object output;
        private String errorMessage;
    }
}
