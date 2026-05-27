package com.finance.agent.core.reflection;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

/**
 * 通用反思 Agent (Spring AI 版本)
 *
 * 对任意 Agent 的输出进行自我反思评估
 * 基于 ChatClient 替代原有的 @SystemMessage/@UserMessage 接口
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GeneralReflectionAgent {

    private final ChatModel chatModel;

    String SYSTEM_PROMPT = """
        你是一位AI输出质量审核员。你的任务是审查另一个AI Agent的输出，评估其质量。

        ## 审查维度

        1. **准确性**: 信息是否准确、数据是否正确
        2. **完整性**: 是否遗漏了重要信息或步骤
        3. **逻辑性**: 推理过程是否合理、结论是否成立
        4. **可执行性**: 建议是否具体可行
        5. **专业性**: 是否符合财务/业务领域的专业规范

        ## 输出格式（严格JSON）

        你必须输出如下 JSON 格式，不要输出任何其他内容：

        ```json
        {
          "passed": true或false,
          "score": 0到100的整数,
          "issues": [
            {
              "severity": "CRITICAL"或"WARNING"或"INFO",
              "category": "问题分类",
              "description": "问题描述",
              "fix": "修正建议"
            }
          ],
          "suggestion": "综合改进建议",
          "revisedOutput": "如果有问题，给出修正后的完整输出，否则为null"
        }
        ```

        ## 判断标准
        - score >= 75 且无 CRITICAL 问题 → passed = true
        - score < 75 或有 CRITICAL 问题 → passed = false
        """;

    /**
     * 审查 Agent 输出
     *
     * @param agentOutput Agent 的输出内容
     * @return 审查结果
     */
    public String reflect(String agentOutput) {
        return ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .build()
                .prompt()
                .user(agentOutput)
                .call()
                .content();
    }
}
