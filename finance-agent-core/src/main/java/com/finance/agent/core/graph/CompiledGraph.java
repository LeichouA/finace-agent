package com.finance.agent.core.graph;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.function.Consumer;

/**
 * 编译后的可执行图
 *
 * 线程安全，可复用执行
 */
@Slf4j
public class CompiledGraph {

    private final StateGraph graph;
    private final List<StateReducer> reducers;

    /**
     * 节点执行前回调
     */
    private Consumer<NodeExecutionContext> beforeNode;

    /**
     * 节点执行后回调
     */
    private Consumer<NodeExecutionContext> afterNode;

    /**
     * 错误处理回调
     */
    private Consumer<ErrorContext> onError;

    @Getter
    private final List<ExecutionRecord> executionHistory = Collections.synchronizedList(new ArrayList<>());

    CompiledGraph(StateGraph graph) {
        this.graph = graph;
        this.reducers = new ArrayList<>(graph.getReducers());
        if (this.reducers.isEmpty()) {
            this.reducers.add(StateReducer.defaultReducer());
        }
    }

    /**
     * 设置节点执行前回调
     */
    public CompiledGraph beforeNode(Consumer<NodeExecutionContext> callback) {
        this.beforeNode = callback;
        return this;
    }

    /**
     * 设置节点执行后回调
     */
    public CompiledGraph afterNode(Consumer<NodeExecutionContext> callback) {
        this.afterNode = callback;
        return this;
    }

    /**
     * 设置错误处理回调
     */
    public CompiledGraph onError(Consumer<ErrorContext> callback) {
        this.onError = callback;
        return this;
    }

    /**
     * 执行图
     *
     * @param initialState 初始状态
     * @return 最终状态
     */
    public GraphState invoke(GraphState initialState) {
        log.info("Starting graph execution: {}", graph.getName());

        GraphState state = initialState.copy();
        String currentNode = graph.getEntryNode();
        int stepCount = 0;
        final int maxSteps = 100; // 防止无限循环

        while (currentNode != null && stepCount < maxSteps) {
            stepCount++;

            StateGraph.Node node = graph.getNodes().get(currentNode);
            if (node == null) {
                throw new IllegalStateException("Node not found: " + currentNode);
            }

            // 记录执行开始
            long startTime = System.currentTimeMillis();
            NodeExecutionContext ctx = new NodeExecutionContext(
                currentNode, node.getDescription(), stepCount, state
            );

            try {
                // 执行前回调
                if (beforeNode != null) {
                    beforeNode.accept(ctx);
                }

                log.debug("Executing node: {} (step {})", currentNode, stepCount);

                // 执行节点
                GraphState update = node.getAction().apply(state);

                // 应用归约器
                for (StateReducer reducer : reducers) {
                    state = reducer.reduce(state, update);
                }

                // 记录执行
                long duration = System.currentTimeMillis() - startTime;
                recordExecution(currentNode, stepCount, duration, null);

                // 执行后回调
                ctx = new NodeExecutionContext(currentNode, node.getDescription(), stepCount, state);
                ctx.setDurationMs(duration);
                if (afterNode != null) {
                    afterNode.accept(ctx);
                }

                // 检查是否为终点
                if (graph.getFinishNodes().contains(currentNode)) {
                    log.info("Reached finish node: {}", currentNode);
                    break;
                }

                // 计算下一个节点
                currentNode = getNextNode(currentNode, state);

            } catch (Exception e) {
                long duration = System.currentTimeMillis() - startTime;
                recordExecution(currentNode, stepCount, duration, e.getMessage());

                if (onError != null) {
                    ErrorContext errorCtx = new ErrorContext(
                        currentNode, stepCount, state, e
                    );
                    onError.accept(errorCtx);

                    // 如果错误处理返回了恢复状态
                    if (errorCtx.getRecoveryState() != null) {
                        state = errorCtx.getRecoveryState();
                        currentNode = errorCtx.getNextNode();
                        continue;
                    }
                }

                throw new GraphExecutionException(
                    "Node execution failed: " + currentNode, e
                );
            }
        }

        if (stepCount >= maxSteps) {
            throw new IllegalStateException("Max steps exceeded: " + maxSteps);
        }

        log.info("Graph execution completed: {} steps", stepCount);
        return state;
    }

