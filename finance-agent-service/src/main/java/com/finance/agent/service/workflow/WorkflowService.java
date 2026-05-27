package com.finance.agent.service.workflow;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.workflow.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.persist.StateMachinePersister;
import org.springframework.statemachine.support.DefaultStateMachineContext;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流服务
 *
 * 管理工作流的生命周期，提供启动、查询、审批等操作
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowService {

    private final StateMachineFactory<WorkflowState, WorkflowEvent> voucherStateMachineFactory;
    private final StateMachinePersister<WorkflowState, WorkflowEvent, String> stateMachinePersister;
    private final ObjectMapper objectMapper;

    /**
     * 活跃的工作流实例缓存
     */
    private final Map<String, StateMachine<WorkflowState, WorkflowEvent>> workflowCache = new ConcurrentHashMap<>();

    /**
     * 工作流上下文缓存（用于持久化恢复）
     */
    private final Map<String, WorkflowContext> contextCache = new ConcurrentHashMap<>();

    /**
     * 启动凭证生成工作流
     *
     * @param sessionId 会话ID
     * @param userInput 用户输入
     * @return 工作流ID
     */
    public String startVoucherWorkflow(String sessionId, String userInput) {
        // 生成工作流ID
        String workflowId = "WF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // 创建工作流上下文
        WorkflowContext context = WorkflowContext.builder()
            .workflowId(workflowId)
            .workflowType(WorkflowContext.WorkflowType.VOUCHER_GENERATION)
            .sessionId(sessionId)
            .userInput(userInput)
            .createTime(LocalDateTime.now())
            .updateTime(LocalDateTime.now())
            .maxRetryCount(3)
            .build();

        // 创建状态机
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = voucherStateMachineFactory.getStateMachine(workflowId);

        // 设置初始上下文
        stateMachine.getExtendedState().getVariables().put(WorkflowContext.class.getSimpleName(), context);

        // 缓存
        workflowCache.put(workflowId, stateMachine);
        contextCache.put(workflowId, context);

        log.info("启动工作流: workflowId={}, userInput={}", workflowId, userInput);

        // 发送启动事件
        Message<WorkflowEvent> message = MessageBuilder
            .withPayload(WorkflowEvent.START)
            .setHeader(WorkflowContext.class.getSimpleName(), context)
            .build();

        stateMachine.start();
        stateMachine.sendEvent(message);

        return workflowId;
    }

    /**
     * 获取工作流状态
     *
     * @param workflowId 工作流ID
     * @return 工作流状态
     */
    public WorkflowStatus getWorkflowStatus(String workflowId) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.get(workflowId);
        WorkflowContext context = contextCache.get(workflowId);

        if (stateMachine == null || context == null) {
            return null;
        }

        WorkflowState state = stateMachine.getState().getId();
        WorkflowStatus status = WorkflowStatus.fromContext(context, state);

        // 如果有分录数据，解析并设置
        if (context.getEntriesJson() != null) {
            try {
                List<Map<String, Object>> entries = objectMapper.readValue(
                    context.getEntriesJson(),
                    new TypeReference<List<Map<String, Object>>>() {}
                );
                status.setEntries(entries);
            } catch (Exception e) {
                log.warn("解析分录数据失败", e);
            }
        }

        return status;
    }

    /**
     * 用户澄清
     *
     * @param workflowId 工作流ID
     * @param answer     用户回答
     */
    public void clarify(String workflowId, String answer) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.get(workflowId);
        WorkflowContext context = contextCache.get(workflowId);

        if (stateMachine == null || context == null) {
            throw new RuntimeException("工作流不存在: " + workflowId);
        }

        log.info("用户澄清: workflowId={}, answer={}", workflowId, answer);

        // 更新上下文
        context.setClarificationAnswer(answer);
        context.setUserInput(context.getUserInput() + " " + answer);

        // 发送澄清事件
        Message<WorkflowEvent> message = MessageBuilder
            .withPayload(WorkflowEvent.CLARIFY)
            .setHeader(WorkflowContext.class.getSimpleName(), context)
            .build();

        stateMachine.sendEvent(message);
    }

    /**
     * 审批通过
     *
     * @param workflowId 工作流ID
     * @param approver   审批人
     * @param comment    审批意见
     */
    public void approve(String workflowId, String approver, String comment) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.get(workflowId);
        WorkflowContext context = contextCache.get(workflowId);

        if (stateMachine == null || context == null) {
            throw new RuntimeException("工作流不存在: " + workflowId);
        }

        log.info("审批通过: workflowId={}, approver={}", workflowId, approver);

        // 更新上下文
        context.setApprover(approver);
        context.setApprovalComment(comment);
        context.setApprovalTime(LocalDateTime.now());

        // 发送审批通过事件
        Message<WorkflowEvent> message = MessageBuilder
            .withPayload(WorkflowEvent.APPROVE)
            .setHeader(WorkflowContext.class.getSimpleName(), context)
            .build();

        stateMachine.sendEvent(message);
    }

    /**
     * 审批拒绝
     *
     * @param workflowId 工作流ID
     * @param approver   审批人
     * @param comment    拒绝原因
     */
    public void reject(String workflowId, String approver, String comment) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.get(workflowId);
        WorkflowContext context = contextCache.get(workflowId);

        if (stateMachine == null || context == null) {
            throw new RuntimeException("工作流不存在: " + workflowId);
        }

        log.info("审批拒绝: workflowId={}, approver={}, reason={}", workflowId, approver, comment);

        // 更新上下文
        context.setApprover(approver);
        context.setApprovalComment(comment);
        context.setApprovalTime(LocalDateTime.now());

        // 发送审批拒绝事件
        Message<WorkflowEvent> message = MessageBuilder
            .withPayload(WorkflowEvent.REJECT)
            .setHeader(WorkflowContext.class.getSimpleName(), context)
            .build();

        stateMachine.sendEvent(message);
    }

    /**
     * 取消工作流
     *
     * @param workflowId 工作流ID
     */
    public void cancel(String workflowId) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.get(workflowId);
        WorkflowContext context = contextCache.get(workflowId);

        if (stateMachine == null || context == null) {
            throw new RuntimeException("工作流不存在: " + workflowId);
        }

        log.info("取消工作流: workflowId={}", workflowId);

        // 发送取消事件
        Message<WorkflowEvent> message = MessageBuilder
            .withPayload(WorkflowEvent.CANCEL)
            .setHeader(WorkflowContext.class.getSimpleName(), context)
            .build();

        stateMachine.sendEvent(message);
    }

    /**
     * 重试工作流
     *
     * @param workflowId 工作流ID
     */
    public void retry(String workflowId) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.get(workflowId);
        WorkflowContext context = contextCache.get(workflowId);

        if (stateMachine == null || context == null) {
            throw new RuntimeException("工作流不存在: " + workflowId);
        }

        if (!context.canRetry()) {
            throw new RuntimeException("已达到最大重试次数");
        }

        log.info("重试工作流: workflowId={}, retryCount={}", workflowId, context.getRetryCount() + 1);

        context.incrementRetry();
        context.setErrorMessage(null);
        context.setErrorStack(null);

        // 发送重试事件
        Message<WorkflowEvent> message = MessageBuilder
            .withPayload(WorkflowEvent.RETRY)
            .setHeader(WorkflowContext.class.getSimpleName(), context)
            .build();

        stateMachine.sendEvent(message);
    }

    /**
     * 清理已完成的工作流
     */
    public void cleanup(String workflowId) {
        StateMachine<WorkflowState, WorkflowEvent> stateMachine = workflowCache.remove(workflowId);
        contextCache.remove(workflowId);

        if (stateMachine != null) {
            stateMachine.stop();
            log.info("清理工作流: workflowId={}", workflowId);
        }
    }

    /**
     * 获取活跃工作流数量
     */
    public int getActiveWorkflowCount() {
        return workflowCache.size();
    }
}
