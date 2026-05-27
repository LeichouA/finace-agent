package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Agent 监控器
 *
 * 提供 Agent 调用的监控、统计和追踪能力
 */
@Slf4j
@Component
public class AgentMonitor {

    /**
     * 调用统计
     */
    private final Map<AgentType, CallStats> statsMap = new ConcurrentHashMap<>();

    /**
     * 最近调用记录（保留最近1000条）
     */
    private final ConcurrentLinkedDeque<CallRecord> recentCalls = new ConcurrentLinkedDeque<>();

    /**
     * 最大保留记录数
     */
    private static final int MAX_RECORDS = 1000;

    /**
     * 调用统计
     */
    public static class CallStats {
        private final AgentType agentType;
        private final AtomicLong totalCalls = new AtomicLong(0);
        private final AtomicLong successCalls = new AtomicLong(0);
        private final AtomicLong failedCalls = new AtomicLong(0);
        private final AtomicLong totalElapsedMs = new AtomicLong(0);
        private final AtomicLong maxElapsedMs = new AtomicLong(0);
        private final AtomicLong minElapsedMs = new AtomicLong(Long.MAX_VALUE);

        public CallStats(AgentType agentType) {
            this.agentType = agentType;
        }

        public void recordSuccess(long elapsedMs) {
            totalCalls.incrementAndGet();
            successCalls.incrementAndGet();
            totalElapsedMs.addAndGet(elapsedMs);
            updateMaxMin(elapsedMs);
        }

        public void recordFailure(long elapsedMs) {
            totalCalls.incrementAndGet();
            failedCalls.incrementAndGet();
            totalElapsedMs.addAndGet(elapsedMs);
            updateMaxMin(elapsedMs);
        }

        private void updateMaxMin(long elapsedMs) {
            long currentMax;
            do {
                currentMax = maxElapsedMs.get();
                if (elapsedMs <= currentMax) break;
            } while (!maxElapsedMs.compareAndSet(currentMax, elapsedMs));

            long currentMin;
            do {
                currentMin = minElapsedMs.get();
                if (elapsedMs >= currentMin) break;
            } while (!minElapsedMs.compareAndSet(currentMin, elapsedMs));
        }

        // Getters
        public long getTotalCalls() { return totalCalls.get(); }
        public long getSuccessCalls() { return successCalls.get(); }
        public long getFailedCalls() { return failedCalls.get(); }
        public double getSuccessRate() {
            long total = totalCalls.get();
            return total > 0 ? (double) successCalls.get() / total * 100 : 0;
        }
        public double getAvgElapsedMs() {
            long total = totalCalls.get();
            return total > 0 ? (double) totalElapsedMs.get() / total : 0;
        }
        public long getMaxElapsedMs() { return maxElapsedMs.get(); }
        public long getMinElapsedMs() {
            long min = minElapsedMs.get();
            return min == Long.MAX_VALUE ? 0 : min;
        }
    }

    /**
     * 调用记录
     */
    public static class CallRecord {
        private final String traceId;
        private final String sessionId;
        private final AgentType agentType;
        private final String request;
        private final boolean success;
        private final String errorMessage;
        private final long elapsedMs;
        private final LocalDateTime timestamp;

        public CallRecord(String traceId, String sessionId, AgentType agentType,
                          String request, boolean success, String errorMessage, long elapsedMs) {
            this.traceId = traceId;
            this.sessionId = sessionId;
            this.agentType = agentType;
            this.request = request;
            this.success = success;
            this.errorMessage = errorMessage;
            this.elapsedMs = elapsedMs;
            this.timestamp = LocalDateTime.now();
        }

        // Getters
        public String getTraceId() { return traceId; }
        public String getSessionId() { return sessionId; }
        public AgentType getAgentType() { return agentType; }
        public String getRequest() { return request; }
        public boolean isSuccess() { return success; }
        public String getErrorMessage() { return errorMessage; }
        public long getElapsedMs() { return elapsedMs; }
        public LocalDateTime getTimestamp() { return timestamp; }
    }

    /**
     * 记录调用开始
     *
     * @return 追踪ID
     */
    public String recordStart(AgentType agentType, String sessionId, String request) {
        String traceId = generateTraceId(agentType);
        log.info("[AgentMonitor] traceId={}, agent={}, sessionId={}, 开始执行",
                traceId, agentType, sessionId);
        return traceId;
    }

    /**
     * 记录调用成功
     */
    public void recordSuccess(String traceId, AgentType agentType, long elapsedMs) {
        getOrCreateStats(agentType).recordSuccess(elapsedMs);

        // 添加到最近记录
        addRecord(new CallRecord(traceId, null, agentType, null, true, null, elapsedMs));

        log.info("[AgentMonitor] traceId={}, agent={}, 执行成功, 耗时={}ms",
                traceId, agentType, elapsedMs);
    }

    /**
     * 记录调用失败
     */
    public void recordFailure(String traceId, AgentType agentType, String errorMessage, long elapsedMs) {
        getOrCreateStats(agentType).recordFailure(elapsedMs);

        // 添加到最近记录
        addRecord(new CallRecord(traceId, null, agentType, null, false, errorMessage, elapsedMs));

        log.error("[AgentMonitor] traceId={}, agent={}, 执行失败, 耗时={}ms, 错误={}",
                traceId, agentType, elapsedMs, errorMessage);
    }

    /**
     * 获取统计信息
     */
    public CallStats getStats(AgentType agentType) {
        return getOrCreateStats(agentType);
    }

    /**
     * 获取所有统计信息
     */
    public Map<AgentType, CallStats> getAllStats() {
        return new ConcurrentHashMap<>(statsMap);
    }

    /**
     * 获取最近调用记录
     */
    public ConcurrentLinkedDeque<CallRecord> getRecentCalls() {
        return recentCalls;
    }

    /**
     * 获取汇总报告
     */
    public String getSummaryReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("========== Agent 调用统计报告 ==========\n");
        sb.append(String.format("%-15s %-10s %-10s %-10s %-15s %-15s %-15s%n",
                "Agent", "总调用", "成功", "失败", "成功率", "平均耗时", "最大耗时"));

        for (AgentType type : AgentType.values()) {
            CallStats stats = statsMap.get(type);
            if (stats != null && stats.getTotalCalls() > 0) {
                sb.append(String.format("%-15s %-10d %-10d %-10d %-14.2f%% %-15.2f %-15d%n",
                        type.getAlias(),
                        stats.getTotalCalls(),
                        stats.getSuccessCalls(),
                        stats.getFailedCalls(),
                        stats.getSuccessRate(),
                        stats.getAvgElapsedMs(),
                        stats.getMaxElapsedMs()));
            }
        }

        return sb.toString();
    }

    /**
     * 重置统计
     */
    public void reset() {
        statsMap.clear();
        recentCalls.clear();
        log.info("[AgentMonitor] 统计已重置");
    }

    private CallStats getOrCreateStats(AgentType agentType) {
        return statsMap.computeIfAbsent(agentType, CallStats::new);
    }

    private void addRecord(CallRecord record) {
        recentCalls.addFirst(record);
        // 保持最大记录数
        while (recentCalls.size() > MAX_RECORDS) {
            recentCalls.removeLast();
        }
    }

    private String generateTraceId(AgentType agentType) {
        return String.format("%s-%d", agentType.getCode(), System.nanoTime());
    }
}
