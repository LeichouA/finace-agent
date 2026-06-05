package com.finance.agent.core.agent;

import com.finance.agent.api.vo.ThinkingStep;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgentCoordinator {

    private final AgentRegistry agentRegistry;
    private final SessionManager sessionManager;
    private final IntentDetector intentDetector;
    private final AgentDependencyConfig dependencyConfig;
    private final AgentMonitor agentMonitor;
    private final ThinkingChainCollector thinkingChainCollector;

    private static final String KEY_LAST_VENDOR_PERIOD = "last_vendor_period";
    private static final String KEY_LAST_SUPPLIER_ID = "last_supplier_id";
    private static final String KEY_LAST_SUPPLIER_NAME = "last_supplier_name";
    private static final String KEY_LAST_VENDOR_ANALYSIS_TYPE = "last_vendor_analysis_type";

    @Value("${agent.execution.timeout:60}")
    private int executionTimeoutSeconds = 60;

    @Value("${agent.execution.retry:2}")
    private int maxRetryCount = 2;

    private final ExecutorService executorService = Executors.newFixedThreadPool(10, new AgentThreadFactory());

    @PreDestroy
    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(30, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public static class CollaborationResult {
        private final boolean success;
        private final String content;
        private final List<TaskResult> taskResults;
        private final Map<String, Object> metadata;
        private final long totalElapsedMs;
        private List<ThinkingStep> thinkingSteps;

        public CollaborationResult(boolean success, String content, List<TaskResult> taskResults,
                                   Map<String, Object> metadata, long totalElapsedMs) {
            this.success = success;
            this.content = content;
            this.taskResults = taskResults;
            this.metadata = metadata;
            this.totalElapsedMs = totalElapsedMs;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getContent() {
            return content;
        }

        public List<TaskResult> getTaskResults() {
            return taskResults;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public long getTotalElapsedMs() {
            return totalElapsedMs;
        }

        public List<ThinkingStep> getThinkingSteps() {
            return thinkingSteps;
        }

        public void setThinkingSteps(List<ThinkingStep> thinkingSteps) {
            this.thinkingSteps = thinkingSteps;
        }

        public static CollaborationResult failure(String error, List<TaskResult> taskResults) {
            return new CollaborationResult(false, error, taskResults, Collections.emptyMap(), 0);
        }
    }

    public CollaborationResult collaborate(String sessionId, String userMessage) {
        long start = System.currentTimeMillis();
        List<TaskResult> taskResults = new CopyOnWriteArrayList<>();

        thinkingChainCollector.clearSteps(sessionId);

        try {
            int intentStep = thinkingChainCollector.startStep(
                    sessionId,
                    ThinkingChainCollector.StepType.INTENT_ANALYSIS,
                    "Analyze intent",
                    "Analyzing user input"
            );

            IntentDetector.IntentResult intentResult = intentDetector.detect(userMessage, getConversationHistory(sessionId));
            thinkingChainCollector.completeStep(
                    sessionId,
                    intentStep,
                    thinkingChainCollector.buildIntentAnalysisContent(
                            intentResult.getIntent().name(),
                            intentResult.getConfidence(),
                            intentResult.getReason() == null ? "" : intentResult.getReason()
                    ),
                    Map.of(
                            "intent", intentResult.getIntent().name(),
                            "confidence", intentResult.getConfidence()
                    )
            );

            List<AgentType> agents = intentResult.getRecommendedAgents();
            if (agents == null || agents.isEmpty()) {
                agents = List.of(AgentType.ROUTER);
            }

            int selectionStep = thinkingChainCollector.startStep(
                    sessionId,
                    ThinkingChainCollector.StepType.AGENT_SELECTION,
                    "Select agent",
                    "Selecting execution agent"
            );
            thinkingChainCollector.completeStep(
                    sessionId,
                    selectionStep,
                    thinkingChainCollector.buildAgentSelectionContent(agents, agents.size() > 1),
                    Map.of("agents", agents.stream().map(AgentType::getCode).toList())
            );

            CollaborationResult result;
            if (agents.size() > 1 || intentDetector.requiresMultiAgent(intentResult)) {
                result = executeMultiAgent(sessionId, userMessage, intentResult, agents, taskResults, start);
            } else {
                result = executeSingleAgent(sessionId, userMessage, intentResult, taskResults, start);
            }

            result.setThinkingSteps(thinkingChainCollector.getSteps(sessionId));
            return result;
        } catch (Exception e) {
            int errStep = thinkingChainCollector.startStep(
                    sessionId,
                    ThinkingChainCollector.StepType.ERROR_HANDLING,
                    "Handle error",
                    e.getMessage() == null ? "unknown error" : e.getMessage()
            );
            thinkingChainCollector.errorStep(sessionId, errStep, e.getMessage() == null ? "unknown error" : e.getMessage());
            return CollaborationResult.failure("Processing failed: " + e.getMessage(), taskResults);
        }
    }

    private CollaborationResult executeSingleAgent(String sessionId,
                                                   String userMessage,
                                                   IntentDetector.IntentResult intentResult,
                                                   List<TaskResult> taskResults,
                                                   long startTime) {
        AgentType primaryAgent = intentResult.getRecommendedAgents().stream()
                .findFirst()
                .orElse(AgentType.ROUTER);

        VendorQuerySpec vendorSpec = null;
        if (primaryAgent == AgentType.VENDOR) {
            vendorSpec = resolveVendorQuerySpec(sessionId, userMessage);
            int slotStep = thinkingChainCollector.startStep(
                    sessionId,
                    ThinkingChainCollector.StepType.SLOT_FILLING,
                    "Fill vendor slots",
                    "Extracting period/supplier/analysis type"
            );
            if (vendorSpec.requiresSupplier()) {
                String clarify = "Please provide supplier ID or supplier name.";
                thinkingChainCollector.errorStep(sessionId, slotStep, clarify);
                CollaborationResult c = new CollaborationResult(
                        true,
                        clarify,
                        taskResults,
                        intentResult.getExtractedParams() == null ? Collections.emptyMap() : intentResult.getExtractedParams(),
                        System.currentTimeMillis() - startTime
                );
                c.setThinkingSteps(thinkingChainCollector.getSteps(sessionId));
                return c;
            }
            thinkingChainCollector.completeStep(
                    sessionId,
                    slotStep,
                    buildVendorSlotSummary(vendorSpec),
                    Map.of("analysisType", vendorSpec.getAnalysisType().name())
            );
        }

        int execStep = thinkingChainCollector.startStep(
                sessionId,
                ThinkingChainCollector.StepType.TOOL_EXECUTION,
                "Execute agent",
                primaryAgent.getCode()
        );

        String requestWithContext = buildRequestWithContext(sessionId, userMessage, primaryAgent);
        TaskResult result = executeAgentTaskWithRetry(sessionId, primaryAgent, requestWithContext);
        taskResults.add(result);
        sessionManager.addTaskResult(sessionId, result);

        long elapsed = System.currentTimeMillis() - startTime;
        if (result.isSuccess()) {
            thinkingChainCollector.completeStep(
                    sessionId,
                    execStep,
                    "Agent execution completed",
                    Map.of("agentType", primaryAgent.getCode(), "elapsedMs", result.getElapsedMs())
            );
        } else {
            thinkingChainCollector.errorStep(sessionId, execStep, result.getErrorMessage());
        }

        int aggStep = thinkingChainCollector.startStep(
                sessionId,
                ThinkingChainCollector.StepType.RESULT_AGGREGATION,
                "Aggregate output",
                "Formatting final response"
        );
        thinkingChainCollector.completeStep(
                sessionId,
                aggStep,
                thinkingChainCollector.buildAggregationContent(result.isSuccess() ? 1 : 0, 1, elapsed),
                null
        );

        String content = result.isSuccess()
                ? formatSingleAgentResponse(primaryAgent, result, vendorSpec)
                : result.getErrorMessage();

        return new CollaborationResult(
                result.isSuccess(),
                content,
                taskResults,
                intentResult.getExtractedParams() == null ? Collections.emptyMap() : intentResult.getExtractedParams(),
                elapsed
        );
    }

    private CollaborationResult executeMultiAgent(String sessionId,
                                                  String userMessage,
                                                  IntentDetector.IntentResult intentResult,
                                                  List<AgentType> agents,
                                                  List<TaskResult> taskResults,
                                                  long startTime) {
        List<AgentType> executionAgents = dependencyConfig.buildExecutionPlan(agents);
        int execStep = thinkingChainCollector.startStep(
                sessionId,
                ThinkingChainCollector.StepType.TOOL_EXECUTION,
                "Execute multi-agent",
                String.join(",", executionAgents.stream().map(AgentType::getCode).toList())
        );

        boolean parallel = executionAgents.size() > 1 && !dependencyConfig.hasAnyDependency(executionAgents);
        if (parallel) {
            List<CompletableFuture<TaskResult>> futures = new ArrayList<>();
            for (AgentType agent : executionAgents) {
                String requestWithContext = buildRequestWithContext(sessionId, userMessage, agent);
                futures.add(CompletableFuture.supplyAsync(
                        () -> executeAgentTaskWithRetry(sessionId, agent, requestWithContext),
                        executorService
                ));
            }
            for (CompletableFuture<TaskResult> future : futures) {
                try {
                    TaskResult result = future.get(executionTimeoutSeconds, TimeUnit.SECONDS);
                    taskResults.add(result);
                    sessionManager.addTaskResult(sessionId, result);
                } catch (Exception e) {
                    taskResults.add(TaskResult.failure(UUID.randomUUID().toString(), AgentType.ROUTER, e.getMessage(), 0));
                }
            }
        } else {
            for (AgentType agent : executionAgents) {
                String requestWithContext = buildRequestWithContext(sessionId, userMessage, agent);
                TaskResult result = executeAgentTaskWithRetry(sessionId, agent, requestWithContext);
                taskResults.add(result);
                sessionManager.addTaskResult(sessionId, result);
            }
        }

        long elapsed = System.currentTimeMillis() - startTime;
        long successCount = taskResults.stream().filter(TaskResult::isSuccess).count();
        thinkingChainCollector.completeStep(
                sessionId,
                execStep,
                "Multi-agent execution completed",
                Map.of("taskCount", taskResults.size(), "successCount", successCount)
        );

        int aggStep = thinkingChainCollector.startStep(
                sessionId,
                ThinkingChainCollector.StepType.RESULT_AGGREGATION,
                "Aggregate output",
                "Combining multi-agent results"
        );
        thinkingChainCollector.completeStep(
                sessionId,
                aggStep,
                thinkingChainCollector.buildAggregationContent((int) successCount, taskResults.size(), elapsed),
                null
        );

        return new CollaborationResult(
                successCount == taskResults.size(),
                aggregateResults(taskResults, executionAgents),
                taskResults,
                intentResult.getExtractedParams() == null ? Collections.emptyMap() : intentResult.getExtractedParams(),
                elapsed
        );
    }

    private TaskResult executeAgentTaskWithRetry(String sessionId, AgentType agentType, String request) {
        Exception last = null;
        for (int attempt = 0; attempt <= maxRetryCount; attempt++) {
            try {
                TaskResult result = executeAgentTaskWithTimeout(sessionId, agentType, request);
                if (result.isSuccess()) {
                    return result;
                }
                last = new RuntimeException(result.getErrorMessage());
                if (result.getErrorMessage() != null && result.getErrorMessage().contains("not registered")) {
                    return result;
                }
            } catch (Exception e) {
                last = e;
            }

            if (attempt < maxRetryCount) {
                try {
                    Thread.sleep((long) Math.pow(2, attempt) * 1000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        return TaskResult.failure(
                UUID.randomUUID().toString(),
                agentType,
                last == null ? "execution failed" : String.valueOf(last.getMessage()),
                0
        );
    }

    private TaskResult executeAgentTaskWithTimeout(String sessionId, AgentType agentType, String request) {
        long start = System.currentTimeMillis();
        String taskId = UUID.randomUUID().toString();
        String traceId = agentMonitor.recordStart(agentType, sessionId, request);

        try {
            CompletableFuture<Optional<String>> future = CompletableFuture.supplyAsync(
                    () -> agentRegistry.execute(agentType, sessionId, request),
                    executorService
            );

            Optional<String> result = future.get(executionTimeoutSeconds, TimeUnit.SECONDS);
            long elapsed = System.currentTimeMillis() - start;
            if (result.isPresent()) {
                TaskResult success = TaskResult.success(taskId, agentType, result.get(), elapsed);
                agentMonitor.recordSuccess(traceId, agentType, elapsed);
                return success;
            }

            String error = "Agent not registered or unavailable";
            agentMonitor.recordFailure(traceId, agentType, error, elapsed);
            return TaskResult.failure(taskId, agentType, error, elapsed);
        } catch (TimeoutException e) {
            long elapsed = System.currentTimeMillis() - start;
            String error = "Execution timeout";
            agentMonitor.recordFailure(traceId, agentType, error, elapsed);
            return TaskResult.failure(taskId, agentType, error, elapsed);
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            String error = e.getMessage() == null ? "Execution error" : e.getMessage();
            agentMonitor.recordFailure(traceId, agentType, error, elapsed);
            return TaskResult.failure(taskId, agentType, error, elapsed);
        }
    }

    private VendorQuerySpec resolveVendorQuerySpec(String sessionId, String userMessage) {
        SessionData session = sessionManager.getSession(sessionId);
        VendorQuerySpec spec = VendorQuerySpecParser.parse(userMessage, session);
        rememberVendorSpec(sessionId, spec);
        return spec;
    }

    private void rememberVendorSpec(String sessionId, VendorQuerySpec spec) {
        if (spec == null) {
            return;
        }
        if (spec.getCostPeriod() != null && !spec.getCostPeriod().isBlank()) {
            sessionManager.put(sessionId, KEY_LAST_VENDOR_PERIOD, spec.getCostPeriod());
        }
        if (spec.getSupplierId() != null) {
            sessionManager.put(sessionId, KEY_LAST_SUPPLIER_ID, spec.getSupplierId());
        }
        if (spec.getSupplierName() != null && !spec.getSupplierName().isBlank()) {
            sessionManager.put(sessionId, KEY_LAST_SUPPLIER_NAME, spec.getSupplierName());
        }
        sessionManager.put(sessionId, KEY_LAST_VENDOR_ANALYSIS_TYPE, spec.getAnalysisType().name());
    }

    private String buildVendorSlotSummary(VendorQuerySpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append("type=").append(spec.getAnalysisType());
        sb.append(", period=").append(spec.getCostPeriod() == null ? "latest" : spec.getCostPeriod());
        if (spec.getSupplierId() != null) {
            sb.append(", supplierId=").append(spec.getSupplierId());
        } else if (spec.getSupplierName() != null && !spec.getSupplierName().isBlank()) {
            sb.append(", supplier=").append(spec.getSupplierName());
        }
        if (spec.getTopN() != null) {
            sb.append(", topN=").append(spec.getTopN());
        }
        return sb.toString();
    }

    private String formatSingleAgentResponse(AgentType agentType, TaskResult result, VendorQuerySpec vendorSpec) {
        if (!result.isSuccess()) {
            return result.getErrorMessage();
        }
        if (agentType == AgentType.VENDOR && vendorSpec != null) {
            return VendorGrossProfitFormatter.format(result.getContent(), vendorSpec);
        }
        return result.getContent();
    }

    private String aggregateResults(List<TaskResult> taskResults, List<AgentType> agents) {
        if (taskResults.isEmpty()) {
            return "No result";
        }
        if (taskResults.size() == 1) {
            return taskResults.get(0).isSuccess() ? taskResults.get(0).getContent() : taskResults.get(0).getErrorMessage();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("## Aggregated Result\n\n");
        for (TaskResult result : taskResults) {
            String title = result.getAgentType() == null ? "unknown" : result.getAgentType().getCode();
            sb.append("### ").append(title).append("\n");
            sb.append(result.isSuccess() ? result.getContent() : result.getErrorMessage()).append("\n\n");
        }

        long successCount = taskResults.stream().filter(TaskResult::isSuccess).count();
        sb.append("---\n");
        sb.append("agents=").append(agents.size()).append(", success=").append(successCount);
        return sb.toString();
    }

    private String buildRequestWithContext(String sessionId, String request, AgentType targetAgent) {
        SessionData session = sessionManager.getSession(sessionId);
        String processedRequest = request;

        if (targetAgent == AgentType.VENDOR) {
            VendorQuerySpec spec = VendorQuerySpecParser.parse(request, session);
            rememberVendorSpec(sessionId, spec);
            processedRequest = request + VendorQuerySpecParser.buildAgentHint(spec);
        }

        if (session == null) {
            return processedRequest;
        }

        StringBuilder context = new StringBuilder();
        List<SessionData.TaskData> history = session.getTaskHistory();
        if (history != null && !history.isEmpty()) {
            context.append("\n\n[Conversation History]\n");
            int start = Math.max(0, history.size() - 3);
            for (int i = start; i < history.size(); i++) {
                SessionData.TaskData h = history.get(i);
                context.append("- ").append(h.getAgentTypeCode()).append(": ").append(h.getStatus()).append('\n');
            }
        }

        Map<String, Object> shared = session.getSharedData();
        if (shared != null && !shared.isEmpty()) {
            context.append("\n[Context Key Information]\n");
            for (Map.Entry<String, Object> entry : shared.entrySet()) {
                if (entry.getValue() != null) {
                    context.append("- ").append(entry.getKey()).append(": ")
                            .append(truncateContent(String.valueOf(entry.getValue()), 100)).append('\n');
                }
            }
        }

        if (context.length() > 0) {
            context.append("\n[Please process current request with above context]\n");
            return processedRequest + context;
        }

        return processedRequest;
    }

    public CollaborationResult executeDirect(String sessionId, String userMessage, AgentType... agents) {
        long start = System.currentTimeMillis();
        List<TaskResult> taskResults = new CopyOnWriteArrayList<>();
        thinkingChainCollector.clearSteps(sessionId);

        if (agents == null || agents.length == 0) {
            return CollaborationResult.failure("No agent specified", taskResults);
        }

        List<AgentType> agentList = dependencyConfig.buildExecutionPlan(Arrays.asList(agents));
        boolean parallel = agentList.size() > 1 && !dependencyConfig.hasAnyDependency(agentList);

        int execStep = thinkingChainCollector.startStep(
                sessionId,
                ThinkingChainCollector.StepType.TOOL_EXECUTION,
                "Execute direct agents",
                String.join(",", agentList.stream().map(AgentType::getCode).toList())
        );

        if (parallel) {
            List<CompletableFuture<TaskResult>> futures = new ArrayList<>();
            for (AgentType agent : agentList) {
                String requestWithContext = buildRequestWithContext(sessionId, userMessage, agent);
                futures.add(CompletableFuture.supplyAsync(
                        () -> executeAgentTaskWithRetry(sessionId, agent, requestWithContext),
                        executorService
                ));
            }
            for (CompletableFuture<TaskResult> future : futures) {
                try {
                    TaskResult result = future.get(executionTimeoutSeconds, TimeUnit.SECONDS);
                    taskResults.add(result);
                    sessionManager.addTaskResult(sessionId, result);
                } catch (Exception e) {
                    taskResults.add(TaskResult.failure(UUID.randomUUID().toString(), AgentType.ROUTER, e.getMessage(), 0));
                }
            }
        } else {
            for (AgentType agent : agentList) {
                String requestWithContext = buildRequestWithContext(sessionId, userMessage, agent);
                TaskResult result = executeAgentTaskWithRetry(sessionId, agent, requestWithContext);
                taskResults.add(result);
                sessionManager.addTaskResult(sessionId, result);
            }
        }

        long elapsed = System.currentTimeMillis() - start;
        long successCount = taskResults.stream().filter(TaskResult::isSuccess).count();
        thinkingChainCollector.completeStep(
                sessionId,
                execStep,
                thinkingChainCollector.buildAggregationContent((int) successCount, taskResults.size(), elapsed),
                null
        );

        CollaborationResult result = new CollaborationResult(
                successCount == taskResults.size(),
                aggregateResults(taskResults, agentList),
                taskResults,
                Collections.emptyMap(),
                elapsed
        );
        result.setThinkingSteps(thinkingChainCollector.getSteps(sessionId));
        return result;
    }

    private String getConversationHistory(String sessionId) {
        SessionData session = sessionManager.getSession(sessionId);
        if (session == null || session.getTaskHistory() == null || session.getTaskHistory().isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        int start = Math.max(0, session.getTaskHistory().size() - 5);
        for (int i = start; i < session.getTaskHistory().size(); i++) {
            SessionData.TaskData task = session.getTaskHistory().get(i);
            sb.append(task.getAgentTypeCode()).append(": ")
                    .append(truncateContent(task.getContent(), 200)).append('\n');
        }
        return sb.toString();
    }

    private String truncateContent(String content, int maxLength) {
        if (content == null) {
            return "";
        }
        if (content.length() <= maxLength) {
            return content;
        }
        return content.substring(0, maxLength) + "...";
    }

    private static class AgentThreadFactory implements ThreadFactory {
        private final AtomicInteger counter = new AtomicInteger(1);

        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "agent-executor-" + counter.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    }
}
