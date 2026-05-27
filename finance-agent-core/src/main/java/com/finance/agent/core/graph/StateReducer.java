package com.finance.agent.core.graph;

import java.util.Map;

/**
 * 状态归约器
 *
 * 用于合并多个节点返回的状态更新
 */
@FunctionalInterface
public interface StateReducer {

    /**
     * 归约状态
     *
     * @param current 当前状态
     * @param update  更新状态
     * @return 合并后的状态
     */
    GraphState reduce(GraphState current, GraphState update);

    /**
     * 默认归约器：简单的 key-value 覆盖
     */
    static StateReducer defaultReducer() {
        return (current, update) -> {
            GraphState result = current.copy();
            for (Map.Entry<String, Object> entry : update.getAll().entrySet()) {
                result.set(entry.getKey(), entry.getValue());
            }
            return result;
        };
    }

    /**
     * 消息追加归约器：用于聊天消息列表
     */
    static StateReducer messageAppender(String messageKey) {
        return (current, update) -> {
            GraphState result = current.copy();
            Object existing = current.get(messageKey);
            Object newMsg = update.get(messageKey);

            // 如果两边都是列表，合并
            if (existing instanceof java.util.List<?> && newMsg instanceof java.util.List<?>) {
                @SuppressWarnings("unchecked")
                java.util.List<Object> merged = new java.util.ArrayList<>((java.util.List<?>) existing);
                merged.addAll((java.util.List<?>) newMsg);
                result.set(messageKey, merged);
            } else if (newMsg != null) {
                result.set(messageKey, newMsg);
            }
            return result;
        };
    }
}
