# Validation - 2026-12-13

Environment: macOS, Java 21.0.8, Node 26.3.1, Spring Boot 3.5.0, local AEM SDK Author
`http://localhost:4502` (WKND content, 223 DAM assets), backend on `:10003`.

## Commands and results

### Java tests

```bash
cd agent-java && MAVEN_OPTS="-Xmx3g" mvn -q clean test
```

- 92 tests, 0 failures, 0 errors, 0 skipped.
- Includes new `AemControllerTest` regression tests for the null brand-validation NPE
  in save/update/apply, and `AemContentClientTest` for page-content verification.

### Client

```bash
cd client && npm test && npm run build && npm run build:app && npm run lint
```

- Unit tests: 36 passed across 8 files (`web-test-runner`).
- Build succeeds (`dist/aem-a2ui-client.js`, ~2.0 MB / 350 kB gzip).
- Lint: 0 errors, 96 warnings (unused vars/any).
- `@a2ui/lit` removed from `package.json` because the client does not use it.

### Extension

```bash
cd extension && npm install && npm run build && npm run lint
```

- Build: 2 actions and web assets built for `universal-editor/ui/1`.
- Lint: 0 errors, 6 JSDoc warnings.
- Not deployed (requires Adobe Developer Console / IMS).

### AEM integration

```bash
curl -s localhost:10003/aem/health
```

```json
{"connected":true,"authorUrl":"http://localhost:4502","enabled":true,"status":"CONNECTED"}
```

```bash
curl -s "localhost:10003/dam/search?q=hiking&type=image"
```

- 22 image assets; first `/content/dam/wknd-shared/en/activities/hiking/hiking-campaign.jpg`.

### Advanced stream

```bash
curl -s -N "localhost:10003/stream/advanced?input=hero%20banner%20for%20hiking%20season"
```

- 15 distinct event types: `RUN_STARTED`, `STEP_STARTED`, `STEP_FINISHED`,
  `TOOL_CALL_START/ARGS/END/RESULT`, `TEXT_MESSAGE_START/DELTA/END`, `STATE_SNAPSHOT`,
  `CUSTOM_EVENT`, `INTERRUPT_REQUESTED`, `INTERRUPT_RESOLVED`, `RUN_FINISHED`.
- Tool names: `content_generator`, `aem_dam_search` (no `embabel_agent_invoke`).
- DAM result: `source=aem`, `count=18`.
- `RUN_FINISHED`: `planner=llm`, `damSource=aem`, `damAssetCount=18`, `totalSteps=4`.
- The local LLM path was exercised (live Ollama/OpenAI-compatible endpoint available).

### Save / read-back / delete

- `POST /aem/content` with a valid template created the page and `jcr:content`
  (`jcr:title`, `jcr:description`, `cq:template` verified by read-back).
- An invalid template now fails instead of silently creating a bare `cq:Page`
  (`createPage` verifies `/jcr:content.json`).
- Cleanup: temporary pages deleted; `DELETE` -> 204, subsequent `GET` -> 404.

## Fixes validated

1. `Map.of(..., null)` NPE on absent brand validation (save/update/apply).
2. DAM MIME filter was double-encoding `%`, returning 0 assets; now uses
   `URI.create` plus fully encoded `image/%25`.
3. Sling partial page creation (page node without `jcr:content`) is detected.
4. Stream labels/planner no longer claim Embabel GOAP; real tool names and DAM source.

## Not validated here

- Universal Editor deployment and in-editor `ue-event` round trip.
- Adobe IMS authentication.
- Measured author-time savings (no user study).
- Load, multi-tenant, or production security behavior.

## Suggestion form follow-up

- Both the reusable library and standalone app built locally. Serve the app
  from `client/` with `npm run preview -- --mode app --port 5173` after
  `npm run build:app`.
- In Chrome, a quick prompt sent one POST to `/tasks`. The client rendered
  the Java suggestion form. Editing the title and clicking Apply updated the
  preview and saved a version. GET on the same `/reviews/content/{id}/versions`
  endpoint returned the edited title. This check used template generation
  with AEM and Jev disabled.
- Both Compose files passed configuration checks. Docker Desktop and Colima
  were unavailable, so the container build and runtime remain unverified.
  The production Compose agent requires an API key. The standalone client
  does not supply that key.
