# AEM A2UI - Current State

## Last Verified: 2026-12-13

**Branch:** `main` (local work uncommitted)
**Environment:** macOS, Java 21, Node 26, local AEM SDK Author at `http://localhost:4502` (`admin:admin`)

## Status

| Area | State |
|------|-------|
| Java agent | 92/92 tests pass; starts on port 10003 |
| Client | `npm run build` succeeds; renders custom Lit components on port 5173 |
| AEM Author | `CONNECTED`; 223 WKND DAM assets |
| DAM search | Real QueryBuilder results via `/dam/search` and the advanced stream |
| Save/read-back | Verified create + read-back; NPE regression fixed and covered by `AemControllerTest` |
| Stream | `/stream/advanced` emits 15 distinct event types, ends with `RUN_FINISHED` |
| LLM | Direct HTTP (OpenAI/Anthropic/Ollama); template fallback exercised locally |
| Jev | Optional Embabel action; disabled by default |
| Universal Editor extension | Builds locally; not deployed (needs Adobe Developer Console / IMS) |

## Streaming Event Subset (advanced)

RUN_STARTED, STEP_STARTED, STEP_FINISHED, TOOL_CALL_START, TOOL_CALL_ARGS, TOOL_CALL_END, TOOL_CALL_RESULT,
TEXT_MESSAGE_START, TEXT_MESSAGE_DELTA, TEXT_MESSAGE_END, STATE_SNAPSHOT,
CUSTOM_EVENT, INTERRUPT_REQUESTED, INTERRUPT_RESOLVED, RUN_FINISHED.

Not emitted: STATE_DELTA, MESSAGES_SNAPSHOT, RAW_EVENT.

## Known Gaps

- The Lit renderer supports one complete suggestion surface per task. Incremental updates and advanced demo surfaces remain unsupported.
- Generation is not an Embabel GOAP planner; it is direct LLM/template.
- Universal Editor extension is not deployed and the client does not handle `ue-event`.
- IMS auth is a stub; collaboration state is in-memory.
- No measured author-time savings study.

## How to Verify

```bash
cd agent-java
MAVEN_OPTS="-Xmx4g" mvn clean test
AEM_ENABLED=true AEM_AUTHOR_URL=http://localhost:4502 AEM_DAM_ROOT=/content/dam/wknd-shared \
  mvn spring-boot:run

curl -s localhost:10003/aem/health
curl -s "localhost:10003/dam/search?q=hiking&type=image"
curl -s -N "localhost:10003/stream/advanced?input=hero%20banner"
```
