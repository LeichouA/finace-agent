package com.finance.agent.core.workflow.config;

import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.persist.StateMachinePersister;
import org.springframework.statemachine.support.DefaultExtendedState;
import org.springframework.statemachine.support.DefaultStateMachineContext;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流持久化配置
 *
 * 默认使用内存持久化，生产环境可切换为 Redis
 */
@Configuration
public class WorkflowPersistenceConfig {

    private static final Logger log = LoggerFactory.getLogger(WorkflowPersistenceConfig.class);

    /**
     * 简单的内存持久化器
     */
    @Bean
    public StateMachinePersister<WorkflowState, WorkflowEvent, String> stateMachinePersister() {
        return new InMemoryStateMachinePersister();
    }

    /**
     * 内存状态持久化器实现
     */
    public static class InMemoryStateMachinePersister implements StateMachinePersister<WorkflowState, WorkflowEvent, String> {

        private static final Logger log = LoggerFactory.getLogger(InMemoryStateMachinePersister.class);

        private final Map<String, WorkflowState> stateStore = new ConcurrentHashMap<>();
        private final Map<String, Map<String, Object>> contextStore = new ConcurrentHashMap<>();

        @Override
        public void persist(StateMachine<WorkflowState, WorkflowEvent> stateMachine, String workflowId) {
            WorkflowState state = stateMachine.getState().getId();
            stateStore.put(workflowId, state);

            // 复制扩展状态变量
            Map<String, Object> variables = new HashMap<>();
            stateMachine.getExtendedState().getVariables().forEach((k, v) -> {
                if (k instanceof String) {
                    variables.put((String) k, v);
                }
            });
            contextStore.put(workflowId, variables);

            log.debug("持久化工作流状态: id={}, state={}", workflowId, state);
        }

        @Override
        public StateMachine<WorkflowState, WorkflowEvent> restore(
                StateMachine<WorkflowState, WorkflowEvent> stateMachine, String workflowId) {

            WorkflowState state = stateStore.get(workflowId);
            Map<String, Object> variables = contextStore.get(workflowId);

            if (state != null && variables != null) {
                DefaultExtendedState extendedState = new DefaultExtendedState();
                extendedState.getVariables().putAll(variables);

                stateMachine.getStateMachineAccessor().doWithAllRegions(accessor -> {
                    accessor.resetStateMachine(new DefaultStateMachineContext<>(
                        state, null, null, extendedState
                    ));
                });

                log.debug("恢复工作流状态: id={}, state={}", workflowId, state);
            }

            return stateMachine;
        }
    }
}
