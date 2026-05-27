package com.finance.agent.core.agent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Agent 依赖配置
 *
 * 可配置化的 Agent 依赖关系，替代硬编码
 */
@Data
@Component
@ConfigurationProperties(prefix = "agent.dependency")
public class AgentDependencyConfig {

    /**
     * Agent 依赖关系映射
     * key: Agent类型
     * value: 依赖的Agent列表
     */
    private Map<String, List<String>> dependencies = new HashMap<>();

    /**
     * Agent 执行顺序权重（数字越小优先级越高）
     */
    private Map<String, Integer> executionOrder = new HashMap<>();

    /**
     * 默认依赖配置
     */
    {
        // 依赖关系：AUDIT依赖VOUCHER的结果
        dependencies.put("audit", Arrays.asList("voucher"));
        dependencies.put("tax", Arrays.asList("report"));

        // 执行顺序
        executionOrder.put("voucher", 10);
        executionOrder.put("report", 20);
        executionOrder.put("tax", 30);
        executionOrder.put("query", 15);
        executionOrder.put("audit", 40);
        executionOrder.put("vendor", 25);
        executionOrder.put("router", 100);
    }

    /**
     * 获取 Agent 的依赖列表
     */
    public List<AgentType> getDependencies(AgentType agentType) {
        List<String> deps = dependencies.get(agentType.getCode());
        if (deps == null || deps.isEmpty()) {
            return Collections.emptyList();
        }

        List<AgentType> result = new ArrayList<>();
        for (String dep : deps) {
            AgentType type = AgentType.fromCode(dep);
            if (type != null) {
                result.add(type);
            }
        }
        return result;
    }

    /**
     * 检查两个 Agent 之间是否存在依赖关系
     */
    public boolean hasDependency(AgentType agent1, AgentType agent2) {
        List<AgentType> deps1 = getDependencies(agent1);
        List<AgentType> deps2 = getDependencies(agent2);

        return deps1.contains(agent2) || deps2.contains(agent1);
    }

    /**
     * 检查一组 Agent 之间是否存在任何依赖关系
     */
    public boolean hasAnyDependency(List<AgentType> agents) {
        Set<AgentType> agentSet = new HashSet<>(agents);

        for (AgentType agent : agents) {
            List<AgentType> deps = getDependencies(agent);
            for (AgentType dep : deps) {
                if (agentSet.contains(dep)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * 获取执行顺序权重
     */
    public int getExecutionOrder(AgentType agentType) {
        return executionOrder.getOrDefault(agentType.getCode(), 50);
    }

    /**
     * 对 Agent 列表按执行顺序排序
     */
    public List<AgentType> sortByExecutionOrder(List<AgentType> agents) {
        List<AgentType> sorted = new ArrayList<>(agents);
        sorted.sort(Comparator.comparingInt(this::getExecutionOrder));
        return sorted;
    }

    /**
     * 构建执行计划（拓扑排序）
     */
    public List<AgentType> buildExecutionPlan(List<AgentType> agents) {
        if (agents.size() <= 1) {
            return agents;
        }

        // 检查是否有依赖
        if (!hasAnyDependency(agents)) {
            // 无依赖，按执行顺序排序
            return sortByExecutionOrder(agents);
        }

        // 有依赖，进行拓扑排序
        return topologicalSort(agents);
    }

    /**
     * 拓扑排序
     */
    private List<AgentType> topologicalSort(List<AgentType> agents) {
        Set<AgentType> agentSet = new HashSet<>(agents);
        Map<AgentType, Integer> inDegree = new HashMap<>();
        Map<AgentType, List<AgentType>> graph = new HashMap<>();

        // 初始化
        for (AgentType agent : agents) {
            inDegree.put(agent, 0);
            graph.put(agent, new ArrayList<>());
        }

        // 构建图
        for (AgentType agent : agents) {
            List<AgentType> deps = getDependencies(agent);
            for (AgentType dep : deps) {
                if (agentSet.contains(dep)) {
                    graph.get(dep).add(agent);
                    inDegree.merge(agent, 1, Integer::sum);
                }
            }
        }

        // Kahn's algorithm
        Queue<AgentType> queue = new LinkedList<>();
        for (Map.Entry<AgentType, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.add(entry.getKey());
            }
        }

        List<AgentType> result = new ArrayList<>();
        while (!queue.isEmpty()) {
            AgentType current = queue.poll();
            result.add(current);

            for (AgentType neighbor : graph.get(current)) {
                int newDegree = inDegree.get(neighbor) - 1;
                inDegree.put(neighbor, newDegree);
                if (newDegree == 0) {
                    queue.add(neighbor);
                }
            }
        }

        // 如果存在循环依赖，返回按执行顺序排序的结果
        if (result.size() != agents.size()) {
            log.warn("检测到循环依赖，使用执行顺序排序");
            return sortByExecutionOrder(agents);
        }

        return result;
    }

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AgentDependencyConfig.class);
}
