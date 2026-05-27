# finance-agent 项目技术栈与 streamChat 方法分析

## 1. 项目技术栈介绍

### 1.1 总体架构与模块划分
项目采用 **Gradle 多模块单体架构**，在 `settings.gradle.kts` 中定义了 5 个子模块：

- `finance-agent-common`：通用枚举、异常、统一返回结构
- `finance-agent-api`：DTO/VO/API 契约
- `finance-agent-core`：AI 与 Agent 核心能力、Graph 编排、状态机
- `finance-agent-service`：业务服务实现、工具封装、持久化记忆
- `finance-agent-web`：Web 接口与应用启动

该分层体现了“接口契约（api）- 能力内核（core）- 业务实现（service）- 交付入口（web）”的职责分离。

### 1.2 核心语言与基础框架
根据 `build.gradle.kts` 与 `gradle.properties`：

- 语言与运行时：`Java 17`
- 构建工具：`Gradle`（多模块）
- 应用框架：`Spring Boot 3.4.4`

### 1.3 AI 与 Agent 技术栈
根据 `finance-agent-core/build.gradle.kts` 与 `AIConfig.java`：

- AI 框架：`Spring AI 1.0.1`
- 模型接入：
  - `spring-ai-openai`（兼容 OpenAI 协议，支持火山/通义等）
  - `spring-ai-deepseek`
- 路由与编排：
  - 自研 Graph（`StateGraph` / `CompiledGraph`）
  - Supervisor 模式（`Supervisor` / `SupervisorGraphBuilder`）
- 对话能力：基于 `ChatModel` / `ChatClient`

说明：README 中仍有 “LangChain4j” 字样，但当前代码主线已是 Spring AI。

### 1.4 工作流与状态管理

- `Spring StateMachine 3.2.0`：用于 Agentic Workflow（非 streamChat 主链，但属于核心能力）
- 自定义 `GraphState + Reducer`：用于多 Agent 流程中的共享状态传递

### 1.5 数据层与中间件
根据 `application.yml`、`service` 模块依赖及实现类：

- 关系数据库：`MySQL`（主业务数据 + 会话记忆持久化）
- ORM：`MyBatis-Plus 3.5.5`
- 缓存/会话：`Redis`
- 向量库：`Milvus`（向量存储配置已预留）
- JDBC 驱动：`MySQL` + `ClickHouse`
- 其他能力：
  - `EasyExcel`（导出）
  - `Spring Mail`（邮件发送）

### 1.6 接口与交互层

- Web：`spring-boot-starter-web`
- 流式输出：`SSE (SseEmitter)`
- API 文档：`Swagger Annotations + Knife4j`
- 前端：`finance-agent-web/src/main/resources/static/index.html`（内嵌 HTML/CSS/JS）

## 2. streamChat 方法流程介绍

项目中有两条 `streamChat` 主路径：

1. Graph 路径：`/api/graph/stream`
2. Multi-Agent 路径：`/api/multi-agent/stream`

以下先讲你提到的方法核心（Graph 路径），再补充主业务流路径（Multi-Agent）。

### 2.1 Graph 路径 streamChat（核心方法链）

#### 入口：`GraphAgentController.streamChat`
位置：`finance-agent-web/.../GraphAgentController.java:47`

执行步骤：

1. 接收 `GET /api/graph/stream?message=...` 请求。
2. 创建 `SseEmitter(60000L)`，即 60 秒超时。
3. 将处理逻辑提交到 `sseExecutor` 异步线程池，避免阻塞 Servlet 线程。
4. 调用 `multiAgentGraphService.streamChat(message)` 获取 `Iterator<Map<String,Object>>`。
5. 迭代发送 SSE 事件：
   - event 名：`message`
   - data：`{ current_node, partial_response }`
6. 迭代完成后发送 `done` 事件并 `emitter.complete()`。
7. 若发送异常（`IOException`），执行 `completeWithError`。

#### 业务层：`MultiAgentGraphService.streamChat`
位置：`finance-agent-core/.../MultiAgentGraphService.java:175`

执行步骤：

1. 每次请求动态构建图：`buildFinanceAgentGraph()`。
2. 初始化状态：`user_input` 写入 `DefaultGraphState`。
3. 调用 `graph.stream(initialState)`，返回 `Iterator<GraphState>`。
4. 将每个 `GraphState` 映射为前端可消费结构：
   - `current_node` <- `__current_agent__`
   - `partial_response` <- `agent_response`

#### 图执行层：`CompiledGraph.stream`
位置：`finance-agent-core/.../CompiledGraph.java:169`

`GraphStreamIterator` 的每次 `next()` 会执行：

1. 取当前节点并执行节点 Action。
2. 通过 reducer 合并新旧状态。
3. 判断是否到 finish 节点；否则通过 `getNextNode()` 计算下一节点。
4. 返回当前状态快照（`state.copy()`）。

#### 路由与 Agent 调用：Supervisor 模式
关键位置：

