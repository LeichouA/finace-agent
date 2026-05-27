package com.finance.agent.core.agent;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 会话数据（可序列化，用于Redis存储）
 */
@Data
@NoArgsConstructor
public class SessionData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 共享数据
     */
    private Map<String, Object> sharedData = new HashMap<>();

    /**
     * 任务历史
     */
    private List<TaskData> taskHistory = new ArrayList<>();

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 最后访问时间
     */
    private LocalDateTime lastAccessedAt;

    /**
     * 访问次数
     */
    private int accessCount;

    public SessionData(String sessionId) {
        this.sessionId = sessionId;
        this.createdAt = LocalDateTime.now();
        this.lastAccessedAt = LocalDateTime.now();
        this.accessCount = 0;
    }

    /**
     * 触摸更新访问时间
     */
    public void touch() {
        this.lastAccessedAt = LocalDateTime.now();
        this.accessCount++;
    }

    /**
     * 任务数据（简化版，用于序列化）
     */
    @Data
    @NoArgsConstructor
    public static class TaskData implements Serializable {

        private static final long serialVersionUID = 1L;

        private String taskId;
        private String agentTypeCode;
        private String status;
        private String content;
        private String errorMessage;
        private long elapsedMs;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private Map<String, Object> extractedData;

        public static TaskData fromTaskResult(TaskResult result) {
            if (result == null) {
                return null;
            }
            TaskData data = new TaskData();
            data.setTaskId(result.getTaskId());
            data.setAgentTypeCode(result.getAgentType() != null ? result.getAgentType().getCode() : null);
            data.setStatus(result.getStatus() != null ? result.getStatus().name() : null);
            data.setContent(result.getContent());
            data.setErrorMessage(result.getErrorMessage());
            data.setElapsedMs(result.getElapsedMs());
            data.setStartTime(result.getStartTime());
            data.setEndTime(result.getEndTime());
            data.setExtractedData(result.getExtractedData());
            return data;
        }

        public TaskResult toTaskResult() {
            TaskResult result = new TaskResult();
            result.setTaskId(this.taskId);
            result.setAgentType(AgentType.fromCode(this.agentTypeCode));
            result.setStatus(this.status != null ? TaskResult.Status.valueOf(this.status) : null);
            result.setContent(this.content);
            result.setErrorMessage(this.errorMessage);
            result.setElapsedMs(this.elapsedMs);
            result.setStartTime(this.startTime);
            result.setEndTime(this.endTime);
            result.setExtractedData(this.extractedData);
            return result;
        }
    }

    /**
     * 从 SessionContext.ContextData 转换
     */
    public static SessionData fromContextData(String sessionId, SessionContext.ContextData contextData) {
        if (contextData == null) {
            return new SessionData(sessionId);
        }

        SessionData data = new SessionData(sessionId);
        data.setSharedData(new HashMap<>(contextData.getSharedData()));
        data.setCreatedAt(contextData.getCreatedAt());
        data.setLastAccessedAt(contextData.getLastAccessedAt());

        // 转换任务历史
        List<TaskData> taskDataList = new ArrayList<>();
        for (TaskResult taskResult : contextData.getTaskHistory()) {
            taskDataList.add(TaskData.fromTaskResult(taskResult));
        }
        data.setTaskHistory(taskDataList);

        return data;
    }

    /**
     * 转换为 SessionContext.ContextData
     */
    public SessionContext.ContextData toContextData() {
        SessionContext.ContextData contextData = new SessionContext.ContextData(this.sessionId);

        // 复制共享数据
        contextData.getSharedData().putAll(this.sharedData);

        // 转换任务历史
        for (TaskData taskData : this.taskHistory) {
            contextData.getTaskHistory().add(taskData.toTaskResult());
        }

        return contextData;
    }
}
