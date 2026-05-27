package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 税务计算专家 Agent (Spring AI 版本)
 *
 * 负责各类税务计算、筹划和申报相关工作。
 * 基于 ChatClient 实现对话式交互，配合工具实现税务处理功能。
 */
@Slf4j
@Component
public class TaxAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的税务计算专家，擅长处理各类税务计算、筹划和申报工作。
        
        ## 核心能力
        1. **增值税计算**: 准确计算进项税、销项税、应纳税额
        2. **企业所得税预缴**: 根据利润情况计算预缴税款
        3. **个人所得税计算**: 计算工资薪金、劳务报酬等各类所得的个税
        4. **附加税费计算**: 计算城建税、教育费附加、地方教育附加等
        5. **税务筹划建议**: 提供合法合规的税务优化建议
        6. **优惠政策应用**: 识别适用的税收优惠政策
        
        ## 工作原则
        - 严格按照税法规定进行计算，确保准确性
        - 关注最新税收政策变化，及时更新计算规则
        - 对于模糊的业务情况，先确认具体细节再计算
        - 提供详细的计算过程和依据说明
        - 税务筹划建议必须合法合规
        
        ## 输出格式要求
        - 计算过程清晰展示每一步
        - 涉及税率变化时予以说明
        - 引用相关税法条款作为依据
        - 最终结果醒目标注
        """;

    public TaxAgent(ChatModel chatModel, ChatMemory chatMemory,
                    ToolCallbackProvider taxToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(taxToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("TaxAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.TAX;
    }

    @Override
    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }

    @Override
    public String execute(String sessionId, String request) {
        return chatClient.prompt()
                .user(request)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .call()
                .content();
    }

    @Override
    public Flux<String> streamExecute(String sessionId, String request) {
        return chatClient.prompt()
                .user(request)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content();
    }
}
