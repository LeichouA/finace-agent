package com.finance.agent.web.controller;

import com.finance.agent.core.graph.agent.MultiAgentGraphService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * 多 Agent 协作控制器
 */
@Tag(name = "多Agent协作", description = "基于Graph的多Agent协作接口")
@RestController
@RequestMapping("/api/graph")
@RequiredArgsConstructor
@ConditionalOnBean(MultiAgentGraphService.class)
public class GraphAgentController {

    private final MultiAgentGraphService multiAgentGraphService;
    @Qualifier("sseExecutor")
    private final ExecutorService executor;

    /**
     * 同步对话接口
     */
    @Operation(summary = "多Agent对话", description = "根据用户意图自动路由到专业Agent处理")
    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Map<String, String> request) {
        String userInput = request.get("message");
        return multiAgentGraphService.chat(userInput);
    }

    /**
     * 流式对话接口 (SSE)
     */
    @Operation(summary = "流式对话", description = "实时返回Agent执行过程")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(@RequestParam String message) {
        SseEmitter emitter = new SseEmitter(60000L); // 60秒超时

        executor.execute(() -> {
            try {
                Iterator<Map<String, Object>> stream = multiAgentGraphService.streamChat(message);

                while (stream.hasNext()) {
                    Map<String, Object> partial = stream.next();
                    emitter.send(SseEmitter.event()
                        .name("message")
                        .data(partial));
                }

                emitter.send(SseEmitter.event()
                    .name("done")
                    .data(Map.of("status", "completed")));
                emitter.complete();

            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        });

        return emitter;
    }
}
