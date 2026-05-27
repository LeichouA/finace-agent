package com.finance.agent.web.controller;

import com.finance.agent.api.dto.ApprovalRequest;
import com.finance.agent.api.dto.ClarificationRequest;
import com.finance.agent.api.dto.WorkflowRequest;
import com.finance.agent.api.vo.WorkflowResponse;
import com.finance.agent.common.result.Result;
import com.finance.agent.core.workflow.WorkflowStatus;
import com.finance.agent.service.workflow.WorkflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 工作流控制器
 *
 * 提供 Agentic Workflow 的 REST API
 */
@Slf4j
@RestController
@RequestMapping("/api/workflow")
@RequiredArgsConstructor
@Tag(name = "工作流管理", description = "Agentic Workflow 工作流管理接口")
public class WorkflowController {

    private final WorkflowService workflowService;

    /**
     * 启动凭证生成工作流
     */
    @PostMapping("/voucher/start")
    @Operation(summary = "启动凭证生成工作流", description = "根据用户输入启动智能凭证生成流程")
    public Result<String> startVoucherWorkflow(@Valid @RequestBody WorkflowRequest request) {
        log.info("启动凭证生成工作流: sessionId={}, userInput={}", request.getSessionId(), request.getUserInput());

        String workflowId = workflowService.startVoucherWorkflow(
            request.getSessionId(),
            request.getUserInput()
        );

        return Result.success(workflowId);
    }

    /**
     * 查询工作流状态
     */
    @GetMapping("/{workflowId}/status")
    @Operation(summary = "查询工作流状态", description = "获取工作流当前执行状态和结果")
    public Result<WorkflowResponse> getWorkflowStatus(
        @Parameter(description = "工作流ID") @PathVariable String workflowId
    ) {
        log.info("查询工作流状态: workflowId={}", workflowId);

        WorkflowStatus status = workflowService.getWorkflowStatus(workflowId);
        if (status == null) {
            return Result.error("工作流不存在: " + workflowId);
        }

        return Result.success(toResponse(status));
    }

    /**
     * 用户澄清
     */
    @PostMapping("/{workflowId}/clarify")
    @Operation(summary = "用户澄清", description = "当工作流需要澄清时，提供用户回答")
    public Result<WorkflowResponse> clarify(
        @Parameter(description = "工作流ID") @PathVariable String workflowId,
        @Valid @RequestBody ClarificationRequest request
    ) {
        log.info("用户澄清: workflowId={}, answer={}", workflowId, request.getAnswer());

        workflowService.clarify(workflowId, request.getAnswer());

        WorkflowStatus status = workflowService.getWorkflowStatus(workflowId);
        return Result.success(toResponse(status));
    }

    /**
     * 审批凭证
     */
    @PostMapping("/{workflowId}/approve")
    @Operation(summary = "审批凭证", description = "对需要审批的凭证进行审批操作")
    public Result<WorkflowResponse> approve(
        @Parameter(description = "工作流ID") @PathVariable String workflowId,
        @Valid @RequestBody ApprovalRequest request
    ) {
        log.info("审批凭证: workflowId={}, approver={}, approved={}",
            workflowId, request.getApprover(), request.isApproved());

        if (request.isApproved()) {
            workflowService.approve(workflowId, request.getApprover(), request.getComment());
        } else {
            workflowService.reject(workflowId, request.getApprover(), request.getComment());
        }

        WorkflowStatus status = workflowService.getWorkflowStatus(workflowId);
        return Result.success(toResponse(status));
    }

    /**
     * 取消工作流
     */
    @PostMapping("/{workflowId}/cancel")
    @Operation(summary = "取消工作流", description = "取消正在执行的工作流")
    public Result<Void> cancel(
        @Parameter(description = "工作流ID") @PathVariable String workflowId
    ) {
        log.info("取消工作流: workflowId={}", workflowId);
        workflowService.cancel(workflowId);
        return Result.success();
    }

    /**
     * 重试工作流
     */
    @PostMapping("/{workflowId}/retry")
    @Operation(summary = "重试工作流", description = "重试失败的工作流")
    public Result<WorkflowResponse> retry(
        @Parameter(description = "工作流ID") @PathVariable String workflowId
    ) {
        log.info("重试工作流: workflowId={}", workflowId);

        try {
            workflowService.retry(workflowId);
            WorkflowStatus status = workflowService.getWorkflowStatus(workflowId);
            return Result.success(toResponse(status));
        } catch (Exception e) {
            return Result.error(e.getMessage());
        }
    }

    /**
     * 清理工作流
     */
    @DeleteMapping("/{workflowId}")
    @Operation(summary = "清理工作流", description = "清理已完成的工作流资源")
    public Result<Void> cleanup(
        @Parameter(description = "工作流ID") @PathVariable String workflowId
    ) {
        log.info("清理工作流: workflowId={}", workflowId);
        workflowService.cleanup(workflowId);
        return Result.success();
    }

    /**
     * 获取活跃工作流数量
     */
    @GetMapping("/stats")
    @Operation(summary = "获取工作流统计", description = "获取当前活跃的工作流数量")
    public Result<Integer> getStats() {
        return Result.success(workflowService.getActiveWorkflowCount());
    }

    /**
     * 转换 WorkflowStatus 到 WorkflowResponse
     */
    private WorkflowResponse toResponse(WorkflowStatus status) {
        return WorkflowResponse.builder()
            .workflowId(status.getWorkflowId())
            .workflowType(status.getWorkflowType())
            .state(status.getState())
            .stateLabel(status.getStateLabel())
            .stateDescription(status.getStateDescription())
            .currentStep(status.getCurrentStep())
            .executedSteps(status.getExecutedSteps())
            .terminal(status.isTerminal())
            .needsHumanIntervention(status.isNeedsHumanIntervention())
            .createTime(status.getCreateTime())
            .updateTime(status.getUpdateTime())
            .userInput(status.getUserInput())
            .amount(status.getAmount())
            .voucherId(status.getVoucherId())
            .voucherNo(status.getVoucherNo())
            .summary(status.getSummary())
            .entries(status.getEntries())
            .debitTotal(status.getDebitTotal())
            .creditTotal(status.getCreditTotal())
            .needApproval(status.isNeedApproval())
            .approver(status.getApprover())
            .clarificationQuestions(status.getClarificationQuestions())
            .errorMessage(status.getErrorMessage())
            .canRetry(status.isCanRetry())
            .build();
    }
}
