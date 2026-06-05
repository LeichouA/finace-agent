# Finance Agent

Spring Boot based finance multi-agent service.

## Current HTTP API

Only one business API is exposed:

```http
POST /api/multi-agent/stream
Accept: text/event-stream
Content-Type: application/json
```

Request body:

```json
{
  "conversationId": "optional-existing-session-id",
  "message": "user message",
  "agentType": "optional-compatibility-field"
}
```

`agentType` is kept only for request compatibility. Runtime routing is handled by the unified multi-agent coordinator.

## Project Layout

```text
finance-agent/
  finance-agent-common/   shared result and exception utilities
  finance-agent-api/      DTOs and SSE event payloads for the stream API
  finance-agent-core/     agents, coordinator, memory, workflow primitives
  finance-agent-service/  agent registration and orchestration services
  finance-agent-web/      application bootstrap and the stream controller
  docs/                   SQL and domain notes
```

## Build

```bash
./gradlew clean build -x test
```

## Run

```bash
./gradlew :finance-agent-web:bootRun
```

Default local API base:

```text
http://localhost:7896/api/multi-agent
```
