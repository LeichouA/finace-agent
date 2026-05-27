package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class SessionContext {

    public static class ContextData {
        private final String sessionId;
        private final Map<String, Object> sharedData;
        private final List<TaskResult> taskHistory;
        private final LocalDateTime createdAt;
        private LocalDateTime lastAccessedAt;

        public ContextData(String sessionId) {
            this.sessionId = sessionId;
            this.sharedData = new ConcurrentHashMap<>();
            this.taskHistory = new ArrayList<>();
            this.createdAt = LocalDateTime.now();
            this.lastAccessedAt = LocalDateTime.now();
        }

        public String getSessionId() {
            return sessionId;
        }

        public Map<String, Object> getSharedData() {
            return sharedData;
        }

        public List<TaskResult> getTaskHistory() {
            return taskHistory;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public LocalDateTime getLastAccessedAt() {
            return lastAccessedAt;
        }

        public void touch() {
            this.lastAccessedAt = LocalDateTime.now();
        }
    }

    public static class Keys {
        public static final String LAST_VOUCHER_RESULT = "last_voucher_result";
        public static final String LAST_VOUCHER_NO = "last_voucher_no";
        public static final String LAST_REPORT_RESULT = "last_report_result";
        public static final String LAST_REPORT_PERIOD = "last_report_period";
        public static final String LAST_TAX_RESULT = "last_tax_result";
        public static final String LAST_TAX_AMOUNT = "last_tax_amount";
        public static final String LAST_QUERY_RESULT = "last_query_result";
        public static final String LAST_QUERY_ACCOUNT = "last_query_account";
        public static final String LAST_AUDIT_RESULT = "last_audit_result";
        public static final String PENDING_AUDIT_VOUCHERS = "pending_audit_vouchers";
        public static final String LAST_VENDOR_PERIOD = "last_vendor_period";
        public static final String LAST_SUPPLIER_ID = "last_supplier_id";
        public static final String LAST_SUPPLIER_NAME = "last_supplier_name";
        public static final String LAST_VENDOR_ANALYSIS_TYPE = "last_vendor_analysis_type";
        public static final String USER_NAME = "user_name";
        public static final String USER_ROLE = "user_role";
        public static final String CONVERSATION_SUMMARY = "conversation_summary";
    }

    private final Map<String, ContextData> sessions = new ConcurrentHashMap<>();
    private static final int CACHE_EXPIRE_MINUTES = 60;

    public ContextData getOrCreateContext(String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }
        return sessions.computeIfAbsent(sessionId, ContextData::new);
    }

    public Optional<ContextData> getContext(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    public void put(String sessionId, String key, Object value) {
        ContextData context = getOrCreateContext(sessionId);
        context.getSharedData().put(key, value);
        context.touch();
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(String sessionId, String key) {
        return getContext(sessionId).map(c -> (T) c.getSharedData().get(key));
    }

    @SuppressWarnings("unchecked")
    public <T> T getOrDefault(String sessionId, String key, T defaultValue) {
        return (T) getContext(sessionId)
                .map(c -> c.getSharedData().getOrDefault(key, defaultValue))
                .orElse(defaultValue);
    }

    public void addTaskResult(String sessionId, TaskResult result) {
        ContextData context = getOrCreateContext(sessionId);
        context.getTaskHistory().add(result);
        context.touch();

        if (result.getAgentType() != null) {
            context.getSharedData().put(result.getAgentType().getCode() + "_last_result", result.getContent());
        }
        if (result.getExtractedData() != null) {
            context.getSharedData().putAll(result.getExtractedData());
        }
    }

    public List<TaskResult> getTaskHistory(String sessionId) {
        return getContext(sessionId).map(ContextData::getTaskHistory).orElse(Collections.emptyList());
    }

    public Optional<TaskResult> getLastTaskResult(String sessionId) {
        return getContext(sessionId).map(c -> {
            List<TaskResult> history = c.getTaskHistory();
            return history.isEmpty() ? null : history.get(history.size() - 1);
        });
    }

    public Optional<String> getLastAgentResult(String sessionId, AgentType agentType) {
        return get(sessionId, agentType.getCode() + "_last_result");
    }

    public void clearSession(String sessionId) {
        sessions.remove(sessionId);
        log.info("[SessionContext] Cleared session: {}", sessionId);
    }

    public int clearExpiredSessions() {
        LocalDateTime expireTime = LocalDateTime.now().minusMinutes(CACHE_EXPIRE_MINUTES);
        int cleared = 0;

        Iterator<Map.Entry<String, ContextData>> iterator = sessions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, ContextData> entry = iterator.next();
            if (entry.getValue().getLastAccessedAt().isBefore(expireTime)) {
                iterator.remove();
                cleared++;
            }
        }

        if (cleared > 0) {
            log.info("[SessionContext] Cleared expired sessions: {}", cleared);
        }
        return cleared;
    }

    public int getActiveSessionCount() {
        return sessions.size();
    }

    public String buildCollaborationContext(String sessionId) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n\n[Collaboration Context]\n");

        getContext(sessionId).ifPresent(context -> {
            List<TaskResult> history = context.getTaskHistory();
            if (!history.isEmpty()) {
                sb.append("[Completed Tasks]\n");
                for (TaskResult result : history) {
                    sb.append("- ")
                            .append(result.getAgentType().getCode())
                            .append(": ")
                            .append(result.isSuccess() ? "SUCCESS" : "FAILED")
                            .append('\n');
                }
            }

            Map<String, Object> shared = context.getSharedData();
            if (shared.containsKey(Keys.LAST_VOUCHER_NO)) {
                sb.append("- last voucher no: ").append(shared.get(Keys.LAST_VOUCHER_NO)).append('\n');
            }
            if (shared.containsKey(Keys.LAST_TAX_AMOUNT)) {
                sb.append("- last tax amount: ").append(shared.get(Keys.LAST_TAX_AMOUNT)).append('\n');
            }
        });

        sb.append("\n[Please complete current task based on above collaboration context]\n");
        return sb.toString();
    }
}
