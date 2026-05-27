package com.finance.agent.core.graph.supervisor;

import com.finance.agent.core.graph.GraphState;
import com.finance.agent.core.graph.NodeAction;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Supervisor Agent 协调器
 *
 * 类似 LangGraph 的 Supervisor 模式，负责:
 * 1. 接收用户请求
 * 2. 路由到合适的专业 Agent
 * 3. 汇总各 Agent 执行结果
 * 4. 决定下一步行动
 */
@Slf4j
public class Supervisor {

    /**
     * 可用的 Agent 列表
     */
    private final Map<String, AgentDefinition> agents = new LinkedHashMap<>();

    /**
     * 路由函数
     */
    private Function<GraphState, RouteDecision> router;

    /**
     * LLM 调用函数（用于智能路由）
     */
    private Function<String, String> llmFunction;

    /**
     * 最大迭代次数
     */
    private int maxIterations = 10;

    /**
     * 注册 Agent
     */
    public Supervisor registerAgent(AgentDefinition agent) {
        agents.put(agent.getName(), agent);
        log.info("Registered agent: {}", agent.getName());
        return this;
    }

    /**
     * 注册 Agent（简化版）
     */
    public Supervisor registerAgent(String name, String description, NodeAction action) {
        return registerAgent(new AgentDefinition(name, description, action));
    }

    /**
     * 设置路由函数
     */
    public Supervisor setRouter(Function<GraphState, RouteDecision> router) {
        this.router = router;
        return this;
    }

    /**
     * 设置 LLM 函数（用于智能路由）
     */
    public Supervisor setLlmFunction(Function<String, String> llmFunction) {
        this.llmFunction = llmFunction;
        return this;
    }

    /**
     * 设置最大迭代次数
     */
    public Supervisor setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
        return this;
    }

    /**
     * 构建路由节点 Action
     */
    public NodeAction buildRouterAction() {
        return state -> {
            RouteDecision decision = decideRoute(state);

            log.info("Router decision: next={}, reason={}",
                decision.getNextAgent(), decision.getReason());

            state.set("__next_agent__", decision.getNextAgent());
            state.set("__route_reason__", decision.getReason());
            state.set("__route_finished__", decision.isFinished());

            return state;
        };
    }

    /**
     * 构建 Agent 执行节点
     */
    public NodeAction buildAgentAction(String agentName) {
        AgentDefinition agent = agents.get(agentName);
        if (agent == null) {
            throw new IllegalArgumentException("Agent not found: " + agentName);
        }

        return state -> {
            log.info("Executing agent: {}", agentName);

            // 记录执行历史
            @SuppressWarnings("unchecked")
            List<String> history = state.get("__agent_history__");
            if (history == null) {
                history = new ArrayList<>();
                state.set("__agent_history__", history);
            }
            history.add(agentName);

            // 执行 Agent
            GraphState result = agent.getAction().apply(state);

            // 记录输出
            @SuppressWarnings("unchecked")
            Map<String, Object> outputs = state.get("__agent_outputs__");
            if (outputs == null) {
                outputs = new LinkedHashMap<>();
                state.set("__agent_outputs__", outputs);
            }
            outputs.put(agentName, result.getAll());

            return result;
        };
    }

    /**
     * 决定路由
     */
    private RouteDecision decideRoute(GraphState state) {
        // 如果设置了自定义路由函数，优先使用
        if (router != null) {
            return router.apply(state);
        }

        // 否则使用 LLM 智能路由
        if (llmFunction != null) {
            return llmRoute(state);
        }

        // 默认：检查是否完成
        Boolean finished = state.get("__route_finished__");
        if (Boolean.TRUE.equals(finished)) {
            return RouteDecision.finish("任务已完成");
        }

        // 获取下一个 Agent
        String nextAgent = state.get("__next_agent__");
        if (nextAgent != null && agents.containsKey(nextAgent)) {
            return RouteDecision.toAgent(nextAgent, "按计划执行");
        }

        return RouteDecision.finish("无可用 Agent");
    }

    /**
     * LLM 智能路由
     */
    private RouteDecision llmRoute(GraphState state) {
        String userInput = state.get("user_input");
        String history = formatHistory(state);

        String prompt = buildRoutePrompt(userInput, history);
        String response = llmFunction.apply(prompt);

        return parseRouteResponse(response);
    }

    /**
     * 构建路由提示词
     */
    private String buildRoutePrompt(String userInput, String history) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是一个任务路由器，需要决定下一步应该由哪个 Agent 处理。\n\n");
        sb.append("可用的 Agent:\n");

        for (AgentDefinition agent : agents.values()) {
            sb.append("- ").append(agent.getName())
              .append(": ").append(agent.getDescription()).append("\n");
        }

        sb.append("\n- FINISH: 任务已完成，结束执行\n");

        sb.append("\n当前用户输入: ").append(userInput).append("\n");
        sb.append("执行历史: ").append(history).append("\n");

        sb.append("\n请返回 JSON 格式: {\"next\": \"Agent名称或FINISH\", \"reason\": \"原因\"}\n");
        sb.append("只返回 JSON，不要其他内容。");

        return sb.toString();
    }

    /**
     * 解析路由响应
     */
    private RouteDecision parseRouteResponse(String response) {
        // 简单的 JSON 解析
        try {
            String next = extractJsonValue(response, "next");
            String reason = extractJsonValue(response, "reason");

            if ("FINISH".equalsIgnoreCase(next)) {
                return RouteDecision.finish(reason);
            }

            if (agents.containsKey(next)) {
                return RouteDecision.toAgent(next, reason);
            }

            return RouteDecision.finish("无法识别的 Agent: " + next);
        } catch (Exception e) {
            log.warn("Failed to parse route response: {}", response, e);
            return RouteDecision.finish("解析失败");
        }
    }

    /**
     * 提取 JSON 值
     */
    private String extractJsonValue(String json, String key) {
        String pattern = "\"" + key + "\"\\s*:\\s*\"([^\"]+)\"";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : null;
    }

    /**
     * 格式化执行历史
     */
    private String formatHistory(GraphState state) {
        @SuppressWarnings("unchecked")
        List<String> history = state.get("__agent_history__");
        if (history == null || history.isEmpty()) {
            return "无";
        }
        return String.join(" -> ", history);
    }

    /**
     * 获取所有 Agent 名称
     */
    public Set<String> getAgentNames() {
        return Collections.unmodifiableSet(agents.keySet());
    }

    /**
     * Agent 定义
     */
    @Getter
    public static class AgentDefinition {
        private final String name;
        private final String description;
        private final NodeAction action;

        public AgentDefinition(String name, String description, NodeAction action) {
            this.name = name;
            this.description = description;
            this.action = action;
        }
    }

    /**
     * 路由决策
     */
    @Getter
    public static class RouteDecision {
        private final String nextAgent;
        private final String reason;
        private final boolean finished;

        private RouteDecision(String nextAgent, String reason, boolean finished) {
            this.nextAgent = nextAgent;
            this.reason = reason;
            this.finished = finished;
        }

        public static RouteDecision toAgent(String agentName, String reason) {
            return new RouteDecision(agentName, reason, false);
        }

        public static RouteDecision finish(String reason) {
            return new RouteDecision(null, reason, true);
        }
    }
}
