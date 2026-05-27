package com.finance.agent.core.planning.config;

import com.finance.agent.core.planning.action.*;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.StateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.guard.Guard;

import java.math.BigDecimal;

/**
 * 任务规划工作流状态机配置
 *
 * 定义复杂任务的规划、执行、调整、汇总流程
 */
@Slf4j
@Configuration
@EnableStateMachineFactory(name = "planningStateMachineFactory")
@RequiredArgsConstructor
public class PlanningWorkflowStateMachineConfig extends StateMachineConfigurerAdapter<WorkflowState, WorkflowEvent> {

    private final DecomposeTasksAction decomposeTasksAction;
    private final GeneratePlanAction generatePlanAction;
    private final ExecutePlanAction executePlanAction;
    private final AdjustPlanAction adjustPlanAction;
    private final AggregateResultsAction aggregateResultsAction;

    @Override
    public void configure(StateMachineStateConfigurer<WorkflowState, WorkflowEvent> states) throws Exception {
        states
            .withStates()
            .initial(WorkflowState.INIT)
            .state(WorkflowState.RUNNING)
            .state(WorkflowState.PLANNING_TASKS, decomposeTasksAction)
            .state(WorkflowState.GENERATING_PLAN, generatePlanAction)
            .state(WorkflowState.EXECUTING_PLAN, executePlanAction)
            .state(WorkflowState.ADJUSTING_PLAN, adjustPlanAction)
            .state(WorkflowState.AGGREGATING_RESULTS, aggregateResultsAction)
            .state(WorkflowState.PAUSED)
            .end(WorkflowState.COMPLETED)
            .end(WorkflowState.FAILED)
            .end(WorkflowState.CANCELLED);
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<WorkflowState, WorkflowEvent> transitions) throws Exception {
        transitions
            // ========== 启动流程 ==========
            .withExternal()
                .source(WorkflowState.INIT).target(WorkflowState.PLANNING_TASKS)
                .event(WorkflowEvent.START)
                .and()
            // ========== 任务分解 ==========
            .withExternal()
                .source(WorkflowState.PLANNING_TASKS).target(WorkflowState.GENERATING_PLAN)
                .event(WorkflowEvent.TASKS_DECOMPOSED)
                .and()
            .withExternal()
                .source(WorkflowState.PLANNING_TASKS).target(WorkflowState.FAILED)
                .event(WorkflowEvent.DECOMPOSITION_FAILED)
                .and()
            // ========== 生成计划 ==========
            .withExternal()
                .source(WorkflowState.GENERATING_PLAN).target(WorkflowState.EXECUTING_PLAN)
                .event(WorkflowEvent.PLAN_GENERATED)
                .and()
            .withExternal()
                .source(WorkflowState.GENERATING_PLAN).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 执行计划 ==========
            .withExternal()
                .source(WorkflowState.EXECUTING_PLAN).target(WorkflowState.AGGREGATING_RESULTS)
                .event(WorkflowEvent.PLAN_COMPLETED)
                .and()
            .withExternal()
                .source(WorkflowState.EXECUTING_PLAN).target(WorkflowState.ADJUSTING_PLAN)
                .event(WorkflowEvent.PLAN_ADJUSTMENT_NEEDED)
                .and()
            .withExternal()
                .source(WorkflowState.EXECUTING_PLAN).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 调整计划 ==========
            .withExternal()
                .source(WorkflowState.ADJUSTING_PLAN).target(WorkflowState.EXECUTING_PLAN)
                .event(WorkflowEvent.PLAN_ADJUSTED)
                .and()
            .withExternal()
                .source(WorkflowState.ADJUSTING_PLAN).target(WorkflowState.AGGREGATING_RESULTS)
                .event(WorkflowEvent.RESULTS_AGGREGATED)
                .and()
            .withExternal()
                .source(WorkflowState.ADJUSTING_PLAN).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 汇总结果 ==========
            .withExternal()
                .source(WorkflowState.AGGREGATING_RESULTS).target(WorkflowState.COMPLETED)
                .event(WorkflowEvent.RESULTS_AGGREGATED)
                .guard(allTasksCompletedGuard())
                .and()
            .withExternal()
                .source(WorkflowState.AGGREGATING_RESULTS).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 暂停/恢复 ==========
            .withExternal()
                .source(WorkflowState.RUNNING).target(WorkflowState.PAUSED)
                .event(WorkflowEvent.PAUSE)
                .and()
            .withExternal()
                .source(WorkflowState.PAUSED).target(WorkflowState.RUNNING)
                .event(WorkflowEvent.RESUME)
                .and()
            // ========== 取消 ==========
            .withExternal()
                .source(WorkflowState.PLANNING_TASKS).target(WorkflowState.CANCELLED)
                .event(WorkflowEvent.CANCEL)
                .and()
            .withExternal()
                .source(WorkflowState.EXECUTING_PLAN).target(WorkflowState.CANCELLED)
                .event(WorkflowEvent.CANCEL)
                .and()
            // ========== 失败重试 ==========
            .withExternal()
                .source(WorkflowState.FAILED).target(WorkflowState.PLANNING_TASKS)
                .event(WorkflowEvent.RETRY)
                .guard(retryGuard())
                .and();
    }

    /**
     * 判断所有任务是否完成
     */
    @Bean("planningAllTasksCompletedGuard")
    public Guard<WorkflowState, WorkflowEvent> allTasksCompletedGuard() {
        return context -> {
            WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

            if (ctx == null || ctx.getExecutionPlan() == null) {
                return true;
            }

            // 至少有一个成功的任务
            return ctx.getExecutionPlan().getSubTasks().stream()
                .anyMatch(t -> t.getStatus() == com.finance.agent.core.planning.model.SubTask.TaskStatus.SUCCESS);
        };
    }

    /**
     * 判断是否可以重试
     */
    @Bean("planningRetryGuard")
    public Guard<WorkflowState, WorkflowEvent> retryGuard() {
        return context -> {
            WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);
            return ctx != null && ctx.canRetry();
        };
    }
}
