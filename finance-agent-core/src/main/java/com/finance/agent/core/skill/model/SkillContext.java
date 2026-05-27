package com.finance.agent.core.skill.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 技能执行上下文
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillContext {

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 用户原始输入
     */
    private String userInput;

    /**
     * 提取的参数
     */
    @Builder.Default
    private Map<String, Object> params = new HashMap<>();

    /**
     * 会计期间
     */
    private String period;

    /**
     * 当前日期
     */
    private LocalDateTime currentDate;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 扩展上下文（用于传递额外信息）
     */
    @Builder.Default
    private Map<String, Object> extendedContext = new HashMap<>();

    /**
     * 上一个技能的输出（用于技能链）
     */
    private Object previousSkillOutput;

    // ==================== 便捷方法 ====================

    public void setParam(String key, Object value) {
        if (params == null) {
            params = new HashMap<>();
        }
        params.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getParam(String key) {
        if (params == null) {
            return null;
        }
        return (T) params.get(key);
    }

    public String getParamAsString(String key) {
        Object value = getParam(key);
        return value != null ? value.toString() : null;
    }

    public void setExtendedContext(String key, Object value) {
        if (extendedContext == null) {
            extendedContext = new HashMap<>();
        }
        extendedContext.put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T getExtendedContext(String key) {
        if (extendedContext == null) {
            return null;
        }
        return (T) extendedContext.get(key);
    }
}
