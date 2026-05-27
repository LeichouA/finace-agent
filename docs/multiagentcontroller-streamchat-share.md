# MultiAgentController.streamChat 流程解析（分享版）

## 1. 分析范围

本文只分析 `MultiAgentController` 中的流式对话能力：

- `streamChat(...)`（GET，SSE）
- `streamChatPost(...)`（POST，SSE）
- `executeStreamTask(...)`（两者共享的核心执行逻辑）

核心代码位置：

- `finance-agent-web/src/main/java/com/finance/agent/web/controller/MultiAgentController.java:81`
- `finance-agent-web/src/main/java/com/finance/agent/web/controller/MultiAgentController.java:97`
- `finance-agent-web/src/main/java/com/finance/agent/web/controller/MultiAgentController.java:203`

---

## 2. 一句话概括

`streamChat` 的设计是：**先快速返回 `SseEmitter`，再异步执行任务并持续推送事件；按是否指定 `agentType`，在“Direct Token 流”与“Coordinator 汇总流”两条路径间切换**。

---

## 3. 入口层流程

### 3.1 GET 入口：`streamChat(...)`

位置：`MultiAgentController.java:81`

执行步骤：

1. 接收参数：`conversationId`（可空）、`message`（必填）、`agentType`（可空）。
2. 调用 `resolveSessionId(...)`：
   - 有 `conversationId`：复用会话；
   - 无 `conversationId`：生成 UUID。
3. 用 `SseEmitterBuilder.create(...)` 构建 `SseEmitterEmitter`（封装了事件发送和监听器注册）。
4. 提交异步任务：`executor.submit(() -> executeStreamTask(...))`。
5. 立即返回 `emitter.getEmitter()`，客户端开始接收 SSE。

### 3.2 POST 入口：`streamChatPost(...)`

位置：`MultiAgentController.java:97`

与 GET 入口逻辑完全一致，仅参数来源不同（来自 `MultiAgentChatRequest`）。

---

## 4. 核心执行流程：`executeStreamTask(...)`

位置：`MultiAgentController.java:203`

### 4.1 统一前置动作

1. `emitter.sendSession(sessionId)`：先下发会话标识，便于前端绑定上下文。
2. 记录开始时间 `startTime`，用于最终 `elapsed`。
3. 计算 `effectiveAgent`：
   - 有 `agentType`：使用该 agent；
   - 无 `agentType`：标记为 `coordinator`。

### 4.2 分支 A：Direct 模式（`agentType` 非空）

触发条件：`agentType != null && !agentType.isBlank()`

执行链：

1. 调 `multiAgentService.streamWithAgent(agentType, sessionId, message)` 获得 `Flux<String>`。
2. `filter` 掉空 token。
3. `doOnNext` 对每个 token：
   - 追加到 `fullContent`；
   - 发送 `content_delta` 事件（增量推送）。
4. `blockLast()` 等待流结束。
5. 发送 `final_result`（完整内容、agent、耗时）。
6. 发送 `stream_end`，随后 `emitter.complete()`。

结果特征：**前端能看到逐 token 增量内容，实时性最高。**

### 4.3 分支 B：Coordinator 模式（`agentType` 为空）

执行链：

1. 调 `executeRequest(sessionId, message, agentType)`（内部走 `ExecutionStrategy`，空 `agentType` 时为 `COORDINATOR`）。
2. 一次性拿到 `CollaborationResult`。
3. 发送 `final_result`。
4. 发送 `stream_end`，随后 `emitter.complete()`。

结果特征：**不是 token 流，而是编排完成后的汇总输出。**

### 4.4 异常处理

任意分支异常统一进入 `catch`：

1. 打日志：`Stream processing failed`
2. 发送 `error` 事件：`emitter.sendError(sessionId, e)`
3. 由 `sendError` 内部触发 `completeWithError`。

---

## 5. SSE 事件协议（该方法实际产出）

依赖发送器：`SseEmitterEmitter`（`finance-agent-web/src/main/java/com/finance/agent/web/controller/SseEmitterEmitter.java`）

| 事件名 | 发送时机 | 关键字段 |
|---|---|---|
| `session` | 流开始 | `conversationId` |
| `content_delta` | 仅 Direct 模式，逐 token | `conversationId`, `delta`, `processedAgent` |
| `final_result` | 任务完成 | `conversationId`, `content`, `processedAgent`, `elapsedMs` |
| `stream_end` | 流正常结束 | `conversationId` |
| `error` | 异常时 | `conversationId`, `errorMessage` |

---

## 6. 时序图（便于分享）

```text
Client
  |  GET/POST /api/multi-agent/stream
  v
MultiAgentController.streamChat*
  |-- resolveSessionId
  |-- create SseEmitterEmitter
  |-- submit executeStreamTask (async)
  '-- return SseEmitter immediately

executeStreamTask
  |-- send(session)
  |-- if agentType present ------------------------------.
  |      streamWithAgent(...): Flux<String>             |
  |      for each delta -> send(content_delta)          |
  |      on complete -> send(final_result), stream_end  |
  |-----------------------------------------------------|
  |-- else (coordinator) -------------------------------.
  |      executeRequest(...)                            |
  |      send(final_result), stream_end                |
  |-----------------------------------------------------|
  '-- on error -> send(error)
```

---

## 7. 设计思想（只针对该方法）

### 7.1 “快返回 + 异步执行”优先

Controller 先返回 `SseEmitter`，再后台跑任务，避免长请求阻塞 Web 线程。

### 7.2 “双通道流式策略”

同一个 `/stream` 接口支持两种体验：

- Direct：token 级流式，偏实时交互；
- Coordinator：结果级流式，偏编排稳定输出。

这是一种兼顾实时性与稳定性的折中设计。

### 7.3 “事件语义标准化”

通过 `session / content_delta / final_result / stream_end / error` 形成稳定协议，前端可按事件类型驱动 UI，不耦合后端内部执行细节。

### 7.4 “控制层轻编排”

`executeStreamTask` 只做流程分派与事件编排，复杂能力下沉到 `MultiAgentService`。可维护性较好。

---

## 8. 可优化点（分享时可作为讨论项）

1. `blockLast()` 会占用异步线程直到流完成。
建议：若并发量继续上升，可评估全异步 SSE 推送，减少线程占用。

2. `agentType` 判空分支决定输出模式，行为差异较大。
建议：在接口文档明确“有 agentType = token 流；无 agentType = 汇总流”。

3. 缺少统一 traceId。
建议：在 `session` 事件里补充 trace 字段，方便链路追踪与日志关联。

---

## 9. 结论

`MultiAgentController.streamChat` 的关键价值是：**用统一 SSE 接口封装了两类执行模式，并通过标准事件协议向前端稳定暴露流式过程**。  
这使它既能支持“实时打字机”体验，也能承载“多 Agent 编排结果”的稳态输出。
