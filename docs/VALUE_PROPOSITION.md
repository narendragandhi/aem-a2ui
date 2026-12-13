# AEM A2UI Assistant - Value Proposition

## Production Readiness Assessment

| Area | Status | Notes |
|------|--------|-------|
| **Code Quality** | ✅ Verified | Checkstyle + JaCoCo; 92/92 Java tests pass (2026-12-13) |
| **Architecture** | ⚠️ Prototype | The Lit client renders the Java suggestion form subset |
| **Generation** | ✅ Verified | Direct LLM HTTP (OpenAI/Anthropic/Ollama) with template fallback; Embabel used only for optional Jev review |
| **Security** | ⚠️ Review needed | Demo-friendly auth, IMS stub, and CORS require production hardening |
| **Scalability** | ⚠️ Untested | Stateless services, but no load or multi-tenant testing |
| **Documentation** | ✅ Updated | README + protocol, architecture, quickstart, story docs reflect current behavior (2026-12-13) |
| **AEM Integration** | ✅ Verified locally | Live AEM SDK Author: health, DAM search, page create/read-back |
| **Observability** | ✅ Implemented | Telemetry endpoints + UI summary panel |
| **UI Regression** | ✅ Implemented | Playwright visual regression suite |

**Verdict**: Ready for a **local demo/POC** against AEM SDK. Not production-ready; you would still need:
- Enterprise auth (Adobe IMS) and security hardening (auth, rate limiting)
- A2UI client rendering
- Universal Editor extension deployment
- Database persistence and multi-tenant isolation

---

## The Problem

AEM authors spend significant time on repetitive content tasks:
- Writing headlines, descriptions, CTAs
- Configuring component properties
- Finding/selecting assets from DAM
- Ensuring brand consistency

> No author-time study has been run for this project; the magnitude of savings below is an unvalidated hypothesis.

## The Solution

**AI-powered content assistant that lives inside AEM authoring UI**

