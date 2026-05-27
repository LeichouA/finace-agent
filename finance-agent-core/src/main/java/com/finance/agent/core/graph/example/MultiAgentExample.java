package com.finance.agent.core.graph.example;

import com.finance.agent.core.graph.*;
import com.finance.agent.core.graph.supervisor.Supervisor;
import com.finance.agent.core.graph.supervisor.SupervisorGraphBuilder;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * 多 Agent 协作示例
 *
 * 演示如何使用 Graph 框架构建财务智能体协作系统
 */
@Slf4j
public class MultiAgentExample {

    public static void main(String[] args) {
        // 示例1: 简单的线性工作流
        simpleLinearWorkflow();

        System.out.println("\n" + "=".repeat(60) + "\n");

        // 示例2: 条件分支工作流
        conditionalWorkflow();

        System.out.println("\n" + "=".repeat(60) + "\n");

        // 示例3: Supervisor 多 Agent 协作
        supervisorMultiAgent();
    }

    /**
     * 示例1: 简单线性工作流
     *
     * 用户输入 -> 意图解析 -> 实体提取 -> 生成凭证 -> 保存
     */
    private static void simpleLinearWorkflow() {
        System.out.println("【示例1: 简单线性工作流】");

        StateGraph graph = new StateGraph("VoucherWorkflow")
            // 添加节点
            .addNode("parse_intent", "解析意图", state -> {
                String input = state.get("user_input");
                System.out.println("  [parse_intent] 解析用户输入: " + input);

                // 模拟解析逻辑
                String intent = input.contains("凭证") ? "GENERATE_VOUCHER" : "QUERY";
                state.set("intent", intent);
                return state;
            })
            .addNode("extract_entities", "提取实体", state -> {
                String input = state.get("user_input");
                System.out.println("  [extract_entities] 提取实体...");

                // 模拟实体提取
                state.set("amount", extractAmount(input));
                state.set("counterparty", extractCounterparty(input));
                return state;
            })
            .addNode("generate_voucher", "生成凭证", state -> {
                System.out.println("  [generate_voucher] 生成凭证...");
                String amount = state.get("amount");
                String counterparty = state.get("counterparty");

                // 模拟生成分录
                List<Map<String, Object>> entries = List.of(
                    Map.of("account", "银行存款", "debit", amount, "credit", "0"),
                    Map.of("account", "实收资本", "debit", "0", "credit", amount)
                );
                state.set("entries", entries);
                state.set("voucher_no", "V-2024-001");
                return state;
            })
            .addNode("save", "保存凭证", state -> {
                System.out.println("  [save] 保存凭证到数据库...");
                state.set("saved", true);
                state.set("message", "凭证保存成功");
                return state;
            })
            // 添加边
            .addEdge("parse_intent", "extract_entities")
            .addEdge("extract_entities", "generate_voucher")
            .addEdge("generate_voucher", "save")
            // 设置入口和出口
            .setEntryPoint("parse_intent")
            .addFinish("save");

        // 编译并执行
        CompiledGraph compiled = graph.compile();

        // 添加执行回调
        compiled.beforeNode(ctx ->
            System.out.println("[开始] 执行节点: " + ctx.getNodeName())
        );
        compiled.afterNode(ctx ->
            System.out.println("[完成] 节点: " + ctx.getNodeName() + " 耗时: " + ctx.getDurationMs() + "ms")
        );

        // 初始状态
        GraphState initialState = DefaultGraphState.builder()
            .put("user_input", "今天收到张三投资款100万元")
            .build();

        // 执行
        GraphState result = compiled.invoke(initialState);

        System.out.println("\n最终结果:");
        System.out.println("  凭证号: " + result.get("voucher_no"));
        System.out.println("  分录: " + result.get("entries"));
        System.out.println("  消息: " + result.get("message"));

        // 输出可视化
        System.out.println("\n图结构可视化:\n" + graph.visualize());
    }

