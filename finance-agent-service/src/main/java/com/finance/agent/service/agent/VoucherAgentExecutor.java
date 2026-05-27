package com.finance.agent.service.agent;

import com.finance.agent.core.planning.executor.TaskExecutor;
import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.planning.model.TaskResult;
import com.finance.agent.service.agent.tools.VoucherTools;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * 凭证Agent执行器
 *
 * 执行凭证相关的任务
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherAgentExecutor implements TaskExecutor {

    private final VoucherTools voucherTools;

    @Override
    public SubTask.ExecutorType getExecutorType() {
        return SubTask.ExecutorType.VOUCHER_AGENT;
    }

    @Override
    @SuppressWarnings("unchecked")
    public TaskResult execute(SubTask task, Map<String, Object> context) {
        log.info("[VoucherAgentExecutor] 执行任务: {}", task.getName());

        try {
            String toolName = task.getTargetTool();
            Map<String, Object> params = task.getInputParams();

            // 处理依赖输出中的参数
            Map<String, Object> depOutputs = (Map<String, Object>) context.get("dependencyOutputs");
            if (depOutputs != null && !depOutputs.isEmpty()) {
                mergeDependencyOutputs(params, depOutputs);
            }

            // 根据工具名称调用对应方法
            Object result = invokeTool(toolName, params);

            if (result instanceof Map) {
                Map<String, Object> resultMap = (Map<String, Object>) result;
                Boolean success = (Boolean) resultMap.getOrDefault("success", false);

                if (Boolean.TRUE.equals(success)) {
                    return TaskResult.success(resultMap);
                } else {
                    String error = (String) resultMap.getOrDefault("error", "未知错误");
                    return TaskResult.failure(error, TaskResult.ErrorType.TOOL_ERROR);
                }
            }

            return TaskResult.success(result);

        } catch (Exception e) {
            log.error("[VoucherAgentExecutor] 执行失败", e);
            return TaskResult.failure(e.getMessage(), e);
        }
    }

    /**
     * 调用工具方法
     */
    private Object invokeTool(String toolName, Map<String, Object> params) throws Exception {
        if (toolName == null || toolName.isEmpty()) {
            throw new IllegalArgumentException("工具名称不能为空");
        }

        // 查找带有@Tool注解的方法
        for (Method method : voucherTools.getClass().getMethods()) {
            Tool toolAnnotation = method.getAnnotation(Tool.class);
            if (toolAnnotation != null) {
                // 匹配工具名称
                String annotationDescription = toolAnnotation.description();
                boolean nameMatched = false;
                if (annotationDescription != null && !annotationDescription.isEmpty()) {
                    if (annotationDescription.contains(toolName)) {
                        nameMatched = true;
                    }
                }
                if (nameMatched || method.getName().equalsIgnoreCase(toolName)) {
                    // 构建参数
                    Object[] args = buildMethodArgs(method, params);
                    return method.invoke(voucherTools, args);
                }
            }
        }

        throw new IllegalArgumentException("找不到工具: " + toolName);
    }

    /**
     * 构建方法参数
     */
    private Object[] buildMethodArgs(Method method, Map<String, Object> params) {
        java.lang.reflect.Parameter[] parameters = method.getParameters();
        Object[] args = new Object[parameters.length];

        for (int i = 0; i < parameters.length; i++) {
            String paramName = parameters[i].getName();
            Class<?> paramType = parameters[i].getType();

            Object value = params.get(paramName);
            if (value == null) {
                // 尝试其他可能的参数名
                value = findValueByType(params, paramType);
            }

            args[i] = convertValue(value, paramType);
        }

        return args;
    }

    /**
     * 根据类型查找参数值
     */
    private Object findValueByType(Map<String, Object> params, Class<?> type) {
        for (Object value : params.values()) {
            if (value != null && type.isAssignableFrom(value.getClass())) {
                return value;
            }
        }
        return null;
    }

    /**
     * 类型转换
     */
    private Object convertValue(Object value, Class<?> targetType) {
        if (value == null) {
            return getDefaultValue(targetType);
        }

        if (targetType.isAssignableFrom(value.getClass())) {
            return value;
        }

        // 常见类型转换
        String strValue = value.toString();

        if (targetType == String.class) {
            return strValue;
        } else if (targetType == Integer.class || targetType == int.class) {
            return Integer.parseInt(strValue);
        } else if (targetType == Long.class || targetType == long.class) {
            return Long.parseLong(strValue);
        } else if (targetType == Double.class || targetType == double.class) {
            return Double.parseDouble(strValue);
        } else if (targetType == Boolean.class || targetType == boolean.class) {
            return Boolean.parseBoolean(strValue);
        } else if (targetType == java.math.BigDecimal.class) {
            return new java.math.BigDecimal(strValue);
        }

        return value;
    }

    /**
     * 获取默认值
     */
    private Object getDefaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        if (type == double.class) return 0.0;
        if (type == float.class) return 0.0f;
        return null;
    }

    /**
     * 合并依赖输出到参数
     */
    @SuppressWarnings("unchecked")
    private void mergeDependencyOutputs(Map<String, Object> params, Map<String, Object> depOutputs) {
        for (Object output : depOutputs.values()) {
            if (output instanceof Map) {
                Map<String, Object> outputMap = (Map<String, Object>) output;
                // 不覆盖已有参数
                outputMap.forEach((key, value) -> params.putIfAbsent(key, value));
            }
        }
    }
}
