package com.finance.agent.core.agent;

import reactor.core.publisher.Flux;

/**
 * Agent 缁熶竴鍩虹鎺ュ彛
 *
 * 鎵€鏈変笓涓?Agent 閮藉簲瀹炵幇姝ゆ帴鍙ｏ紝纭繚缁熶竴鐨勮皟鐢ㄦ柟寮? */
public interface BaseAgent {

    /**
     * 鑾峰彇 Agent 绫诲瀷
     */
    AgentType getAgentType();

    /**
     * 鑾峰彇 Agent 鍚嶇О
     */
    default String getName() {
        return getAgentType().getName();
    }

    /**
     * 鑾峰彇 Agent 鍒悕
     */
    default String getAlias() {
        return getAgentType().getAlias();
    }

    /**
     * 鎵ц Agent 浠诲姟
     *
     * @param sessionId 浼氳瘽ID
     * @param request   鐢ㄦ埛璇锋眰
     * @return 鎵ц缁撴灉
     */
    String execute(String sessionId, String request);

    /**
     * 流式执行 Agent 任务，默认回退为一次性结果。
     */
    default Flux<String> streamExecute(String sessionId, String request) {
        return Flux.just(execute(sessionId, request));
    }

    /**
     * 鑾峰彇绯荤粺鎻愮ず璇?     */
    String getSystemPrompt();

    /**
     * 鑾峰彇 Agent 鎻忚堪
     */
    default String getDescription() {
        return getAgentType().getName() + "(" + getAgentType().getAlias() + ")";
    }
}
