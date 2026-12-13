# Local validation — 2026-10-15

Original verdict: not ready for an end-to-end demo or production deployment.

## Fix verification — 2026-10-24

The standalone template-mode authoring flow now works. Live AEM integration and production readiness remain unverified.

- Fixed the blank page by mapping SockJS's `global` reference to `globalThis` in Vite.
- Fixed credentialed SockJS requests by replacing the hardcoded wildcard with the configured CORS origin list.
- Corrected version-history read and restore URLs to include the backend's `/reviews` prefix.
- Frontend production build and `git diff --check` pass.
- All 87 Java tests pass, including new integration tests proving that SockJS accepts the configured credentialed origin and rejects an untrusted origin.
- Fresh browser verification: application renders, WebSocket connects, submitting a prompt returns a suggestion and renders its preview. The earlier version-history and CORS errors no longer occur. The missing favicon and development/accessibility warnings remain.
- Backend SSE verification reached `RUN_FINISHED` with text and state events; this used template generation.
- No AEM content was saved or published. AEM Author remains unavailable; live AI/Jev calls and Universal Editor deployment remain unverified.
- Network inspection confirms HTTP 200 for generation, SockJS discovery, and version history. Several external Unsplash demo thumbnails were blocked by the browser (`ERR_BLOCKED_BY_ORB`); image availability is still a demo limitation.

Browser evidence: `.playwright-cli/console-2026-10-24T11-59-00-622Z.log`. Test log: `/tmp/aem-a2ui-fix-tests.log`.

## Evidence

- Previous validation: frontend production build succeeded; 85 Java tests passed outside the sandbox. These checks were not rerun today.
- Java agent started successfully with AI and Jev disabled, AEM enabled, and Author URL `http://localhost:4502`.
- `POST /tasks` returned HTTP 200 and a completed task with A2UI messages for a hero draft. Server log explicitly identified template-only generation; this does not validate an LLM.
- `GET /stream/health` returned HTTP 200. Actual streaming remains unverified: the subsequent stream request could not connect to the backend.
- `GET /aem/health` reported `DISCONNECTED`. Aggregate actuator health returned HTTP 503 because AEM Author refused the connection.
- Docker CLI could not connect to the local Colima daemon.
- Browser opened `http://localhost:5173/`, but rendered a blank page. Console exception: `ReferenceError: global is not defined` in the Vite dependency bundle for `sockjs-client`. Browser evaluation confirmed empty body text and an unregistered `aem-assistant` custom element.
- No AEM content was saved, synced, or published. Live generation, Jev API calls, Universal Editor deployment, and AEM persistence were not validated.

Browser evidence: `.playwright-cli/console-2026-10-15T13-47-40-178Z.log`. Temporary backend evidence: `/tmp/aem-a2ui-runtime.log` and `/tmp/aem-a2ui-draft.json`.

## Investment assessment

Keep as a bounded authoring experiment if there is a real author or team willing to trial it. The useful hypothesis is that contextual drafts, asset selection, review, and approved application to an existing AEM component reduce author effort.

The current breadth does not establish that hypothesis. Workflow submission can fall back to a mock after a real integration failure; collaboration state is held in process-local maps. The value-proposition document's readiness and percentage productivity claims should be treated as unverified claims, not measured results.

Suggested continuation gate: demonstrate one real component workflow from prompt through preview, explicit approval, AEM save, and read-back; compare completion time and correction effort with manual authoring. Defer additional feature breadth until that succeeds. If no intended user will trial it, preserve the reusable integration and protocol work and archive the prototype.
