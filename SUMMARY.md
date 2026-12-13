# Project Summary & Value Proposition

## Overview

AEM A2UI is an AI-powered content assistant for Adobe Experience Manager (AEM) that demonstrates the power of a "Brand-Aware AI" to generate on-brand content.

## Verified Status (2026-12-13)

- Java agent: `mvn clean test` -> 92 tests, 0 failures.
- AEM SDK: `/aem/health` = CONNECTED; `/dam/search?q=hiking&type=image` returned 22 real WKND assets.
- Streaming: `/stream/advanced` emitted 15 distinct AG-UI event types, DAM count 18, and finished with `RUN_FINISHED`.
- Live LLM: verified locally (`planner=llm`); template fallback also tested.
- Save/read-back: page creation works against local AEM; the previous `Map.of(..., null)` NPE is fixed.
- Not verified: Jev calls, Universal Editor deployment, measured author-time savings.

### ✅ What's Working

| Component | Status | Details |
|-----------|--------|---------|
| Java Agent | Running | Port 10003 |
| AEM SDK Integration | Connected | `http://localhost:4502` (local Author) |
| AI/LLM | Implemented | Direct HTTP (OpenAI/Anthropic/Ollama); template fallback in tests/demo |
| DAM Integration | ✅ | Browse/search assets; advanced stream reports source aem or mock |
| Content API | ✅ | Create/update pages (verified create + read-back) |
| GraphQL | ✅ | Content Fragment queries |
| Webhooks | ✅ | AEM event handlers |
| Brand Config | ✅ | File-based persistence |
| Health/Monitoring | ✅ | Actuator endpoints |
| **AG-UI Protocol v2.0** | ✅ | **17-type event model; advanced stream emits lifecycle/text/tool/state/custom/HITL** |
| **SSE Streaming** | ✅ | **Real-time content generation** |
| **Tool Call Visualization** | ✅ | **Real AEM DAM QueryBuilder when connected** |
| **Multi-step Workflows** | ✅ | **Step tracking with icons** |

### 📁 Project Structure

```
aem-a2ui/
├── agent-java/           # Java backend (Spring Boot)
│   └── src/main/java/
│       ├── controller/   # REST APIs
│       ├── service/      # Business logic
│       │   └── aem/     # AEM integration clients
│       └── model/        # Data models
├── client/              # Frontend (Lit + Spectrum)
├── docs/               # Protocol docs
└── *.md               # README, QUICKSTART, ARCHITECTURE
```

## Value Proposition

### For Developers
- Reference implementation of A2UI/AG-UI protocols
- Pattern for AI + AEM integration
- Universal Editor embedding examples

### For Architects
- Complete integration architecture
- AEM SDK patterns
- Multi-LLM support (OpenAI, Anthropic, Ollama)

### For Business
- Shows what's possible with AI in AEM
- Accelerates custom development
- Demonstrates brand-aware content generation

## Features

### Implemented
- [x] AI content generation (template + LLM)
- [x] Brand alignment scoring
- [x] 20 component types
- [x] Content wizard
- [x] Page builder with drag-drop
- [x] AEM DAM browser
- [x] Content Fragment GraphQL
- [x] AEM webhook handlers
- [x] Real-time SSE streaming
- [x] Collaborative review workflow (in-memory)
- [x] **AG-UI event model (17 types defined; advanced stream emits lifecycle/text/tool/state/custom/HITL)**
- [x] **Multi-step workflow visualization with icons**
- [x] **Tool call events (real AEM DAM search when connected)**
- [x] **State synchronization (STATE_SNAPSHOT)**
- [x] **Custom AEM events (aem.content.ready)**
- [x] Universal Editor extension built locally
- [x] Render the Java suggestion form in the client

### Missing for Production
- [ ] Enterprise auth (Adobe IMS)
- [ ] Database persistence
- [ ] Multi-tenant support
- [ ] Full observability
- [ ] Universal Editor extension deployment
- [ ] Measured author-time savings study

## API Endpoints

### Core
```
POST /tasks              # Generate content
POST /recommend          # Get layout recommendations
```

### SSE Streaming (AG-UI Protocol v2.0)
```
GET  /stream/generate    # Basic streaming (lifecycle + text events)
GET  /stream/advanced    # AG-UI with real AEM DAM search and HITL (emitted subset)
GET  /stream/raw         # Raw LLM token streaming
GET  /stream/health      # Protocol health check
```

### AEM Integration
```
GET  /aem/health         # Health check
GET  /dam/browse         # Browse DAM
POST /aem/content        # Save to AEM
POST /webhooks/aem       # AEM events
```

### Management
```
GET /actuator/health     # Health
GET /actuator/metrics   # Metrics
GET /brands             # Brand configs
```

## Running the Project

### Prerequisites
- Java 21+
- Node.js 18+
- AEM SDK (optional)
- Ollama (optional for AI)

### Quick Start

```bash
# 1. Start Ollama (for AI)
ollama run llama3.2

# 2. Start backend
cd agent-java
AI_ENABLED=true LLM_PROVIDER=ollama AEM_ENABLED=true mvn spring-boot:run

# 3. Start frontend
cd client
npm install && npm run dev
```

Then open http://localhost:5173

## Technical Specs

| Aspect | Value |
|--------|-------|
| Backend | Spring Boot 3.5.0, Java 21 |
| Frontend | Lit 3, Spectrum Web Components |
| Protocols | A2UI v0.8 message emission; **AG-UI v2.0 event model (17 types; subset emitted)** |
| AI Framework | Direct LLM HTTP; Embabel used only for optional Jev review |
| LLM Support | OpenAI, Anthropic, Ollama |
| Streaming | SSE (Server-Sent Events) |
| AEM Integration | DAM, Content, Workflow, GraphQL |

## Documentation

| Document | Purpose |
|----------|---------|
| README.md | Project overview |
| QUICKSTART.md | Getting started guide |
| ARCHITECTURE.md | Technical architecture |
| CONCEPTS.md | AEM-to-A2UI mapping |
| PROTOCOL.md | A2UI/AG-UI specs |
| CLAUDE.md | Developer notes |

## Limitations

- No enterprise SSO (uses basic API key)
- File-based storage (not database)
- Single instance (not distributed)
- No SLA/support

## Next Steps

To make production-ready:
1. Add PostgreSQL persistence
2. Integrate Adobe IMS auth
3. Add Redis caching
4. Create K8s deployment configs
5. Add integration tests
6. Security audit

## License

Apache 2.0
