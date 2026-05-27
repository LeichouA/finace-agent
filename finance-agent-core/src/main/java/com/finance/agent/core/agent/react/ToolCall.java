package com.finance.agent.core.agent.react;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 工具调用
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToolCall {

    /**
     * 工具名称
     */
    private String toolName;

    /**
     * 工具参数
     */
    private Map<String, Object> input;

    /**
     * 从字符串创建工具调用
     * 格式: toolName:param1=value1,param2=value2
     */
    public static ToolCall fromString(String input) {
        String[] parts = input.split(":", 2);
        if (parts.length != 2) {
            return new ToolCall(input, Map.of());
        }

        String toolName = parts[0].trim();
        Map<String, Object> params = new java.util.HashMap<>();

        String[] kvPairs = parts[1].split(",");
        for (String pair : kvPairs) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                params.put(kv[0].trim(), kv[1].trim());
            }
        }

        return new ToolCall(toolName, params);
    }
}
