package com.finance.agent.core.agent;

import com.finance.agent.api.vo.ThinkingChainEvent;
import com.finance.agent.api.vo.ThinkingStep;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
public class ThinkingChainCollector {

    public enum StepType {
        INTENT_ANALYSIS("intent_analysis", "Intent Analysis"),
        AGENT_SELECTION("agent_selection", "Agent Selection"),
        SLOT_FILLING("slot_filling", "Slot Filling"),
        TOOL_EXECUTION("tool_execution", "Tool Execution"),
        ANOMALY_DETECTION("anomaly_detection", "Anomaly Detection"),
        RESULT_AGGREGATION("result_aggregation", "Result Aggregation"),
        CONTEXT_BUILDING("context_building", "Context Building"),
        ERROR_HANDLING("error_handling", "Error Handling");

        private final String code;
        private final String label;

        StepType(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum StepStatus {
        PENDING("pending", "Pending"),
        RUNNING("running", "Running"),
        SUCCESS("success", "Success"),
        ERROR("error", "Error");

        private final String code;
        private final String label;

        StepStatus(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public String getCode() {
            return code;
        }

        public String getLabel() {
            return label;
        }
    }

    @FunctionalInterface
    public interface ThinkingChainListener {
        void onEvent(ThinkingChainEvent event);
    }

    public class SessionThinkingChain {
        private final String sessionId;
        private final List<ThinkingStep> steps = Collections.synchronizedList(new ArrayList<>());
        private final Map<Integer, Long> stepStartTimes = new ConcurrentHashMap<>();
        private final List<ThinkingChainListener> listeners = new CopyOnWriteArrayList<>();
        private int stepCounter = 0;

        SessionThinkingChain(String sessionId) {
            this.sessionId = sessionId;
        }

        void addListener(ThinkingChainListener listener) {
            listeners.add(listener);
        }

        void removeListener(ThinkingChainListener listener) {
            listeners.remove(listener);
        }

        private void notifyListeners(ThinkingChainEvent event) {
            for (ThinkingChainListener listener : listeners) {
                try {
                    listener.onEvent(event);
                } catch (Exception e) {
                    log.error("Failed to notify thinking-chain listener", e);
                }
            }
        }

        synchronized int startStep(StepType type, String title, String content) {
            int stepNo = ++stepCounter;
            long now = System.currentTimeMillis();

            ThinkingStep step = new ThinkingStep();
            step.setStep(stepNo);
            step.setType(type.getCode());
            step.setTitle(title);
            step.setContent(content);
            step.setStatus(StepStatus.RUNNING.getCode());
            step.setElapsedMs(0);

            steps.add(step);
            stepStartTimes.put(stepNo, now);
            notifyListeners(ThinkingChainEvent.stepStart(sessionId, step));
            return stepNo;
        }

        void completeStep(int stepNo, String content, Object metadata, StepStatus status) {
            long elapsed = 0;
            Long start = stepStartTimes.remove(stepNo);
            if (start != null) {
                elapsed = System.currentTimeMillis() - start;
            }

            ThinkingStep target = null;
            synchronized (steps) {
                for (int i = steps.size() - 1; i >= 0; i--) {
                    ThinkingStep s = steps.get(i);
                    if (s.getStep() == stepNo) {
                        s.setContent(content);
                        s.setMetadata(metadata);
                        s.setStatus(status.getCode());
                        s.setElapsedMs(elapsed);
                        target = s;
                        break;
                    }
                }
            }

            if (target != null) {
                if (status == StepStatus.ERROR) {
                    notifyListeners(ThinkingChainEvent.stepError(sessionId, stepNo, content));
                } else {
                    notifyListeners(ThinkingChainEvent.stepComplete(sessionId, target));
                }
            }
        }

        List<ThinkingStep> copySteps() {
            return new ArrayList<>(steps);
        }

        void clear() {
            steps.clear();
            stepStartTimes.clear();
            listeners.clear();
            stepCounter = 0;
        }

        void clearSteps() {
            steps.clear();
            stepStartTimes.clear();
            stepCounter = 0;
        }
    }

    private final Map<String, SessionThinkingChain> sessionChains = new ConcurrentHashMap<>();

    public SessionThinkingChain getOrCreate(String sessionId) {
        return sessionChains.computeIfAbsent(sessionId, SessionThinkingChain::new);
    }

    public void addListener(String sessionId, ThinkingChainListener listener) {
        getOrCreate(sessionId).addListener(listener);
    }

    public void removeListener(String sessionId, ThinkingChainListener listener) {
        SessionThinkingChain chain = sessionChains.get(sessionId);
        if (chain != null) {
            chain.removeListener(listener);
        }
    }

    public int startStep(String sessionId, StepType type, String title, String content) {
        return getOrCreate(sessionId).startStep(type, title, content);
    }

    public void completeStep(String sessionId, int stepNumber, String content, Object metadata) {
        SessionThinkingChain chain = sessionChains.get(sessionId);
        if (chain != null) {
            chain.completeStep(stepNumber, content, metadata, StepStatus.SUCCESS);
        }
    }

    public void errorStep(String sessionId, int stepNumber, String errorMessage) {
        SessionThinkingChain chain = sessionChains.get(sessionId);
        if (chain != null) {
            chain.completeStep(stepNumber, errorMessage, null, StepStatus.ERROR);
        }
    }

    public List<ThinkingStep> getSteps(String sessionId) {
        SessionThinkingChain chain = sessionChains.get(sessionId);
        return chain == null ? Collections.emptyList() : chain.copySteps();
    }

    public void clear(String sessionId) {
        SessionThinkingChain chain = sessionChains.remove(sessionId);
        if (chain != null) {
            chain.clear();
        }
    }

    public void clearSteps(String sessionId) {
        getOrCreate(sessionId).clearSteps();
    }

    public String buildIntentAnalysisContent(String intent, double confidence, String description) {
        return String.format("intent=%s, confidence=%.1f%%, detail=%s", intent, confidence * 100, description);
    }

    public String buildAgentSelectionContent(List<AgentType> agents, boolean isMulti) {
        if (agents == null || agents.isEmpty()) {
            return "No agent selected";
        }
        if (isMulti) {
            return "Selected multi-agent flow: " + agents.stream().map(AgentType::getCode).toList();
        }
        AgentType agent = agents.get(0);
        return "Selected agent: " + agent.getCode();
    }

    public String buildToolExecutionContent(AgentType agent, String action, String detail) {
        String code = agent == null ? "unknown" : agent.getCode();
        return String.format("[%s] %s - %s", code, action, detail);
    }

    public String buildAggregationContent(int successCount, int totalCount, long totalMs) {
        return String.format("success=%d/%d, elapsed=%dms", successCount, totalCount, totalMs);
    }
}
