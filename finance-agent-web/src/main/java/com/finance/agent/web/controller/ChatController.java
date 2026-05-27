package com.finance.agent.web.controller;

import com.finance.agent.api.dto.ChatRequest;
import com.finance.agent.api.vo.ChatResponse;
import com.finance.agent.common.result.Result;
import com.finance.agent.service.agent.AgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ExecutorService;

/**
 * AI对话控制器
 */
@Tag(name = "AI对话", description = "与财务智能体对话的接口")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {
    
    private final AgentService agentService;
    @Qualifier("sseExecutor")
    private final ExecutorService executorService;
    
    @Operation(summary = "对话", description = "与财务智能体进行对话")
    @PostMapping
    public Result<ChatResponse> chat(@RequestBody ChatRequest request) {
        ChatResponse response = agentService.chat(request);
        return Result.success(response);
    }
    
    @Operation(summary = "流式对话", description = "使用SSE进行流式对话")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(60000L);
        
        executorService.execute(() -> {
            try {
                ChatResponse response = agentService.chat(request);
                
                // 模拟流式输出（实际应使用TokenStream）
                String content = response.getContent();
                int chunkSize = 20;
                
                for (int i = 0; i < content.length(); i += chunkSize) {
                    int end = Math.min(i + chunkSize, content.length());
                    String chunk = content.substring(i, end);
                    
                    emitter.send(SseEmitter.event()
                            .name("message")
                            .data(chunk));
                    
                    Thread.sleep(50); // 模拟打字效果
                }
                
                emitter.send(SseEmitter.event()
                        .name("done")
                        .data("[DONE]"));
                emitter.complete();
                
            } catch (IOException | InterruptedException e) {
                emitter.completeWithError(e);
            }
        });
        
        return emitter;
    }
    
    @Operation(summary = "清除会话", description = "清除指定会话的记忆")
    @DeleteMapping("/{conversationId}")
    public Result<Void> clearConversation(@PathVariable String conversationId) {
        agentService.clearMemory(conversationId);
        return Result.success();
    }
}
