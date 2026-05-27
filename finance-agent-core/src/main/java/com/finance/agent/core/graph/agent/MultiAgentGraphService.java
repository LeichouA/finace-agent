package com.finance.agent.core.graph.agent;

import com.finance.agent.core.graph.*;
import com.finance.agent.core.graph.supervisor.Supervisor;
import com.finance.agent.core.graph.supervisor.SupervisorGraphBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.function.Function;

/**
 * 基于 Spring AI 的多 Agent 协作服务
 *
 * 将 Graph 框架与 Spring AI 集成，实现真正的 AI Agent 协作
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnBean(ChatModel.class)
public class MultiAgentGraphService {

    private final ChatModel chatModel;

    /**
     * 构建财务多 Agent 图
     */
    public CompiledGraph buildFinanceAgentGraph() {
        return SupervisorGraphBuilder.create()
            .name("FinanceAgentGraph")
            .maxIterations(10)
            // 凭证 Agent
            .addAgent("voucher_agent",
                "凭证专家：负责生成、修改、查询会计凭证",
                createAgentAction("""
                    你是凭证生成专家"小证"。根据用户描述生成会计凭证。
                    必须遵守借贷记账法：有借必有贷，借贷必相等。
                    """))
            // 查询 Agent
            .addAgent("query_agent",
                "查询专家：负责账务查询、科目余额、明细账查询",
                createAgentAction("""
                    你是账务查询专家"小查"。根据用户需求查询财务数据。
                    查询结果用表格展示，关键数据加粗标注。
                    """))
            // 报表 Agent
            .addAgent("report_agent",
                "报表专家：负责生成资产负债表、利润表等财务报表",
                createAgentAction("""
                    你是财务报表专家"小表"。根据账务数据生成财务报表。
                    确保报表平衡，资产负债表资产=负债+所有者权益。
                    """))
            // 税务 Agent
            .addAgent("tax_agent",
                "税务专家：负责税费计算、税务筹划、风险预警",
                createAgentAction("""
                    你是税务专家"小税"。根据业务计算各项税费。
                    遵守税法规定，预警税务风险。
                    """))
            // 审计 Agent
            .addAgent("audit_agent",
                "审计专家：负责合规审计、风险识别",
                createAgentAction("""
                    你是审计专家"小审"。审核财务数据合规性。
                    识别潜在风险，提供改进建议。
                    """))
            // 设置 LLM 路由
            .llm(createLlmRouter())
            .build();
    }

    /**
     * 创建 Agent Action
     */
    private NodeAction createAgentAction(String systemPrompt) {
        return state -> {
            String userInput = state.get("user_input");

            // 构建 LLM 消息
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt));

            // 添加历史消息
            @SuppressWarnings("unchecked")
            List<Map<String, String>> history = state.get("chat_history");
            if (history != null) {
                for (Map<String, String> msg : history) {
                    String role = msg.get("role");
                    String content = msg.get("content");
                    if ("user".equals(role)) {
                        messages.add(new UserMessage(content));
                    } else if ("assistant".equals(role)) {
                        messages.add(new AssistantMessage(content));
                    }
                }
            }

            // 添加当前用户输入
            messages.add(new UserMessage(userInput));

            // 调用 LLM
            ChatResponse chatResponse = chatModel.call(new Prompt(messages));
            String response = chatResponse.getResult().getOutput().getText();

            // 更新状态
            state.set("agent_response", response);
            state.set("task_done", true);

            return state;
        };
    }

    /**
     * 创建 LLM 路由函数
     */
    private Function<String, String> createLlmRouter() {
        return prompt -> ChatClient.create(chatModel).prompt()
                .user(prompt)
                .call()
                .content();
    }

    /**
     * 执行多 Agent 对话
     *
     * @param userInput 用户输入
     * @return 执行结果
     */
    public Map<String, Object> chat(String userInput) {
        CompiledGraph graph = buildFinanceAgentGraph();

        GraphState initialState = DefaultGraphState.builder()
            .put("user_input", userInput)
            .put("chat_history", new ArrayList<>())
            .build();

        // 添加回调
        graph.beforeNode(ctx ->
            log.info("开始执行节点: {}, 步骤: {}", ctx.getNodeName(), ctx.getStep())
        );
        graph.afterNode(ctx ->
            log.info("节点执行完成: {}, 耗时: {}ms", ctx.getNodeName(), ctx.getDurationMs())
        );
        graph.onError(ctx -> {
            log.error("节点执行错误: {}", ctx.getNodeName(), ctx.getException());
            // 可以设置恢复策略
        });

        // 执行
        GraphState result = graph.invoke(initialState);

        // 构建返回结果
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("response", result.get("agent_response"));
        output.put("agent_history", result.get("__agent_history__"));
        output.put("route_reason", result.get("__route_reason__"));
        output.put("execution_history", graph.getExecutionHistory());

        return output;
    }

    /**
     * 流式执行（返回中间状态）
     */
    public Iterator<Map<String, Object>> streamChat(String userInput) {
        CompiledGraph graph = buildFinanceAgentGraph();

        GraphState initialState = DefaultGraphState.builder()
            .put("user_input", userInput)
            .build();

        Iterator<GraphState> stateIterator = graph.stream(initialState);

        // 转换为输出迭代器
        return new Iterator<Map<String, Object>>() {
            @Override
            public boolean hasNext() {
                return stateIterator.hasNext();
            }

            @Override
            public Map<String, Object> next() {
                GraphState state = stateIterator.next();
                Map<String, Object> output = new LinkedHashMap<>();
                output.put("current_node", state.get("__current_agent__"));
                output.put("partial_response", state.get("agent_response"));
                return output;
            }
        };
    }
}
