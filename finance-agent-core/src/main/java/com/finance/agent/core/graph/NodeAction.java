package com.finance.agent.core.graph;

/**
 * 节点执行函数
 *
 * 接收当前状态，返回更新后的状态
 */
@FunctionalInterface
public interface NodeAction {

    /**
     * 执行节点逻辑
     *
     * @param state 当前状态
     * @return 更新后的状态（可以是同一个对象或新对象）
     */
    GraphState apply(GraphState state);
}
