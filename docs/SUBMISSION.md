# AEM Rockstar Submission Package (local draft)

Status: **local draft only** - nothing has been submitted, deployed, or published.
The 2026 Rockstar submission window closed on 2026-01-31; this package targets the
next cycle and should be re-checked against the official rules when it opens.

## Working title

**AEM A2UI: A brand-aware authoring agent that streams into AEM**

One line: a Java/Spring agent that turns a prompt into on-brand AEM content, streams
the work as AG-UI events (including real DAM tool calls), and writes verified pages
back to AEM.

## Why it fits the 2027 focus areas

| Focus area | How this entry maps |
|------------|---------------------|
| UI extensibility | App Builder extension for the Universal Editor rail (built, not deployed) |
| New OpenAPI integrations | AEM SDK REST/QueryBuilder/Sling integrations; GraphQL content fragments |
| EDS / aem.live | Not implemented; content export could target EDS blocks in a follow-up |

Do not claim EDS support in the entry unless an EDS block export is actually built.

## What is real (demoable today)

1. **Prompt to content** with direct LLM HTTP (OpenAI/Anthropic/Ollama) and deterministic
   template fallback.
2. **Real AEM DAM search** through QueryBuilder, reported as `source: aem` with asset
   paths and counts.
3. **AG-UI streaming** with tool calls, text deltas, step lifecycle, state snapshot,
   HITL interrupt/resolve, and `RUN_FINISHED`.
4. **Verified page creation** against AEM Author, including `jcr:content` validation,
   read-back, and cleanup.
5. **Brand validation** on apply/save flows with null-safe responses.
6. **Universal Editor extension** that builds and lints locally.

## What is not real yet (say this plainly)

- The Lit renderer covers the first suggestion form only. Full A2UI compatibility remains untested.
- Generation is not an Embabel GOAP plan; Embabel is used only for optional Jev review.
- The Universal Editor extension is not deployed and the client does not handle `ue-event`.
- IMS auth is a stub; collaboration state is in-memory.
- No measured author-time savings study exists. Do not quote a percentage.

## Demo path (about 6 minutes)

```bash
# 1. AEM Author running at http://localhost:4502 (admin:admin)
# 2. Agent
cd agent-java
AEM_ENABLED=true AEM_AUTHOR_URL=http://localhost:4502 AEM_DAM_ROOT=/content/dam/wknd-shared \
  mvn spring-boot:run

# 3. Client
cd client && npm run dev   # http://localhost:5173
```

1. Show `/aem/health` = `CONNECTED`.
2. Run the advanced stream and point out `aem_dam_search` with real WKND assets.
3. Save the generated content, open the page in AEM, then read it back.
4. Show the honest planner label (`llm` or `template`) and `damSource`.
5. Open the extension bundle locally (optional) and note deployment is pending IMS.

## Evidence to attach

- `docs/VALIDATION-2026-12-13.md`: commands and results (92 tests, live stream, DAM,
  save/read-back, extension build/lint).
- `STATE.md`: current status and known gaps.
- Test files: `AemControllerTest`, `AemContentClientTest`,
  `StreamingControllerIntegrationTest`.

## Open questions to resolve before submitting

1. Eligibility: Adobe employees and contractors are typically ineligible; confirm status.
2. Current-year rules, deadline, and required artifacts.
3. Whether the entry should lead with the Universal Editor extension (UI extensibility)
   or the streaming agent; the extension needs deployment to be a strong lead.
4. Whether to add an EDS block export in time to claim the EDS focus area.
5. Permission to publish the demo video and repository links.