    /**
     * 流式执行（返回中间状态）
     */
    public Iterator<GraphState> stream(GraphState initialState) {
        return new GraphStreamIterator(initialState);
    }

    /**
     * 获取下一个节点
     */
    private String getNextNode(String currentNode, GraphState state) {
        List<StateGraph.Edge> edgeList = graph.getEdges().get(currentNode);

        if (edgeList == null || edgeList.isEmpty()) {
            // 没有边，可能是终点
            return null;
        }

        for (StateGraph.Edge edge : edgeList) {
            if (edge.getTargetNode() != null) {
                // 普通边
                return edge.getTargetNode();
            } else if (edge.getCondition() != null) {
                // 条件边
                String result = edge.getCondition().apply(state);
                String nextNode = edge.getMappings().get(result);
                if (nextNode == null) {
                    nextNode = edge.getMappings().get("default");
                }
                if (nextNode != null && !nextNode.equals("END")) {
                    return nextNode;
                }
                if ("END".equals(nextNode)) {
                    return null;
                }
            }
        }

        return null;
    }

    /**
     * 记录执行历史
     */
    private void recordExecution(String node, int step, long durationMs, String error) {
        executionHistory.add(new ExecutionRecord(node, step, durationMs, error));
    }

    /**
     * 节点执行上下文
     */
    @Getter
    public static class NodeExecutionContext {
        private final String nodeName;
        private final String nodeDescription;
        private final int step;
        private final GraphState state;
        private long durationMs;

        public NodeExecutionContext(String nodeName, String nodeDescription,
                                    int step, GraphState state) {
            this.nodeName = nodeName;
            this.nodeDescription = nodeDescription;
            this.step = step;
            this.state = state;
        }

        public void setDurationMs(long durationMs) {
            this.durationMs = durationMs;
        }
    }

    /**
     * 错误上下文
     */
    @Getter
    public static class ErrorContext {
        private final String nodeName;
        private final int step;
        private final GraphState state;
        private final Exception exception;
        private GraphState recoveryState;
        private String nextNode;

        public ErrorContext(String nodeName, int step,
                           GraphState state, Exception exception) {
            this.nodeName = nodeName;
            this.step = step;
            this.state = state;
            this.exception = exception;
        }

        /**
         * 设置恢复状态（用于错误恢复）
         */
        public void setRecovery(GraphState recoveryState, String nextNode) {
            this.recoveryState = recoveryState;
            this.nextNode = nextNode;
        }
    }

    /**
     * 执行记录
     */
    @Getter
    public static class ExecutionRecord {
        private final String nodeName;
        private final int step;
        private final long durationMs;
        private final String error;
        private final long timestamp;

        public ExecutionRecord(String nodeName, int step, long durationMs, String error) {
            this.nodeName = nodeName;
            this.step = step;
            this.durationMs = durationMs;
            this.error = error;
            this.timestamp = System.currentTimeMillis();
        }
    }

    /**
     * 图执行异常
     */
    public static class GraphExecutionException extends RuntimeException {
        public GraphExecutionException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * 流式迭代器
     */
    private class GraphStreamIterator implements Iterator<GraphState> {
        private GraphState state;
        private String currentNode;
        private int stepCount = 0;

        GraphStreamIterator(GraphState initialState) {
            this.state = initialState.copy();
            this.currentNode = graph.getEntryNode();
        }

        @Override
        public boolean hasNext() {
            return currentNode != null && stepCount < 100;
        }

        @Override
        public GraphState next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }

            StateGraph.Node node = graph.getNodes().get(currentNode);
            GraphState update = node.getAction().apply(state);

            for (StateReducer reducer : reducers) {
                state = reducer.reduce(state, update);
            }

            if (graph.getFinishNodes().contains(currentNode)) {
                currentNode = null;
            } else {
                currentNode = getNextNode(currentNode, state);
            }

            stepCount++;
            return state.copy();
        }
    }
}
