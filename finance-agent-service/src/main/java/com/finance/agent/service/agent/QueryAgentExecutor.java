package com.finance.agent.service.agent;

import com.finance.agent.core.planning.executor.TaskExecutor;
import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.planning.model.TaskResult;
import com.finance.agent.service.agent.tools.QueryTools;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * 查询Agent执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QueryAgentExecutor implements TaskExecutor {

    private final QueryTools queryTools;

    @Override
    public SubTask.ExecutorType getExecutorType() {
        return SubTask.ExecutorType.QUERY_AGENT;
    }

    @Override
    @SuppressWarnings("unchecked")
    public TaskResult execute(SubTask task, Map<String, Object> context) {
        log.info("[QueryAgentExecutor] 执行任务: {}", task.getName());

        try {
            String toolName = task.getTargetTool();
            Map<String, Object> params = task.getInputParams();
            enrichParamsFromContext(params, context);
            Object result = invokeTool(toolName, params);

            if (result instanceof Map) {
                Map<String, Object> resultMap = (Map<String, Object>) result;
                Boolean success = (Boolean) resultMap.getOrDefault("success", false);
                if (Boolean.TRUE.equals(success)) {
                    return TaskResult.success(resultMap);
                } else {
                    return TaskResult.failure((String) resultMap.getOrDefault("error", "查询失败"), TaskResult.ErrorType.TOOL_ERROR);
                }
            }
            return TaskResult.success(result);
        } catch (Exception e) {
            log.error("[QueryAgentExecutor] 执行失败", e);
            return TaskResult.failure(e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private void enrichParamsFromContext(Map<String, Object> params, Map<String, Object> context) {
        Map<String, Object> planContext = (Map<String, Object>) context.get("planContext");
        if (planContext != null && !params.containsKey("period") && planContext.containsKey("period")) {
            params.put("period", planContext.get("period"));
        }
        if (!params.containsKey("originalRequest")) {
            params.put("originalRequest", context.get("originalRequest"));
        }
    }

    private Object invokeTool(String toolName, Map<String, Object> params) throws Exception {
        if (toolName == null) throw new IllegalArgumentException("工具名称不能为空");
        for (Method method : queryTools.getClass().getMethods()) {
            Tool toolAnnotation = method.getAnnotation(Tool.class);
            if (toolAnnotation != null) {
                String annotationDescription = toolAnnotation.description();
                boolean nameMatched = false;
                if (annotationDescription != null && !annotationDescription.isEmpty()) {
                    if (annotationDescription.contains(toolName)) {
                        nameMatched = true;
                    }
                }
                if (nameMatched || method.getName().equalsIgnoreCase(toolName)) {
                    Object[] args = buildMethodArgs(method, params);
                    return method.invoke(queryTools, args);
                }
            }
        }
        throw new IllegalArgumentException("找不到工具: " + toolName);
    }

    private Object[] buildMethodArgs(Method method, Map<String, Object> params) {
        java.lang.reflect.Parameter[] parameters = method.getParameters();
        Object[] args = new Object[parameters.length];
        for (int i = 0; i < parameters.length; i++) {
            String paramName = parameters[i].getName();
            Class<?> paramType = parameters[i].getType();
            Object value = params.get(paramName);
            if (value == null) {
                for (Map.Entry<String, Object> entry : params.entrySet()) {
                    if (entry.getKey().toLowerCase().contains(paramName.toLowerCase())) {
                        value = entry.getValue();
                        break;
                    }
                }
            }
            args[i] = convertValue(value, paramType);
        }
        return args;
    }

    private Object convertValue(Object value, Class<?> targetType) {
        if (value == null) return getDefaultValue(targetType);
        if (targetType.isAssignableFrom(value.getClass())) return value;
        String strValue = value.toString();
        if (targetType == String.class) return strValue;
        else if (targetType == Integer.class || targetType == int.class) return Integer.parseInt(strValue);
        else if (targetType == Long.class || targetType == long.class) return Long.parseLong(strValue);
        else if (targetType == java.math.BigDecimal.class) return new java.math.BigDecimal(strValue);
        return value;
    }

    private Object getDefaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }
}
