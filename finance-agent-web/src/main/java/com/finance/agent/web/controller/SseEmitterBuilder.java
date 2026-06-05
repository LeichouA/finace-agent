package com.finance.agent.web.controller;

import com.finance.agent.core.agent.ThinkingChainCollector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Creates SSE emitters and binds their lifecycle callbacks.
 */
class SseEmitterBuilder {

    private static final Logger log = LoggerFactory.getLogger(SseEmitterBuilder.class);
    private static final long DEFAULT_TIMEOUT = 5 * 60 * 1000L;

    private SseEmitterBuilder() {
    }

    static SseEmitterEmitter create(String sessionId, ThinkingChainCollector collector) {
        SseEmitter rawEmitter = new SseEmitter(DEFAULT_TIMEOUT);
        SseEmitterEmitter emitter = new SseEmitterEmitter(rawEmitter, sessionId, collector);

        emitter.registerListener();

        rawEmitter.onTimeout(() -> {
            log.warn("SSE connection timed out: {}", sessionId);
            emitter.unregisterListener();
            rawEmitter.complete();
        });

        rawEmitter.onCompletion(() -> {
            log.debug("SSE connection completed: {}", sessionId);
            emitter.unregisterListener();
        });

        rawEmitter.onError(e -> {
            log.error("SSE connection failed: {}", sessionId, e);
            emitter.unregisterListener();
        });

        return emitter;
    }
}
