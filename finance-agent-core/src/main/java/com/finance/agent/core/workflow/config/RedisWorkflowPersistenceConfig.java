package com.finance.agent.core.workflow.config;

import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.persist.StateMachinePersister;
import org.springframework.statemachine.support.DefaultExtendedState;
import org.springframework.statemachine.support.DefaultStateMachineContext;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * Redis 工作流持久化配置
 *
 * 启用条件: 配置 spring.data.redis.host
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
@ConditionalOnClass(RedisConnectionFactory.class)
@ConditionalOnProperty(name = "spring.data.redis.host")
public class RedisWorkflowPersistenceConfig {

    private final ObjectMapper objectMapper;

    @Bean
    public RedisTemplate<String, String> workflowRedisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new StringRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new StringRedisSerializer());
        return template;
    }

    @Bean
    public StateMachinePersister<WorkflowState, WorkflowEvent, String> redisStateMachinePersister(
            @Qualifier("workflowRedisTemplate") RedisTemplate<String, String> redisTemplate) {
        return new RedisStateMachinePersister(redisTemplate, objectMapper);
    }

    /**
     * Redis 状态持久化器实现
     */
    @RequiredArgsConstructor
    public static class RedisStateMachinePersister implements StateMachinePersister<WorkflowState, WorkflowEvent, String> {

        private static final String KEY_PREFIX = "workflow:";
        private static final String STATE_SUFFIX = ":state";
        private static final String CONTEXT_SUFFIX = ":context";
        private static final Duration EXPIRE_TIME = Duration.ofHours(24);

        private final RedisTemplate<String, String> redisTemplate;
        private final ObjectMapper objectMapper;

        @Override
        public void persist(StateMachine<WorkflowState, WorkflowEvent> stateMachine, String workflowId) {
            try {
                String stateKey = KEY_PREFIX + workflowId + STATE_SUFFIX;
                WorkflowState state = stateMachine.getState().getId();
                redisTemplate.opsForValue().set(stateKey, state.name(), EXPIRE_TIME);

                String contextKey = KEY_PREFIX + workflowId + CONTEXT_SUFFIX;

                // 复制扩展状态变量
                Map<String, Object> variables = new HashMap<>();
                stateMachine.getExtendedState().getVariables().forEach((k, v) -> {
                    if (k instanceof String) {
                        variables.put((String) k, v);
                    }
                });

                String contextJson = objectMapper.writeValueAsString(variables);
                redisTemplate.opsForValue().set(contextKey, contextJson, EXPIRE_TIME);

                log.debug("Redis持久化工作流: id={}, state={}", workflowId, state);
            } catch (Exception e) {
                log.error("Redis持久化失败: id={}", workflowId, e);
                throw new RuntimeException("持久化工作流失败", e);
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        public StateMachine<WorkflowState, WorkflowEvent> restore(
                StateMachine<WorkflowState, WorkflowEvent> stateMachine, String workflowId) {
            try {
                String stateKey = KEY_PREFIX + workflowId + STATE_SUFFIX;
                String contextKey = KEY_PREFIX + workflowId + CONTEXT_SUFFIX;

                String stateName = redisTemplate.opsForValue().get(stateKey);
                String contextJson = redisTemplate.opsForValue().get(contextKey);

                if (stateName != null && contextJson != null) {
                    WorkflowState state = WorkflowState.valueOf(stateName);
                    Map<String, Object> variables = objectMapper.readValue(contextJson, Map.class);

                    DefaultExtendedState extendedState = new DefaultExtendedState();
                    extendedState.getVariables().putAll(variables);

                    stateMachine.getStateMachineAccessor().doWithAllRegions(accessor -> {
                        accessor.resetStateMachine(new DefaultStateMachineContext<>(
                            state, null, null, extendedState
                        ));
                    });

                    log.debug("Redis恢复工作流: id={}, state={}", workflowId, state);
                }

                return stateMachine;
            } catch (Exception e) {
                log.error("Redis恢复失败: id={}", workflowId, e);
                throw new RuntimeException("恢复工作流失败", e);
            }
        }
    }
}
