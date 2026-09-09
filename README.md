# Supplier Report Agent

Spring Boot service focused on supplier report querying, analysis, and email delivery.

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
  "agentType": "vendor"
}
```

`agentType` is optional for compatibility; when present, only `vendor` is accepted. The runtime exposes only supplier analysis and report email tools.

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
