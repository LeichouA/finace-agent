package com.finance.agent.core.graph.supervisor;

import com.finance.agent.core.graph.*;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Supervisor Graph 构建器
 *
 * 快速构建基于 Supervisor 模式的多 Agent 协作图
 */
public class SupervisorGraphBuilder {

    private final Supervisor supervisor = new Supervisor();

    private String name = "MultiAgentGraph";
    private int maxIterations = 10;

    /**
     * 设置图名称
     */
    public SupervisorGraphBuilder name(String name) {
        this.name = name;
        return this;
    }

    /**
     * 添加 Agent
     */
    public SupervisorGraphBuilder addAgent(String name, String description, NodeAction action) {
        supervisor.registerAgent(name, description, action);
        return this;
    }

    /**
     * 添加 Agent（带系统提示词）
     */
    public SupervisorGraphBuilder addAgent(String name, String description,
                                           String systemPrompt, NodeAction action) {
        supervisor.registerAgent(new Supervisor.AgentDefinition(
            name, description, wrapWithPrompt(systemPrompt, action)
        ));
        return this;
    }

    /**
     * 设置路由函数
     */
    public SupervisorGraphBuilder router(java.util.function.Function<GraphState, Supervisor.RouteDecision> router) {
        supervisor.setRouter(router);
        return this;
    }

    /**
     * 设置 LLM 函数
     */
    public SupervisorGraphBuilder llm(java.util.function.Function<String, String> llmFunction) {
        supervisor.setLlmFunction(llmFunction);
        return this;
    }

    /**
     * 设置最大迭代次数
     */
    public SupervisorGraphBuilder maxIterations(int max) {
        this.maxIterations = max;
        supervisor.setMaxIterations(max);
        return this;
    }

    /**
     * 构建并编译图
     */
    public CompiledGraph build() {
        StateGraph graph = new StateGraph(name);

        // 1. 添加 Supervisor 路由节点
        graph.addNode("supervisor", "路由决策", supervisor.buildRouterAction());

        // 2. 为每个 Agent 添加节点
        for (String agentName : supervisor.getAgentNames()) {
            graph.addNode(agentName, supervisor.buildAgentAction(agentName));
        }

        // 3. 设置入口点
        graph.setEntryPoint("supervisor");

        // 4. 添加条件边：supervisor -> agent/finish
        Map<String, String> routeMappings = new LinkedHashMap<>();

        // 为每个 Agent 添加映射
        for (String agentName : supervisor.getAgentNames()) {
            routeMappings.put(agentName, agentName);
        }
        // 添加结束映射
        routeMappings.put("FINISH", "END");

        graph.addConditionalEdges("supervisor", state -> {
            Boolean finished = state.get("__route_finished__");
            if (Boolean.TRUE.equals(finished)) {
                return "FINISH";
            }

            String nextAgent = state.get("__next_agent__");
            if (nextAgent != null && supervisor.getAgentNames().contains(nextAgent)) {
                return nextAgent;
            }

            // 检查迭代次数
            @SuppressWarnings("unchecked")
            java.util.List<String> history = state.get("__agent_history__");
            if (history != null && history.size() >= maxIterations) {
                return "FINISH";
            }

            return "FINISH";
        }, routeMappings);

        // 5. 每个 Agent 执行完后回到 supervisor
        for (String agentName : supervisor.getAgentNames()) {
            graph.addEdge(agentName, "supervisor");
        }

        // 6. 设置终点
        graph.addFinish("supervisor"); // 当 supervisor 返回 FINISH 时结束

        return graph.compile();
    }

    /**
     * 用系统提示词包装 Action
     */
    private NodeAction wrapWithPrompt(String systemPrompt, NodeAction action) {
        return state -> {
            // 将系统提示词设置到状态中
            state.set("__current_agent_prompt__", systemPrompt);
            return action.apply(state);
        };
    }

    /**
     * 创建 Builder
     */
    public static SupervisorGraphBuilder create() {
        return new SupervisorGraphBuilder();
    }
}
