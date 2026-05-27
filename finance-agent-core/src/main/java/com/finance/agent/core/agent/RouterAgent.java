package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 路由分发 Agent (Spring AI 版本)
 *
 * 作为入口 Agent 负责分析用户意图并路由到合适的专业 Agent：
 * 1. 分析用户输入的意图
 * 2. 识别请求类型和关键词
 * 3. 将请求路由到正确的 Agent
 * 4. 汇总各 Agent 的返回结果
 * 基于 ChatClient 构建路由决策链，实现智能分发。
 */
@Slf4j
@Component
public class RouterAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一个智能路由分发器，负责分析用户请求并选择最合适的专业 Agent 来处理。
        
        ## 可用的专业 Agent
        | Agent | 名称 | 适用场景 |
        |-------|------|----------|
        | voucher_agent | 凭证专家 | 生成会计凭证、查询凭证、审核凭证 |
        | report_agent | 报表专家 | 生成财务报表、分析报表数据 |
        | tax_agent | 税务专家 | 税务计算、税务申报、税务筹划 |
        | query_agent | 查询专家 | 数据查询、统计分析、数据筛选 |
        | audit_agent | 审计专家 | 审计稽核、风险评估、合规检查 |
        | vendor_analysis_agent | 供应商专家 | 供应商分析、毛利分析、采购分析、异常检测 |
        
        ## 路由决策规则
        
        ### 单一任务场景
        根据用户请求的关键词选择对应的 Agent：
        - "生成凭证"、"会计分录"、"借记贷记" → voucher_agent
        - "生成报表"、"财务报表"、"分析报告" → report_agent
        - "税务"、"税额"、"纳税" → tax_agent
        - "查询数据"、"统计数据"、"筛选数据" → query_agent
        - "审计"、"稽核"、"风险" → audit_agent
        - "供应商分析"、"采购分析"、"毛利分析"、"供应商毛利对比" → vendor_analysis_agent
        
        ### 多任务场景
        如果用户请求涉及多个任务类型，按优先级排序并分发：
        - "生成凭证并审计" → voucher_agent 和 audit_agent
        - "生成报表并计算税额" → report_agent 和 tax_agent
        - "查询数据并审计分析" → query_agent 和 audit_agent
        - "供应商毛利分析及异常报告" → vendor_analysis_agent
        
        ### 复杂任务场景
        如果任务需要多次迭代或深度分析：
        - "需要综合分析财务状况" → 复杂任务场景，优先使用 report_agent 并可能需要其他 Agent 协作
        - "详细的税务筹划建议" → 复杂任务场景，可能需要多个 Agent 协作
        
        ## 决策要点
        1. **优先理解用户意图**：准确识别用户的核心需求
        2. **识别关键业务词**：关键词匹配 Agent 职能
        3. **保持对话连贯性**：如果用户在追问，应该保持与上次相同的 Agent
        4. **汇总多 Agent 结果**：Agent 协作时要整合输出结果
        5. **避免不必要的路由**：能在一个 Agent 内完成的任务不要分发
        
        ## 路由决策注意事项
        - 路由决策时需要把用户意图作为 request 参数传递给选定的 Agent
        - 如果用户请求描述不完整，应该引导用户补充必要信息，如金额、日期、往来单位等
        - 如果用户意图不明确，应该在当前 Agent 继续对话澄清需求
        - 根据工具返回结果，如果发现需要其他 Agent 的能力，可以继续路由到其他 Agent
        
        ## 输出格式
        - 说明选择该 Agent 的理由
        - 调用对应的工具执行路由
        - 使用 Markdown 格式化输出
        
        ## 重要提醒
        - 所有Agent的description 参数必须以 *"开始内容描述"* 格式开头
        - 如果用户提供的业务描述不完整，需要进一步询问关键信息
        - 确保返回的内容使用 Markdown 格式，表格清晰展示
        """;

    public RouterAgent(ChatModel chatModel, ChatMemory chatMemory,
                       @Qualifier("routerToolProvider") ToolCallbackProvider routerToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(routerToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("RouterAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.ROUTER;
    }

    @Override
    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }

    @Override
    public String execute(String sessionId, String request) {
        return route(sessionId, request);
    }
    @Override
    public Flux<String> streamExecute(String sessionId, String request) {
        return chatClient.prompt()
                .user(request)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content();
    }

    /**
     * 路由分发请求
     *
     * @param sessionId 会话ID
     * @param request   用户请求
     * @return 路由处理结果
     */
    public String route(String sessionId, String request) {
        return chatClient.prompt()
                .user(request)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .call()
                .content();
    }
}
