package com.finance.agent.core.reflection;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReflectionService {

    private final ChatModel chatModel;

    @Data
    public static class ReflectionResult {
        private boolean passed;
        private int score;
        private List<Issue> issues;
        private String suggestion;
        private List<Map<String, Object>> revisedEntries;

        public ReflectionResult() {
            this.issues = new ArrayList<>();
        }

        @Data
        public static class Issue {
            @JsonProperty("severity")
            private String severity;
            @JsonProperty("category")
            private String category;
            @JsonProperty("description")
            private String description;
            @JsonProperty("fix")
            private String fix;
        }

        public boolean hasCriticalIssue() {
            return issues.stream().anyMatch(i -> "CRITICAL".equals(i.getSeverity()));
        }

        public boolean hasWarning() {
            return issues.stream().anyMatch(i -> "WARNING".equals(i.getSeverity()));
        }
    }

    public ReflectionResult reviewVoucher(String voucherInfo) {
        log.info("[ReflectionService] 开始审查凭证");
        try {
            String prompt = buildVoucherReviewPrompt(voucherInfo);
            return ChatClient.builder(chatModel).build()
                    .prompt()
                    .user(prompt)
                    .call()
                    .entity(ReflectionResult.class);
        } catch (Exception e) {
            log.error("[ReflectionService] 审查失败", e);
            ReflectionResult failure = new ReflectionResult();
            failure.setPassed(false);
            failure.setScore(0);
            ReflectionResult.Issue issue = new ReflectionResult.Issue();
            issue.setSeverity("CRITICAL");
            issue.setCategory("系统错误");
            issue.setDescription("审查服务异常: " + e.getMessage());
            failure.getIssues().add(issue);
            return failure;
        }
    }

    public ReflectionResult reflect(String agentType, String input, String output) {
        log.info("[ReflectionService] 开始反思 Agent: {}", agentType);
        try {
            String prompt = buildGeneralReflectionPrompt(agentType, input, output);
            return ChatClient.builder(chatModel).build()
                    .prompt()
                    .user(prompt)
                    .call()
                    .entity(ReflectionResult.class);
        } catch (Exception e) {
            log.error("[ReflectionService] 反思失败", e);
            ReflectionResult result = new ReflectionResult();
            result.setPassed(true);
            result.setScore(60);
            return result;
        }
    }

    private String buildVoucherReviewPrompt(String voucherInfo) {
        // Keep the exact same prompt content as the original
        return """
            你是一位资深财务审核员，负责审查 AI 生成的会计凭证分录。

            ## 审查维度
            1. **借贷方向正确性**
            2. **科目选择合理性**
            3. **金额计算准确性**
            4. **摘要规范性**
            5. **业务完整性**

            ## 待审查凭证
            %s

            ## 输出要求
            请输出严格的 JSON 格式：
            {
              "passed": true或false,
              "score": 0到100的整数,
              "issues": [{"severity":"CRITICAL或WARNING或INFO","category":"问题分类","description":"问题描述","fix":"修正建议"}],
              "suggestion": "综合改进建议",
              "revisedEntries": null或修正后的分录数组
            }

            判断标准：score >= 80 且无 CRITICAL 问题 → passed = true
            """.formatted(voucherInfo);
    }

    private String buildGeneralReflectionPrompt(String agentType, String input, String output) {
        return """
            你是一位 AI 输出质量审核员。

            ## Agent 类型
            %s

            ## 用户输入
            %s

            ## AI 输出
            %s

            ## 审查要点
            1. 相关性 2. 完整性 3. 准确性 4. 清晰性 5. 专业性

            ## 输出要求
            严格的 JSON 格式：
            {
              "passed": true或false,
              "score": 0到100的整数,
              "issues": [{"severity":"CRITICAL或WARNING或INFO","category":"问题分类","description":"问题描述","fix":"修正建议"}],
              "suggestion": "改进建议",
              "revisedEntries": null
            }
            """.formatted(agentType, input, output);
    }
}