    /**
     * 示例2: 条件分支工作流
     *
     * 根据金额大小决定是否需要审批
     */
    private static void conditionalWorkflow() {
        System.out.println("【示例2: 条件分支工作流】");

        StateGraph graph = new StateGraph("VoucherWithApproval")
            // 添加节点
            .addNode("parse", "解析", state -> {
                System.out.println("  [parse] 解析输入...");
                state.set("amount", 150000); // 15万，需要审批
                return state;
            })
            .addNode("validate", "校验借贷", state -> {
                System.out.println("  [validate] 校验借贷平衡...");
                state.set("balanced", true);
                return state;
            })
            .addNode("direct_save", "直接保存", state -> {
                System.out.println("  [direct_save] 小额凭证直接保存...");
                state.set("message", "保存成功");
                return state;
            })
            .addNode("await_approval", "等待审批", state -> {
                System.out.println("  [await_approval] 大额凭证等待审批...");
                state.set("need_approval", true);
                state.set("approver", "财务总监");
                return state;
            })
            .addNode("approved_save", "审批后保存", state -> {
                System.out.println("  [approved_save] 审批通过，保存凭证...");
                state.set("message", "审批通过，保存成功");
                return state;
            })
            // 设置入口
            .setEntryPoint("parse")
            // 普通边
            .addEdge("parse", "validate")
            // 条件边：根据金额判断
            .addConditionalEdges("validate", state -> {
                Integer amount = state.get("amount");
                return amount > 100000 ? "need_approval" : "no_approval";
            }, Map.of(
                "need_approval", "await_approval",
                "no_approval", "direct_save"
            ))
            // 审批后保存
            .addEdge("await_approval", "approved_save")
            // 设置终点
            .addFinish("direct_save")
            .addFinish("approved_save");

        CompiledGraph compiled = graph.compile();

        GraphState result = compiled.invoke(DefaultGraphState.builder().build());

        System.out.println("\n最终结果:");
        System.out.println("  需要审批: " + result.get("need_approval"));
        System.out.println("  审批人: " + result.get("approver"));
        System.out.println("  消息: " + result.get("message"));

        System.out.println("\n图结构可视化:\n" + graph.visualize());
    }

    /**
     * 示例3: Supervisor 多 Agent 协作
     *
     * Supervisor 根据用户意图路由到不同的专业 Agent
     */
    private static void supervisorMultiAgent() {
        System.out.println("【示例3: Supervisor 多 Agent 协作】");

        // 使用 Builder 构建
        CompiledGraph graph = SupervisorGraphBuilder.create()
            .name("FinanceMultiAgent")
            .maxIterations(5)
            // 注册专业 Agent
            .addAgent("voucher_agent", "凭证专家：负责生成和管理会计凭证",
                state -> {
                    System.out.println("  [VoucherAgent] 处理凭证任务...");
                    String input = state.get("user_input");
                    state.set("voucher_result", "凭证已生成: V-2024-002");
                    state.set("task_done", true);
                    return state;
                })
            .addAgent("query_agent", "查询专家：负责账务查询和数据分析",
                state -> {
                    System.out.println("  [QueryAgent] 处理查询任务...");
                    state.set("query_result", "银行存款余额: 1,000,000.00");
                    state.set("task_done", true);
                    return state;
                })
            .addAgent("report_agent", "报表专家：负责生成财务报表",
                state -> {
                    System.out.println("  [ReportAgent] 生成报表...");
                    state.set("report_result", "资产负债表已生成");
                    state.set("task_done", true);
                    return state;
                })
            // 设置路由逻辑
            .router(state -> {
                // 检查是否完成
                Boolean done = state.get("task_done");
                if (Boolean.TRUE.equals(done)) {
                    return Supervisor.RouteDecision.finish("任务完成");
                }

                // 根据意图路由
                String input = state.get("user_input");
                if (input == null) {
                    return Supervisor.RouteDecision.finish("无输入");
                }

                if (input.contains("凭证") || input.contains("记账")) {
                    return Supervisor.RouteDecision.toAgent("voucher_agent", "用户需要生成凭证");
                } else if (input.contains("查询") || input.contains("余额")) {
                    return Supervisor.RouteDecision.toAgent("query_agent", "用户需要查询数据");
                } else if (input.contains("报表") || input.contains("资产负债")) {
                    return Supervisor.RouteDecision.toAgent("report_agent", "用户需要生成报表");
                }

                return Supervisor.RouteDecision.finish("无法识别意图");
            })
            .build();

        // 测试不同场景
        String[] testCases = {
            "帮我生成一张收款凭证",
            "查询银行存款余额",
            "生成资产负债表"
        };

        for (String input : testCases) {
            System.out.println("\n--- 测试: " + input + " ---");

            GraphState state = DefaultGraphState.builder()
                .put("user_input", input)
                .build();

            GraphState result = graph.invoke(state);

            System.out.println("执行历史: " + result.get("__agent_history__"));
            System.out.println("路由原因: " + result.get("__route_reason__"));

            // 打印结果
            if (result.get("voucher_result") != null) {
                System.out.println("凭证结果: " + result.get("voucher_result"));
            }
            if (result.get("query_result") != null) {
                System.out.println("查询结果: " + result.get("query_result"));
            }
            if (result.get("report_result") != null) {
                System.out.println("报表结果: " + result.get("report_result"));
            }
        }
    }

    // 辅助方法
    private static String extractAmount(String input) {
        // 简单提取金额
        if (input.contains("100万")) return "1,000,000.00";
        if (input.contains("50万")) return "500,000.00";
        return "0.00";
    }

    private static String extractCounterparty(String input) {
        if (input.contains("张三")) return "张三";
        if (input.contains("李四")) return "李四";
        return "未知";
    }
}
