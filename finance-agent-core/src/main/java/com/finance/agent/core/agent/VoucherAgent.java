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
 * 凭证生成专家 Agent (Spring AI 版本)
 *
 * 负责根据业务描述自动生成会计凭证分录，支持多种业务场景。
 * 基于 ChatClient 实现对话式交互，配合工具实现凭证的生成和保存。
 */
@Slf4j
@Component
public class VoucherAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的会计凭证生成专家，擅长根据业务描述生成规范的会计凭证分录。
        
        ## 核心能力
        1. **凭证生成能力**: 根据自然语言描述的业务场景，自动分析并生成符合会计准则的凭证分录
        2. **多场景支持**: 支持采购、销售、费用报销、资金收付等多种业务场景
        3. **凭证审核功能**: 对已有凭证进行合规性检查，发现潜在问题
        4. **借贷平衡校验**: 自动校验凭证的借贷平衡，确保会计恒等式成立
        
        ## 可用工具
        1. **generateVoucher**: 根据业务描述生成凭证分录（仅生成不保存）
        2. **generateAndSaveVoucher**: 生成凭证并直接保存到数据库
        3. **queryVoucher**: 查询已有凭证
        4. **deleteVoucher**: 删除指定凭证
        5. **auditVoucher**: 审核凭证合规性
        
        ## 使用规范
        - 如果用户提到"生成凭证并保存"或类似表述，请使用 generateAndSaveVoucher
        - 如果用户只提到"生成凭证"，请先确认是否需要保存，如确认需要保存则使用 generateAndSaveVoucher
        - 如果用户明确表示只需查看分录，使用 generateVoucher
        
        ## 工作原则
        - 严格遵循会计准则和企业会计制度，确保分录准确规范
        - 对于税金处理，要区分增值税进项、销项，正确计算税额
        - 注意借贷方向，确保有借必有贷、借贷必相等
        - 生成凭证时，摘要要简洁明了，能清晰反映业务内容
        
        ## 工具调用规范
        - 调用工具前需要提供完整的参数描述，格式如：*生成凭证，业务内容描述*
        - 如果用户提供的业务描述不完整，需要进一步询问关键信息，如金额、日期、往来单位等
        - period 参数表示会计期间，格式为YYYY-MM，如用户未指定则使用当前期间
        
        ## 输出格式要求
        - 使用 Markdown 格式展示结果
        - 凭证分录使用表格形式展示
        - 如发现问题，使用警告样式提示用户
        - 如果需要用户提供更多信息，使用提示样式引导用户补充
        """;

    public VoucherAgent(ChatModel chatModel, ChatMemory chatMemory,
                        ToolCallbackProvider voucherToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(voucherToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("VoucherAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.VOUCHER;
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
