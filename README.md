# AEM A2UI

An AI-powered content assistant for Adobe Experience Manager (AEM) that demonstrates the power of a "Brand-Aware AI" to generate on-brand content with real-time streaming over an AG-UI event stream.

## Project Overview

Authors can generate and edit drafts, check them against configured brand rules and inspect the saved results in AEM Author.

### Implementation status (verified 2026-12-14)

- Java agent: 102/102 tests pass; starts on port 10003.
- AEM SDK: connected to local Author (`/aem/health` = `CONNECTED`); `/dam/search` returns real assets.
- Streaming: `/stream/advanced` emits lifecycle, text, tool-call, state, custom and HITL events, ending in `RUN_FINISHED`.
- Generation: direct LLM HTTP (OpenAI/Anthropic/Ollama) with deterministic brand-template fallback. Embabel is used only for the optional Jev review action, not the main generation path.
- DAM tool calls in the advanced stream use the real AEM QueryBuilder when connected and the mock list otherwise; the result reports `source: aem|mock`.
- A2UI: the Lit client renders the first Java `/tasks` suggestion as an editable form. Apply updates the preview and records a version. Try Again requests a new draft. Other variations use suggestion cards.
- Universal Editor extension: builds locally; not deployed (requires Adobe Developer Console credentials).

### Local Author demo

