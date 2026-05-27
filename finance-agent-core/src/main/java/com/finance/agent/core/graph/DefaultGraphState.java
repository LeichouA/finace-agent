package com.finance.agent.core.graph;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 默认状态实现
 *
 * 基于 ConcurrentHashMap 的线程安全状态存储
 */
@Slf4j
public class DefaultGraphState implements GraphState {

    private final Map<String, Object> data;

    public DefaultGraphState() {
        this.data = new ConcurrentHashMap<>();
    }

    public DefaultGraphState(Map<String, Object> initialData) {
        this.data = new ConcurrentHashMap<>(initialData);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String key) {
        return (T) data.get(key);
    }

    @Override
    public <T> void set(String key, T value) {
        data.put(key, value);
        log.trace("State updated: {} = {}", key, value);
    }

    @Override
    public Map<String, Object> getAll() {
        return Collections.unmodifiableMap(data);
    }

    @Override
    public void merge(GraphState other) {
        if (other != null) {
            data.putAll(other.getAll());
        }
    }

    @Override
    public GraphState copy() {
        return new DefaultGraphState(this.data);
    }

    /**
     * 创建 Builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder 模式
     */
    public static class Builder {
        private final Map<String, Object> data = new HashMap<>();

        public Builder put(String key, Object value) {
            data.put(key, value);
            return this;
        }

        public Builder putAll(Map<String, Object> map) {
            data.putAll(map);
            return this;
        }

        public DefaultGraphState build() {
            return new DefaultGraphState(data);
        }
    }

    @Override
    public String toString() {
        return "GraphState" + data;
    }
}