- `Supervisor.buildRouterAction()`：`Supervisor.java:87`
- `Supervisor.buildAgentAction()`：`Supervisor.java:105`
- `Supervisor.llmRoute()`：`Supervisor.java:171`

逻辑要点：

1. Supervisor 节点先决策下一跳 Agent（可自定义路由函数，或用 LLM 路由）。
2. 路由结果写入状态：`__next_agent__`、`__route_reason__`、`__route_finished__`。
3. Agent 节点执行后写回 `agent_response`，并记录 `__agent_history__`。
4. Agent 完成后返回 Supervisor，形成“决策 -> 执行 -> 再决策”的循环，直到 FINISH。

### 2.2 Multi-Agent 路径 streamChat（主业务流）

#### 入口
- `GET /api/multi-agent/stream`：`MultiAgentController.java:81`
- `POST /api/multi-agent/stream`：`MultiAgentController.java:97`

#### 统一处理
两者都进入 `executeStreamTask(...)`（`MultiAgentController.java:203`）。

#### 关键流程

1. 生成/解析 `sessionId`，先发 `session` 事件。
2. 根据 `agentType` 分两种模式：

- Direct 模式（指定 agentType）：
  1. 调用 `multiAgentService.streamWithAgent(...)` 获取 `Flux<String>` token 流。
  2. 每个 delta 发送 `content_delta` 事件。
  3. `blockLast()` 等流结束后发送 `final_result` + `stream_end`。

- Coordinator 模式（未指定 agentType）：
  1. 调用 `executeRequest()` 走协同编排。
  2. 一次性发送 `final_result` + `stream_end`。

3. 任意异常统一发送 `error` 事件。

#### SSE 事件封装
`SseEmitterEmitter` 将事件输出抽象成：

- `sendContentDelta`
- `sendFinalResult`
- `sendStreamEnd`
- `sendError`

这让 Controller 不直接拼事件细节，提高了可维护性。

## 3. streamChat 设计思想分析

### 3.1 分层解耦

- Controller 仅负责协议层（HTTP/SSE）
- Service 负责编排和业务流程
- Graph/Supervisor 负责路由决策与状态流转

优点是边界清晰，便于替换实现（例如替换路由算法、替换事件格式）。

### 3.2 图驱动编排而非硬编码流程

`StateGraph + Supervisor` 的核心思想是：

- 把流程抽象成“节点 + 边 + 状态”，而不是写死 `if/else` 调度树。
- 路由决策可动态化（规则/LLM皆可）。

这让多 Agent 协同从“代码分支问题”升级为“可演化流程问题”。

### 3.3 共享状态模型

通过 `GraphState` 在节点间传递上下文：

- 输入：`user_input`
- 路由元数据：`__next_agent__` / `__route_reason__`
- 执行产物：`agent_response`
- 历史轨迹：`__agent_history__`

设计上强调“状态即上下文”，降低了节点间耦合。

### 3.4 流式用户体验优先

- 使用 SSE 将中间结果持续推送给前端。
- Direct 模式支持 token 级增量（`content_delta`）。
- 独立 `sseExecutor` 降低主请求线程阻塞风险。

体现的是“先让用户看到过程，再等最终结果”的交互思想。

### 3.5 可观测性与可追踪性

- Graph 路径可记录执行历史（node、step、耗时）。
- Multi-Agent 路径有思维链事件（step_start/complete/error）和最终汇总事件。

这使线上排障、性能定位和业务解释都更可操作。

### 3.6 可扩展性设计

新增 Agent 的成本主要是：

1. 注册 Agent 定义（名称、描述、Action）
2. 纳入路由可选集合
3. 如有需要，增加前端展示映射

属于“可插拔扩展”，而不是“侵入式改造”。

### 3.7 当前设计的边界与改进建议

1. Graph 流式输出粒度偏粗
- 当前每步只输出 `current_node + partial_response`，可补充 step 序号、耗时、route_reason，提升可观测性。

2. Graph 路径固定 60 秒超时
- 长任务容易超时，建议改为配置化（与 `agent.async` 一样放到 `application.yml`）。

3. Graph `stream` 缺少显式错误事件语义
- 目前异常主要靠连接错误结束；可对齐 Multi-Agent 的 `error` 事件模型，统一前端处理。

4. 文档与实现存在轻微漂移
- README 仍提到 LangChain4j，建议更新为 Spring AI，减少认知成本。

## 4. 结论

该项目的 `streamChat` 设计核心是：**以状态图驱动多 Agent 编排，以 SSE 提供可感知的执行过程**。技术路线兼顾了：

- 工程可维护性（分层 + 封装）
- 业务可扩展性（可插拔 Agent + 路由）
- 交互体验（流式增量输出）
- 运维可观测性（执行事件与轨迹）

如果后续你希望，我可以基于这份分析再补一版“时序图 + 类图”的 PDF（会把 `/api/graph/stream` 和 `/api/multi-agent/stream` 两条链路画成可直接评审的图）。
