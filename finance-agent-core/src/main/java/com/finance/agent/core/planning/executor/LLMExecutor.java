package com.finance.agent.core.planning.executor;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.planning.model.TaskResult;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * LLM执行器
 *
 * 使用大语言模型执行通用任务
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LLMExecutor implements TaskExecutor {

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper;

    @Override
    public SubTask.ExecutorType getExecutorType() {
        return SubTask.ExecutorType.LLM;
    }

    @Override
    @SuppressWarnings("unchecked")
    public TaskResult execute(SubTask task, Map<String, Object> context) {
        log.info("[LLMExecutor] 执行任务: {}", task.getName());

        try {
            // 构建Prompt
            String prompt = buildPrompt(task, context);

            // 调用LLM
            String response = ChatClient.create(chatModel).prompt()
                    .user(prompt)
                    .call()
                    .content();

            // 解析结果
            Object result = parseResponse(response, task);

            return TaskResult.success(result);

        } catch (Exception e) {
            log.error("[LLMExecutor] 执行失败", e);
            return TaskResult.failure(e.getMessage(), e);
        }
    }

    /**
     * 构建Prompt
     */
    private String buildPrompt(SubTask task, Map<String, Object> context) {
        StringBuilder prompt = new StringBuilder();

        // 添加任务描述
        prompt.append("## 任务\n");
        prompt.append(task.getDescription()).append("\n\n");

        // 添加输入参数
        if (task.getInputParams() != null && !task.getInputParams().isEmpty()) {
            prompt.append("## 输入参数\n");
            for (Map.Entry<String, Object> entry : task.getInputParams().entrySet()) {
                prompt.append("- ").append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
            }
            prompt.append("\n");
        }

        // 添加依赖任务的输出
        Map<String, Object> depOutputs = (Map<String, Object>) context.get("dependencyOutputs");
        if (depOutputs != null && !depOutputs.isEmpty()) {
            prompt.append("## 前置任务结果\n");
            for (Map.Entry<String, Object> entry : depOutputs.entrySet()) {
                prompt.append("### ").append(entry.getKey()).append("\n");
                prompt.append(formatValue(entry.getValue())).append("\n\n");
            }
        }

        // 添加原始请求
        String originalRequest = (String) context.get("originalRequest");
        if (originalRequest != null) {
            prompt.append("## 原始用户请求\n");
            prompt.append(originalRequest).append("\n\n");
        }

        // 添加预期输出
        if (task.getExpectedOutput() != null) {
            prompt.append("## 预期输出\n");
            prompt.append(task.getExpectedOutput()).append("\n\n");
        }

        // 根据任务类型添加特定指令
        appendTaskSpecificInstructions(prompt, task);

        return prompt.toString();
    }

    /**
     * 根据任务类型添加特定指令
     */
    private void appendTaskSpecificInstructions(StringBuilder prompt, SubTask task) {
        switch (task.getType()) {
            case ANALYSIS:
                prompt.append("请提供详细的分析结果，包括关键发现、数据支持和建议。\n");
                break;
            case CONDITION:
                prompt.append("请判断条件是否满足，输出 true 或 false，并说明理由。\n");
                prompt.append("输出格式：{\"result\": true/false, \"reason\": \"理由\"}\n");
                break;
            case PROCESS:
                prompt.append("请处理上述数据，输出处理结果。\n");
                break;
            default:
                prompt.append("请完成上述任务，输出结果。\n");
        }
    }

    /**
     * 格式化值
     */
    private String formatValue(Object value) {
        if (value == null) {
            return "null";
        }
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (Exception e) {
            return value.toString();
        }
    }

    /**
     * 解析响应
     */
    private Object parseResponse(String response, SubTask task) {
        if (task.getType() == SubTask.TaskType.CONDITION) {
            // 尝试解析JSON格式的条件结果
            try {
                String json = cleanJsonResponse(response);
                return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
            } catch (Exception e) {
                // 如果解析失败，返回原始响应
                return Map.of("result", response.toLowerCase().contains("true"), "rawResponse", response);
            }
        }

        // 对于其他任务类型，返回原始响应
        return Map.of("response", response);
    }

    /**
     * 清理JSON响应
     */
    private String cleanJsonResponse(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }
        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }
        return json.trim();
    }
}
