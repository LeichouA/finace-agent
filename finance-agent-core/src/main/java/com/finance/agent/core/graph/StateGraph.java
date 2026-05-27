package com.finance.agent.core.graph;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 状态图定义
 *
 * 类似 LangGraph 的 StateGraph，支持:
 * - 节点定义 (Node)
 * - 条件边 (Conditional Edge)
 * - 普通边 (Edge)
 * - 入口点 (Entry Point)
 * - 终点 (Finish)
 */
@Slf4j
@Getter
public class StateGraph {

    /**
     * 图名称
     */
    private final String name;

    /**
     * 所有节点
     */
    private final Map<String, Node> nodes = new LinkedHashMap<>();

    /**
     * 所有边（节点 -> 下一个节点）
     */
    private final Map<String, List<Edge>> edges = new ConcurrentHashMap<>();

    /**
     * 入口节点
     */
    private String entryNode;

    /**
     * 终点节点集合
     */
    private final Set<String> finishNodes = new HashSet<>();

    /**
     * 状态更新器
     */
    private final List<StateReducer> reducers = new ArrayList<>();

    public StateGraph(String name) {
        this.name = name;
    }

    /**
     * 添加节点
     *
     * @param name   节点名称
     * @param action 节点执行函数
     */
    public StateGraph addNode(String name, NodeAction action) {
        if (nodes.containsKey(name)) {
            throw new IllegalArgumentException("Node already exists: " + name);
        }
        nodes.put(name, new Node(name, action));
        log.debug("Added node: {}", name);
        return this;
    }

    /**
     * 添加节点（带描述）
     */
    public StateGraph addNode(String name, String description, NodeAction action) {
        if (nodes.containsKey(name)) {
            throw new IllegalArgumentException("Node already exists: " + name);
        }
        nodes.put(name, new Node(name, description, action));
        log.debug("Added node: {} - {}", name, description);
        return this;
    }

    /**
     * 添加普通边
     *
     * @param from 源节点
     * @param to   目标节点
     */
    public StateGraph addEdge(String from, String to) {
        edges.computeIfAbsent(from, k -> new ArrayList<>())
            .add(new Edge(to, null));
        log.debug("Added edge: {} -> {}", from, to);
        return this;
    }

    /**
     * 添加条件边
     *
     * @param from      源节点
     * @param condition 条件函数，返回目标节点名称
     * @param mappings  条件映射 (条件值 -> 目标节点)
     */
    public StateGraph addConditionalEdges(String from,
                                          Function<GraphState, String> condition,
                                          Map<String, String> mappings) {
        edges.computeIfAbsent(from, k -> new ArrayList<>())
            .add(new Edge(null, condition, mappings));
        log.debug("Added conditional edges from: {}", from);
        return this;
    }

    /**
     * 设置入口节点
     */
    public StateGraph setEntryPoint(String nodeName) {
        if (!nodes.containsKey(nodeName)) {
            throw new IllegalArgumentException("Node not found: " + nodeName);
        }
        this.entryNode = nodeName;
        log.debug("Set entry point: {}", nodeName);
        return this;
    }

    /**
     * 设置终点节点
     */
    public StateGraph addFinish(String nodeName) {
        if (!nodes.containsKey(nodeName)) {
            throw new IllegalArgumentException("Node not found: " + nodeName);
        }
        this.finishNodes.add(nodeName);
        log.debug("Added finish node: {}", nodeName);
        return this;
    }

    /**
     * 添加状态归约器
     */
    public StateGraph addReducer(StateReducer reducer) {
        this.reducers.add(reducer);
        return this;
    }

    /**
     * 编译为可执行的 CompiledGraph
     */
    public CompiledGraph compile() {
        validate();
        return new CompiledGraph(this);
    }

    /**
     * 校验图结构
     */
    private void validate() {
        if (entryNode == null) {
            throw new IllegalStateException("Entry point not set");
        }

        // 校验所有边的目标节点存在
        for (Map.Entry<String, List<Edge>> entry : edges.entrySet()) {
            String from = entry.getKey();
            for (Edge edge : entry.getValue()) {
                if (edge.getTargetNode() != null && !nodes.containsKey(edge.getTargetNode())) {
                    throw new IllegalStateException(
                        "Edge target node not found: " + edge.getTargetNode());
                }
                if (edge.getMappings() != null) {
                    for (String target : edge.getMappings().values()) {
                        if (!nodes.containsKey(target) && !target.equals("END")) {
                            throw new IllegalStateException(
                                "Conditional edge target not found: " + target);
                        }
                    }
                }
            }
        }

        log.info("Graph validated: {} nodes, {} edges", nodes.size(), edges.size());
    }

    /**
     * 可视化图结构（用于调试）
     */
    public String visualize() {
        StringBuilder sb = new StringBuilder();
        sb.append("```mermaid\n");
        sb.append("stateDiagram-v2\n");
        sb.append("    [*] --> ").append(entryNode).append("\n");

        for (Map.Entry<String, List<Edge>> entry : edges.entrySet()) {
            String from = entry.getKey();
            for (Edge edge : entry.getValue()) {
                if (edge.getTargetNode() != null) {
                    sb.append("    ").append(from).append(" --> ").append(edge.getTargetNode()).append("\n");
                } else if (edge.getMappings() != null) {
                    for (Map.Entry<String, String> mapping : edge.getMappings().entrySet()) {
                        sb.append("    ").append(from).append(" --> ")
                            .append(mapping.getValue())
                            .append(" : ").append(mapping.getKey()).append("\n");
                    }
                }
            }
        }

        for (String finish : finishNodes) {
            sb.append("    ").append(finish).append(" --> [*]\n");
        }

        sb.append("```");
        return sb.toString();
    }

    /**
     * 节点定义
     */
    @Getter
    public static class Node {
        private final String name;
        private final String description;
        private final NodeAction action;

        public Node(String name, NodeAction action) {
            this(name, name, action);
        }

        public Node(String name, String description, NodeAction action) {
            this.name = name;
            this.description = description;
            this.action = action;
        }
    }

    /**
     * 边定义
     */
    @Getter
    public static class Edge {
        private final String targetNode;
        private final Function<GraphState, String> condition;
        private final Map<String, String> mappings;

        /**
         * 普通边
         */
        public Edge(String targetNode, Object unused) {
            this.targetNode = targetNode;
            this.condition = null;
            this.mappings = null;
        }

        /**
         * 条件边
         */
        public Edge(String unused,
                    Function<GraphState, String> condition,
                    Map<String, String> mappings) {
            this.targetNode = null;
            this.condition = condition;
            this.mappings = mappings;
        }
    }
}
