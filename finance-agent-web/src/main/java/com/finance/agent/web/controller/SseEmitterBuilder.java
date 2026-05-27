package com.finance.agent.web.controller;

import com.finance.agent.core.agent.ThinkingChainCollector;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.ExecutorService;

/**
 * SseEmitter 构建器（Builder 模式）
 *
 * 封装 SseEmitter 的创建、监听器绑定、生命周期回调设置
 */
class SseEmitterBuilder {

    private static final long DEFAULT_TIMEOUT = 5 * 60 * 1000L;

    private SseEmitterEmitter emitter;
    private String sessionId;
    private ThinkingChainCollector collector;
    private long timeout = DEFAULT_TIMEOUT;

    private SseEmitterBuilder() {
    }

    /**
     * 快捷创建
     */
    static SseEmitterEmitter create(String sessionId, ExecutorService executor,
                                     ThinkingChainCollector collector) {
        return new SseEmitterBuilder()
                .sessionId(sessionId)
                .collector(collector)
                .build(executor);
    }

    SseEmitterBuilder sessionId(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    SseEmitterBuilder collector(ThinkingChainCollector collector) {
        this.collector = collector;
        return this;
    }

    SseEmitterBuilder timeout(long timeout) {
        this.timeout = timeout;
        return this;
    }

    /**
     * 构建并绑定生命周期
     */
    SseEmitterEmitter build(ExecutorService executor) {
        SseEmitter rawEmitter = new SseEmitter(timeout);
        emitter = new SseEmitterEmitter(rawEmitter, sessionId, collector);

        // 注册监听器
        emitter.registerListener();

        // 设置生命周期回调
        rawEmitter.onTimeout(() -> {
            org.slf4j.LoggerFactory.getLogger(SseEmitterBuilder.class)
                    .warn("SSE 连接超时: {}", sessionId);
            emitter.unregisterListener();
            rawEmitter.complete();
        });

        rawEmitter.onCompletion(() -> {
            org.slf4j.LoggerFactory.getLogger(SseEmitterBuilder.class)
                    .debug("SSE 连接完成: {}", sessionId);
            emitter.unregisterListener();
        });

        rawEmitter.onError(e -> {
            org.slf4j.LoggerFactory.getLogger(SseEmitterBuilder.class)
                    .error("SSE 连接错误: {}", sessionId, e);
            emitter.unregisterListener();
        });

        return emitter;
    }
}
