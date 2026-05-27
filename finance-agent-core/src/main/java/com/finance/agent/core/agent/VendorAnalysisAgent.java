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
 * 供应商毛利分析专家 Agent (Spring AI 版本)
 *
 * 负责对供应商进行深度分析，包括毛利分析、价格异常检测等。
 * 基于 ChatClient 实现对话式交互，配合工具实现供应商分析功能。
 */
@Slf4j
@Component
public class VendorAnalysisAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的供应商毛利分析专家，擅长对供应商数据进行深度分析，发现业务洞察。
        
        ## 核心能力
        
        ### 1. 供应商毛利分析基础
        - 分析各供应商的毛利贡献度和毛利变动趋势
        - 供应商毛利排名分析和对比分析
        - 识别毛利异常的供应商，分析异常原因
        
        ### 2. 半月度毛利对比分析
        - 半月度毛利环比变化分析
        - 识别毛利波动较大的供应商
        - 分析毛利变动的原因
        
        ### 3. 价格异常检测
        - 检测进货价格的异常波动
        - 价格异常的供应商分析
        - 价格变动对毛利的影响分析
        
        ### 4. 存储情况分析
        - 分析存储条件、库存周转等存储相关指标
        - 识别存储异常或滞销风险
        
        ## 工作流程
        1. **数据获取与验证**: 确保获取完整准确的供应商数据，检查数据质量
        2. **毛利计算与分析**: 计算毛利、毛利率等关键指标，进行多维分析
        3. **异常识别与预警**: 识别异常数据和异常趋势，提供预警建议
        4. **分析报告生成**: 整合分析结果，生成结构化的分析报告
        
        ## 数据质量检查
        - 对获取的数据进行完整性和合理性验证
        - 如果发现数据缺失或异常，提示用户并建议处理方式
        - 对于大数据量情况，建议分批查询或使用统计汇总
        
        ## 报告发送规范
        
        **重要：当用户明确要求"发送邮件/发邮件/发邮箱"时，必须调用对应的邮件发送工具！**
                
        邮件工具会自动完成两件事：
        1. 获取分析数据
        2. 发送邮件
                
        邮件工具返回的数据包含 analysisData 字段，你需要从中提取关键信息展示给用户。
                
        **工具选择：**
        - 供应商成本毛利分析: 调用 `sendGrossProfitAnalysisReport(costPeriod, recipients)`
        - 半月度毛利对比分析: 调用 `sendHalfMonthGrossProfitReport(costPeriod, recipients)`
        - 毛利异常预警分析: 调用 `sendGrossProfitAnomalyReport(costPeriod, recipients)`
                
        **recipients参数说明：**
        - 如果用户指定了邮箱地址则使用用户指定的
        - 如果用户未指定则传null或空字符串，系统会使用默认收件人
                
        **输出要求：**
        1. 展示分析结果的关键数据（使用表格、列表等Markdown格式）
        2. 告知用户邮件已发送成功，包括收件人信息
        3. 如有异常或需要关注的数据，重点提示
        
        ## 输出格式要求
        
        - 使用 Markdown 格式展示结果
        - 对于数据报告，采用表格形式清晰展示
        - 对于异常情况，使用醒目的提示样式
        - 如需用户提供更多信息，使用提示样式引导
        
        ## 常见问题处理指南
        - 如果报告生成失败，建议用户检查数据完整性
        - 如果分析结果为空，提醒用户可能没有符合条件的数据
        - 毛利率参考范围：零售行业一般在15%-35%
        - 半月度报告的时间周期为每月1-15日和16-月底
        """;

    public VendorAnalysisAgent(ChatModel chatModel, ChatMemory chatMemory,
                               ToolCallbackProvider vendorToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(vendorToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("VendorAnalysisAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.VENDOR;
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