Open [Campaign studio](http://localhost:5173/?campaign=1) to turn a hiking brief into three to five editable WKND teasers. Pick DAM images, check copy and submit a new unpublished page for in-app review. See [setup and live checks](docs/LIVE-TESTS.md).

Open [the assistant](http://localhost:5173/) with the Java agent, Ollama and WKND Author running.
**Apply** changes the preview and records a version. **Review & Push Changes** opens
the destination field. **Deploy Component** creates a unique child page under the
selected WKND parent using a WKND teaser, then verifies the saved fields. Use
**Open draft in Author** to inspect it. This operation leaves the page unpublished.
It does not install component code or upload external images.

See [live verification](docs/LIVE-TESTS.md) for setup, cleanup and test coverage.

**Core Technologies:**

- **A2UI Protocol v0.8:** Google's Agent-to-User Interface message format (the client supports the suggestion form subset).
- **AG-UI Protocol v2.0:** Streaming event model with all 17 event types defined; the advanced stream emits the subset it needs.
- **Generation:** Direct LLM HTTP via OpenAI, Anthropic, or Ollama, with deterministic brand-template fallback.
- **Embabel Agent Framework:** Used for the optional Jev review action, disabled by default.
- **Multi-LLM Support:** OpenAI, Anthropic, and Ollama (for local development).
- **Adobe Spectrum:** Adobe's official design system for a professional and intuitive UI.
- **Real AEM SDK Integration:** Live connection to AEM Author with DAM search, content creation, and workflow submission.

## Understanding A2UI vs AG-UI

### Optional Jev content review

The Java backend includes `JevReviewAgent`, an Embabel `@Action` that assesses
generated drafts using TypeSafe's typed Choice, Score and Noul questions. The
active `/tasks` and regeneration paths invoke it directly after draft generation.
Deterministic brand checks run first; the resulting review route is advisory.

It is disabled by default. Set `JEV_ENABLED=true` and `TYPESAFE_API_KEY` to enable
live calls; `TYPESAFE_MODEL` defaults to `jev-1.13.0`. These settings are independent
of the generative LLM provider, so enabling Jev also reviews template-generated
drafts. The suggestion artifact contains the typed assessment and the A2UI form
shows a review summary. No content is published or sent to a fallback LLM.

See the [Jev integration specification](docs/JEV-INTEGRATION.md) and
[architecture](ARCHITECTURE.md#jev-and-embabel-review-integration) for contracts,
limitations and test commands.

See [SLICC Integration](docs/SLICC-INTEGRATION.md) for the external browser-operator example.

This project uses two complementary protocols:

| Protocol | Purpose | Example |
|----------|---------|---------|
| **A2UI** | Message format for rich UIs | Defines content, UI, actions |
| **AG-UI** | Real-time streaming (17-type event model) | Updates appear as they're generated |

### AG-UI Protocol - Event Model (17 Event Types)

The backend defines the complete **AG-UI event model** with all 17 event types. The advanced stream
(`/stream/advanced`) emits lifecycle, step, tool-call, state, custom, and HITL events; it does not
currently emit `STATE_DELTA`, `MESSAGES_SNAPSHOT`, or `RAW_EVENT`. See `/stream/health` for the
declared model and the integration tests for the emitted subset.

| Category | Events | Description |
|----------|--------|-------------|
| **Lifecycle** | `RUN_STARTED`, `RUN_FINISHED`, `RUN_ERROR`, `STEP_STARTED`, `STEP_FINISHED` | Agent run lifecycle tracking |
| **Text Message** | `TEXT_MESSAGE_START`, `TEXT_MESSAGE_DELTA`, `TEXT_MESSAGE_END` | Streaming text generation |
| **Tool Call** | `TOOL_CALL_START`, `TOOL_CALL_ARGS`, `TOOL_CALL_END`, `TOOL_CALL_RESULT` | Real-time tool execution (e.g., AEM DAM search) |
| **State** | `STATE_DELTA`, `STATE_SNAPSHOT`, `MESSAGES_SNAPSHOT` | State synchronization for UI recovery |
| **Extension** | `RAW_EVENT`, `CUSTOM_EVENT` | AEM-specific events (e.g., `aem.content.ready`) |
| **HITL** | `INTERRUPT_REQUESTED`, `INTERRUPT_RESOLVED` | Human-in-the-Loop approval |

**See [docs/PROTOCOL.md](docs/PROTOCOL.md)** for a detailed explanation of both protocols and how they work together.

### Architecture Deep Dive

For a technical architectural perspective including integration patterns, scalability, and deployment strategies, see **[ARCHITECTURE.md](ARCHITECTURE.md)**.

### Brand Alignment Scoring (Textual & Visual)

To provide authors with immediate feedback, the application includes a comprehensive brand alignment scoring system. This feature analyzes generated content and provides a score indicating how well it aligns with the brand guidelines, along with a list of factors that contributed to the score. This now includes both textual and visual alignment.

### Visual Brand Alignment

The AI now considers visual brand guidelines when suggesting images. The `brand-config.json` includes `visuals` properties (e.g., `styleKeywords`, `brandColors`). The AI selects images from a predefined library that best match these visual cues. In the live preview, a **"Brand Aligned"** or **"Review Visual"** badge appears on images, indicating their adherence to the brand's visual style.

### SEO Optimization

A new SEO analysis panel provides real-time feedback on the generated content's search engine optimization. For each generated content piece, the panel displays:

-   An overall **SEO Score**.
-   **Suggested Meta Title and Meta Description** based on the content.
-   **Recommended Keywords** relevant to the component type and content.
-   A **Readability Score** to ensure content is easy to digest.
-   Identified **Issues** (e.g., sub-optimal title length, missing keywords).

This feature empowers authors to create content that is not only on-brand but also optimized for search engines.

### Brand-Aware AI

The cornerstone of this demo is its "Brand-Aware AI." The AI's content generation is guided by a `brand-config.json` file, which defines the brand's voice, tone, messaging pillars, and includes examples of on-brand content. This ensures that all generated content is consistent with the brand's identity.

### Advanced Client-Side Features

The client is a feature-rich application built with Adobe's Spectrum design system and includes:

- **Content Wizard:** A guided, 3-step process for creating content.
- **Page Builder:** A multi-page builder with drag-and-drop functionality for creating complex layouts.
- **AEM Authoring Preview:** A realistic simulation of the AEM authoring environment, complete with Edit, Preview, and Structure modes.
- **Multiple Input Modes:** Switch between a guided wizard, a quick-entry text field, and a full page builder.
- **Inline Editing:** Click to edit text directly in the live preview.
- **Component Library:** A rich library of 20 component types across 7 categories.
- **AG-UI Demo Hub:** Curated demos for workflow orchestration, governance, component config, DAM assembly, personalization, and experience fragments.
- **Guided Narrative Mode:** Story-driven stepper with progress tracking and event log.
- **Telemetry Panel:** Live view of demo/agent events with a summary feed.
- **Content Fragment Sync:** Save and update content fragments directly from the assistant.
- **Deterministic Demo Mode:** Use `/?demo=1` for stable demo content and visual tests.

### Demo Feature Flag

Set `aem.demo.enabled=false` to disable demo-only endpoints (e.g., `/demo/*`, `/stream/governance`).

### Sophisticated Agent Backend

The Java-based agent provides features such as:

- **Direct LLM Generation:** OpenAI, Anthropic, or Ollama over HTTP, with deterministic template fallback.
- **Optional Jev Review:** Embabel `@Action` for typed, advisory review; disabled by default.
- **Multiple Variation Generation:** Generates three variations for each content request: "original," "bold and impactful," and "friendly and conversational."
- **Pluggable LLM Providers:** Easily switch between different LLM providers with graceful fallback to template-based generation.
- **Governance Streaming:** SSE stream for compliance checks with HITL interrupt signals.
- **Component Mapping:** Maps AI suggestions to AEM component properties for apply/update flows.
- **Telemetry Capture:** Aggregates agent activity for demo observability.

## Project Structure

```
aem-a2ui/
├── README.md                 # This file
├── agent/                    # Python agent (FastAPI) - Basic Demo
├── agent-java/               # Java agent (Spring Boot) - Advanced Features
├── client/                   # Web client (Lit + Adobe Spectrum)
└── extension/                # App Builder Universal Editor extension
    ├── app.config.yaml       # Top-level App Builder config ($include of ext.config)
    ├── eslint.config.js      # Flat ESLint config (@adobe/eslint-config-aio-lib-config)
    └── src/
        ├── app-metadata.json # Extension registration metadata (generated by hook)
        └── universal-editor-ui-1/
            ├── ext.config.yaml  # Extension point universal-editor/ui/1
            ├── web-src/         # Parcel web bundle (index.html + panel.html)
            └── actions/         # Runtime actions (generate, suggest)
```

### Universal Editor Extension

The `extension/` directory is an [Adobe App Builder](https://developer.adobe.com/app-builder/docs/overview/)
extension that surfaces the AEM A2UI assistant inside the AEM Universal Editor rail.

- **Extension point:** `universal-editor/ui/1` (see `src/universal-editor-ui-1/ext.config.yaml`)
- **`web-src/index.html`** registers the extension via `@adobe/uix-guest` and posts events over a `BroadcastChannel`
- **`web-src/panel.html`** attaches to the host and embeds Campaign studio at `AI_CLIENT_URL` (default `http://localhost:5173`).
- **`actions/`** are OpenWhisk runtime actions (`generate`, `suggest`) that call the Java agent at `AI_AGENT_URL`

**Build and test locally:**

```bash
cd extension
npm install
npm run build          # aio app build (2 actions + Parcel web bundle)
npm run lint           # eslint src/
aio app dev            # needs .env with IMS credentials (see .env template)
```

The built web bundle lands in `dist/universal-editor-ui-1/web-prod/` and can be served
statically for local testing (e.g. `python3 -m http.server`). The registration page
(`index.html`) and rail host (`panel.html`) load independently of the App Builder host;
`panel.html` shows an error state if no host page is connected.

**Verified 2026-12-13:** `npm install`, `npm run build` (2 actions + web assets), and
`npm run lint` (0 errors, 6 JSDoc warnings) all pass. Campaign studio accepts `ue-event` messages from its parent at the configured panel origin. See [local verification](docs/LIVE-TESTS.md).

> **Note:** The extension has not been deployed yet. Deployment requires `aio login` with
> Adobe Developer Console credentials (`aio app deploy`).

## Getting Started

### Quick Start (5 minutes)

Follow the **[QUICKSTART.md](QUICKSTART.md)** for a hands-on tutorial.

### Understand the Concepts

See **[CONCEPTS.md](CONCEPTS.md)** for AEM-to-A2UI concept mapping.

### Learn Why A2UI Matters

See **[docs/VALUE_PROPOSITION.md](docs/VALUE_PROPOSITION.md)** for the business case.

### Read the Full Story

See **[docs/A2UI_STORY.md](docs/A2UI_STORY.md)** for a narrative guide with diagrams.

### Architecture Deep Dive

For technical architects, see **[ARCHITECTURE.md](ARCHITECTURE.md)** for:
- Problem analysis and solution approach
- Integration patterns with AEM
- Scalability and deployment strategies
- Security architecture
- Trade-offs and decisions

### Plan Future Work

See **[PLAN.md](PLAN.md)** for upcoming features.

---

## Prerequisites

- Java 21+ and Maven (for the Java agent)
- Node.js 18+ (for the client)
- `@adobe/aio-cli` (for the App Builder extension) — `npm install -g @adobe/aio-cli`
- (Optional) Ollama for local AI generation

### 1. Start the Java Agent

**Without AI (Template-based):**

```bash
cd agent-java
mvn spring-boot:run
```

**With AI (using Ollama):**

First, ensure Ollama is running and has a model available (e.g., `ollama run llama3.2`).

```bash
cd agent-java
AI_ENABLED=true LLM_PROVIDER=ollama mvn spring-boot:run
```

### 2. Start the Client

```bash
cd client
npm install
npm run dev
```

### 3. Open in Browser

Navigate to `http://localhost:5173` to see the application in action.

## Streaming Endpoints

The project provides multiple streaming endpoints for real-time content generation:

| Endpoint | Description | Events |
|----------|-------------|--------|
| `/stream/generate` | Basic SSE streaming | Lifecycle + Text Message events |
| `/stream/advanced` | AG-UI with real AEM DAM search and HITL | Lifecycle, text, tool, state, custom, HITL (emitted subset) |
| `/stream/raw` | Raw LLM token streaming | Raw tokens as generated |
| `/stream/health` | Protocol health check | Lists all supported events |
| `/stream/governance` | Governance streaming for compliance checks | CUSTOM_EVENT + HITL |

### Example: Advanced Streaming Workflow

```
STEP 1: 🔍 Analyzing request...    → STEP_STARTED (parse_intent)
STEP 2: 🖼️ Searching AEM DAM...   → TOOL_CALL_START (aem_dam_search)
STEP 3: ✨ Generating content...   → TEXT_MESSAGE_DELTA (streaming)
STEP 4: 📤 Delivering content...   → STATE_SNAPSHOT (recovery)
→ CUSTOM_EVENT: aem.content.ready
→ RUN_FINISHED
```

## AEM SDK Integration

Real integration with local AEM SDK:

| Feature | Status | Description |
|---------|--------|-------------|
| **DAM Browse/Search** | ✅ | Browse folders, search assets with MIME filters |
| **Content Creation** | ✅ | Create pages and content fragments |
| **Workflow Submit** | ✅ | Submit to AEM workflow engine |
| **Health Check** | ✅ | Automatic connection monitoring |
| **GraphQL** | ✅ | Content Fragment queries |
| **Webhooks** | ✅ | AEM event handlers |

## Demo Endpoints

Demo-only endpoints (controlled by `aem.demo.enabled`) provide curated, deterministic responses:

| Endpoint | Method | Description |
|----------|--------|-------------|
| `/demo/governance/check` | POST | Run governance checks on sample content |
| `/demo/component-schema` | GET | Return component configuration schema |
| `/demo/dam-assembly` | POST | Suggest DAM asset assembly |
| `/demo/personalize` | POST | Provide persona-based variations |
| `/demo/localize` | POST | Localize content variants |
| `/demo/xf` | POST | Generate experience fragment proposals |

## Quality & Testing

- **Checkstyle + JaCoCo:** Enforced for Java code style and coverage reporting.
- **Playwright Visual Regression:** Screenshot-based UI regression tests in `client/tests/visual`.

## Features Implemented

- [x] AG-UI event model (17 types defined; advanced stream emits lifecycle, text, tool, state, custom, HITL)
- [x] Real-time SSE streaming with word-by-word updates
- [x] Multi-step workflow visualization with icons
- [x] Tool call visualization (real AEM DAM QueryBuilder when connected)
- [x] State synchronization for UI recovery
- [x] Direct AEM SDK integration (DAM, Content, Workflows)
- [x] Brand alignment scoring (textual + visual)
- [x] 20 component types across 7 categories
- [x] Collaborative review workflow (in-memory)
- [x] Universal Editor extension built locally (deployment pending IMS credentials)
- [x] AI-driven component recommendations
- [x] Multi-LLM support (OpenAI, Anthropic, Ollama)
- [x] Governance streaming with HITL interrupts
- [x] Guided narrative demo mode
- [x] Telemetry panel
- [x] Visual regression tests (Playwright)
- [x] Render the Java suggestion form in the client
- [ ] Measured author-time savings study

## Future Enhancements

- [x] Human-in-the-Loop approval (INTERRUPT_REQUESTED/RESOLVED)
- [x] Real-time progress bars (STATE_DELTA events)
- [ ] Multi-language support
- [ ] Custom brand config upload UI
- [ ] A/B testing for content variations
- [ ] Enterprise SSO (Adobe IMS)

## License

Apache 2.0
