package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry for all agent executors.
 */
@Slf4j
@Component
public class AgentRegistry {

    @FunctionalInterface
    public interface AgentExecutor {
        String execute(String sessionId, String request);
    }

    public static class AgentInfo {
        private final AgentType type;
        private final String name;
        private final String description;
        private final AgentExecutor executor;
        private boolean available;

        public AgentInfo(AgentType type, String name, String description, AgentExecutor executor) {
            this.type = type;
            this.name = name;
            this.description = description;
            this.executor = executor;
            this.available = true;
        }

        public AgentType getType() {
            return type;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public AgentExecutor getExecutor() {
            return executor;
        }

        public boolean isAvailable() {
            return available;
        }

        public void setAvailable(boolean available) {
            this.available = available;
        }
    }

    private final Map<AgentType, AgentInfo> agentRegistry = new EnumMap<>(AgentType.class);

    public void register(AgentType type, String name, String description, AgentExecutor executor) {
        if (type == null || executor == null) {
            throw new IllegalArgumentException("Agent type and executor cannot be null");
        }
        if (agentRegistry.containsKey(type)) {
            log.warn("Agent {} already exists and will be overwritten", type);
        }
        agentRegistry.put(type, new AgentInfo(type, name, description, executor));
        log.info("Registered Agent: {} ({}) - {}", type, name, description);
    }

    public void registerAll(Map<AgentType, AgentInfo> agents) {
        agents.forEach((type, info) -> register(type, info.getName(), info.getDescription(), info.getExecutor()));
    }

    public Optional<AgentExecutor> getExecutor(AgentType type) {
        AgentInfo info = agentRegistry.get(type);
        if (info == null || !info.isAvailable()) {
            return Optional.empty();
        }
        return Optional.of(info.getExecutor());
    }

    public Optional<AgentInfo> getAgentInfo(AgentType type) {
        return Optional.ofNullable(agentRegistry.get(type));
    }

    public Optional<String> execute(AgentType type, String sessionId, String request) {
        return getExecutor(type).map(executor -> {
            log.info("[AgentRegistry] Execute agent: {}, sessionId: {}, request: {}", type, sessionId, request);
            long startTime = System.currentTimeMillis();
            try {
                String result = executor.execute(sessionId, request);
                log.info("[AgentRegistry] Agent {} completed in {}ms", type, System.currentTimeMillis() - startTime);
                return result;
            }
            catch (Exception e) {
                log.error("[AgentRegistry] Agent {} failed", type, e);
                throw new RuntimeException("Agent " + type + " failed: " + buildErrorMessage(e), e);
            }
        });
    }

    public String executeOrDefault(AgentType type, String sessionId, String request, String defaultValue) {
        return execute(type, sessionId, request).orElse(defaultValue);
    }

    public Map<AgentType, String> executeAll(Iterable<AgentType> types, String sessionId, String request) {
        Map<AgentType, String> results = new EnumMap<>(AgentType.class);
        for (AgentType type : types) {
            execute(type, sessionId, request).ifPresent(result -> results.put(type, result));
        }
        return results;
    }

    public void setAvailable(AgentType type, boolean available) {
        AgentInfo info = agentRegistry.get(type);
        if (info != null) {
            info.setAvailable(available);
            log.info("Agent {} availability set to {}", type, available);
        }
    }

    public Map<AgentType, AgentInfo> getAllAgents() {
        return new EnumMap<>(agentRegistry);
    }

    public Map<AgentType, AgentInfo> getAvailableAgents() {
        Map<AgentType, AgentInfo> available = new EnumMap<>(AgentType.class);
        agentRegistry.forEach((type, info) -> {
            if (info.isAvailable()) {
                available.put(type, info);
            }
        });
        return available;
    }

    public boolean isRegistered(AgentType type) {
        return agentRegistry.containsKey(type);
    }

    public boolean isAvailable(AgentType type) {
        AgentInfo info = agentRegistry.get(type);
        return info != null && info.isAvailable();
    }

    public int getRegisteredCount() {
        return agentRegistry.size();
    }

    private String buildErrorMessage(Throwable throwable) {
        if (throwable == null) {
            return "Unknown error";
        }
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String message = root.getMessage();
        if (message == null || message.isBlank()) {
            return root.getClass().getSimpleName();
        }
        return root.getClass().getSimpleName() + ": " + message;
    }

    public void clear() {
        agentRegistry.clear();
        log.info("Agent registry has been cleared");
    }
}