package com.finance.agent.core.agent.react;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 工具执行结果
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToolResult {

    /**
     * 工具输出
     */
    private String output;

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 错误信息
     */
    private String error;

    /**
     * 创建成功结果
     */
    public static ToolResult success(String output) {
        return new ToolResult(output, true, null);
    }

    /**
     * 创建错误结果
     */
    public static ToolResult error(String error) {
        return new ToolResult(null, false, error);
    }
}