```
┌─────────────────────────────────────────────────────────────┐
│  AEM Page Editor                                            │
│  ┌─────────────────────────┐  ┌──────────────────────────┐ │
│  │                         │  │  🤖 AI Assistant         │ │
│  │     Page Canvas         │  │                          │ │
│  │                         │  │  "Create a hero for      │ │
│  │   [Hero Component]      │  │   summer sale"           │ │
│  │                         │  │                          │ │
│  │                         │  │  ┌────────────────────┐  │ │
│  │                         │  │  │ Summer Savings!    │  │ │
│  │                         │  │  │ Up to 50% off...   │  │ │
│  │                         │  │  │ [Shop Now]         │  │ │
│  │                         │  │  └────────────────────┘  │ │
│  │                         │  │  [Apply] [Regenerate]    │ │
│  └─────────────────────────┘  └──────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

## Key Differentiators

| Feature | Traditional Approach | This Solution |
|---------|---------------------|---------------|
| **Content Creation** | Manual typing | AI generates contextual content |
| **Component Config** | Complex dialogs | Conversational wizard |
| **Asset Selection** | Browse DAM manually | AI suggests relevant assets |
| **Brand Voice** | Style guides (often ignored) | Enforced via LLM prompts |
| **Updates** | Deploy new clientlibs | Update agent prompts |
| **Governance** | Post-hoc review | Live compliance streaming with HITL |
| **Observability** | Ad hoc logs | Built-in telemetry feed |
| **Demos** | Static slides | Guided narrative mode with deterministic data |

## ROI Hypotheses

| Metric | Hypothesis (to validate in a pilot) |
|--------|--------------------------------------|
| **Content Creation Time** | Faster for first drafts; unmeasured |
| **Author Training Time** | Reduced (conversational UI) |
| **Brand Consistency** | Higher (AI enforces guidelines) |
| **Time to Market** | Faster iterations |

Do not quote these as measured results. A before/after author study with real content is the next validation step.

## Target Buyers

1. **AEM Program Managers** - Faster content velocity
2. **Digital Marketing Directors** - Brand consistency at scale
3. **IT/Architecture** - Modern, AI-native approach
4. **Content Operations** - Reduced author burden

## One-Liner Pitch

> "An AI assistant that lives alongside AEM authoring, helping authors create on-brand content in seconds instead of minutes, using an A2UI-style message protocol and a Java/Spring agent."

## Synergy with AEM Core Features

The "a2ui" approach is not a replacement for AEM's core features, but a modernization of the interaction layer that unlocks their full potential. It compliments the powerful AEM backend by providing a more flexible, efficient, and user-friendly interface.

Think of it as decoupling AEM's brain (content, logic, workflow) from its face (the user interface).

| AEM Core Feature | How This Project Compliments It |
|------------------|---------------------------------|
| **Content Modeling** (Content Fragments, Templates) | The UI consumes and interacts with AEM's content structures. The AI assistant generates content that fits these models, and the Page Builder provides a fluid canvas for assembly. AEM provides the content "guardrails"; a2ui provides a better authoring experience within them. |
| **AEM Assets (DAM)** | The modern UI interacts with the DAM via APIs for all asset needs. An asset picker would connect directly to the DAM, and AI-suggested images would be references to centrally-governed DAM assets, ensuring brand consistency and optimization. |
| **AEM Workflows** | The UI acts as a user-friendly "front door" to AEM's powerful workflow engine. A "Submit for Review" button in the UI would trigger a standard AEM review and approval workflow in the backend, with the status reflected back to the author's dashboard. |
| **AEM JCR (Repository)** | All content created in the modern UI is ultimately persisted in the JCR. The application sends structured content (as JSON) to AEM, which then handles the storage. The JCR remains the single source of truth; a2ui is just a more modern client for it. |

## Competitive Advantages
- **Open Message Format**: A2UI-style messages from the backend (client rendering pending)
- **Not a Black Box**: Template fallback when AI unavailable
- **AEM-Native**: Designed for AEM authoring workflow
- **Java/Spring Boot**: 92 tests, checkstyle, Actuator telemetry; not yet production-hardened
- **Flexible LLM Support**: OpenAI, Anthropic, or local Ollama models
- **Privacy Option**: Run entirely on-premise with Ollama
- **Governance-First**: Streaming compliance with human approvals
- **Observable Demos**: Telemetry-backed walkthroughs and replayable flows

## LLM Provider Options

| Provider | Use Case | Privacy |
|----------|----------|---------|
| **OpenAI** | Best quality, cloud | Data sent to OpenAI |
| **Anthropic** | Claude models, cloud | Data sent to Anthropic |
| **Ollama** | Local/on-premise | 100% private, no data leaves network |

## Architecture

```
┌─────────────┐     A2UI JSON      ┌─────────────────────────┐
│   Client    │ ◄────────────────► │     Java Agent          │
│  (Lit Web)  │                    │   (Spring Boot)         │
└─────────────┘                    │                         │
                                   │  ┌─────────────────┐    │
                                   │  │ AemContentAgent │    │
                                   │  │ @Agent          │    │
                                   │  │ @Action         │    │
                                   │  └────────┬────────┘    │
                                   │           │             │
                                   │           ▼             │
                                   │  ┌─────────────────┐    │
                                   │  │  LLM Service    │    │
                                   │  │  - OpenAI       │    │
                                   │  │  - Anthropic    │    │
                                   │  │  - Ollama       │    │
                                   │  └─────────────────┘    │
                                   └─────────────────────────┘
```

## Getting Started

See [README.md](../README.md) for setup instructions.

### Quick LLM Setup

**Option 1: OpenAI (Cloud)**
```bash
export OPENAI_API_KEY=sk-...
export AI_ENABLED=true
export LLM_PROVIDER=openai
```

**Option 2: Anthropic (Cloud)**
```bash
export ANTHROPIC_API_KEY=sk-ant-...
export AI_ENABLED=true
export LLM_PROVIDER=anthropic
```

**Option 3: Ollama (Local/Private)**
```bash
# Install and run Ollama
ollama run llama3.2

# Configure agent
export AI_ENABLED=true
export LLM_PROVIDER=ollama
export OLLAMA_BASE_URL=http://localhost:11434
export OLLAMA_MODEL=llama3.2
```
