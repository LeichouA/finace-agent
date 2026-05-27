package com.finance.agent.core.planning.executor;

import com.finance.agent.core.planning.model.SubTask;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务执行器注册中心
 *
 * 管理所有可用的任务执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaskExecutorRegistry {

    private final List<TaskExecutor> executors;
    private final Map<SubTask.ExecutorType, TaskExecutor> executorMap = new HashMap<>();

    @PostConstruct
    public void init() {
        for (TaskExecutor executor : executors) {
            executorMap.put(executor.getExecutorType(), executor);
            log.info("注册任务执行器: {} -> {}", executor.getExecutorType(), executor.getClass().getSimpleName());
        }
    }

    /**
     * 获取执行器
     */
    public TaskExecutor getExecutor(SubTask.ExecutorType type) {
        return executorMap.get(type);
    }

    /**
     * 获取执行器（根据任务）
     */
    public TaskExecutor getExecutor(SubTask task) {
        return getExecutor(task.getExecutorType());
    }

    /**
     * 判断是否有对应执行器
     */
    public boolean hasExecutor(SubTask.ExecutorType type) {
        return executorMap.containsKey(type);
    }
}
