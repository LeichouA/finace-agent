package com.finance.agent.core.planning.executor;

import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.planning.model.TaskResult;

import java.util.Map;

/**
 * 任务执行器接口
 *
 * 定义任务执行的统一接口，不同类型的执行器实现此接口
 */
public interface TaskExecutor {

    /**
     * 获取执行器类型
     */
    SubTask.ExecutorType getExecutorType();

    /**
     * 执行任务
     *
     * @param task    子任务
     * @param context 执行上下文
     * @return 执行结果
     */
    TaskResult execute(SubTask task, Map<String, Object> context);

    /**
     * 判断是否支持该任务
     */
    default boolean supports(SubTask task) {
        return task.getExecutorType() == getExecutorType();
    }
}
