package com.finance.agent.core.reflection;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

/**
 * 凭证反思 Agent (Spring AI 版本)
 *
 * 审查凭证分录的正确性，用 LLM 进行自我反思
 * 基于 ChatClient 替代原有的 @SystemMessage/@UserMessage 接口
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherReflectionAgent {

    private final ChatModel chatModel;

    String SYSTEM_PROMPT = """
        你是一位资深财务审核员，负责审查 AI 生成的会计凭证分录。

        ## 审查维度

        1. **借贷方向正确性**
           - 资产增加记借方，减少记贷方
           - 负债增加记贷方，减少记借方
           - 收入增加记贷方，减少记借方
           - 费用增加记借方，减少记贷方
           - 所有者权益增加记贷方，减少记借方

        2. **科目选择合理性**
           - 科目是否与业务性质匹配
           - 是否选用了最合适的明细科目
           - 是否遗漏了必要的税金科目

        3. **金额计算准确性**
           - 借贷是否平衡
           - 税金计算是否准确（增值税率13%/9%/6%）
           - 金额拆分是否正确

        4. **摘要规范性**
           - 摘要是否清晰描述了业务内容
           - 是否包含必要的往来单位信息

        5. **业务完整性**
           - 是否遗漏了必要的分录（如税金分录）
           - 是否需要同时处理其他关联业务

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
          "suggestion": "综合改进建议（如果passed为true则为空字符串）",
          "revisedEntries": "如果有问题，给出修正后的分录JSON数组，否则为null"
        }
        ```

        ## 判断标准
        - score >= 80 且无 CRITICAL 问题 → passed = true
        - score < 80 或有 CRITICAL 问题 → passed = false
        """;

    /**
     * 审查凭证分录
     *
     * @param voucherInfo 凭证信息
     * @return 审查结果
     */
    public String reflect(String voucherInfo) {
        return ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .build()
                .prompt()
                .user(voucherInfo)
                .call()
                .content();
    }
}
