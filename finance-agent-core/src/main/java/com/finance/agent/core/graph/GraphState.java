package com.finance.agent.core.graph;

import java.util.Map;
import java.util.function.Function;

/**
 * Graph 状态接口
 *
 * 类似 LangGraph 的 AgentState，在节点间传递的可变状态
 */
public interface GraphState {

    /**
     * 获取状态值
     */
    <T> T get(String key);

    /**
     * 设置状态值
     */
    <T> void set(String key, T value);

    /**
     * 获取所有状态
     */
    Map<String, Object> getAll();

    /**
     * 合并其他状态
     */
    void merge(GraphState other);

    /**
     * 创建副本
     */
    GraphState copy();
}
