# Jev + Embabel integration specification

Policy: `a2ui-jev-review-1`. Default model: `jev-1.13.0`.
Scope: Java non-streaming task generation and regeneration, advisory review only.

## Intended behavior

After generating each draft, the existing suggestion service invokes
`JevReviewAgent.review(ContentSuggestion)`. This Embabel action produces a typed
`ContentReview` goal using the active brand configuration and existing
`BrandValidationService`. The action can also be invoked independently by Java
callers. It does not use `Ai.withAutoLlm()` for Jev or change `LLM_PROVIDER`.

The active app calls the action directly because its older GOAP generation path
is bypassed. Registration and the direct action flow are covered by application
tests; full GOAP planning is not part of this milestone.

## Configuration and use

| Setting | Default | Meaning |
|---|---|---|
| `JEV_ENABLED` | `false` | Opt in to TypeSafe review of generated drafts |
| `TYPESAFE_API_KEY` | empty | Bearer credential, server-side only |
| `TYPESAFE_MODEL` | `jev-1.13.0` | Pinned model ID; response retains resolved version |

Supply these via the Java process environment or its existing dotenv mechanism,
then run the Java application as usual. Enabling Jev sends selected draft and brand
text to TypeSafe and incurs usage, including for template-generated drafts.
Use synthetic drafts when evaluating. No paid API call is needed for the tests.

`POST /tasks` returns its existing three A2UI messages and suggestion artifacts.
When enabled, each artifact's JSON includes `review`; the first suggestion's A2UI
form includes a review summary, and its data model includes `reviewRoute` and
`reviewSummary`. Disabled mode omits these additions.

Full review fields: `status`, `route`, `reason`, `model`, `signals`, `inputTokens`,
`brandValidation`. Signals include tone, tone confidence/distribution, unsupported
claim probability, review category and category confidence/distribution. Unavailable
or deterministic outcomes have no model signals or token count.

## Requirements and routing

| ID | Requirement |
|---|---|
| JE-01 | Disabled mode makes no TypeSafe request and preserves the previous response shape. |
| JE-02 | Use a distinct typed Embabel action result; generation stays with the existing provider. |
| JE-03 | Preserve deterministic brand errors; skip paid evaluation for already blocked drafts. |
| JE-04 | Project only component type, title, subtitle, description and CTA, plus brand voice/messaging/examples. |
| JE-05 | Return typed Choice, Score and Noul signals; validate their complete response contract. |
| JE-06 | Route uncertainty or provider failure to further review; do not silently accept content. |
| JE-07 | Never treat the result as publish/apply authorization or automatically invoke another LLM. |
| JE-08 | Prevent client or LLM JSON from populating server-generated review metadata. |
| JE-09 | Use existing POST task/regeneration routes; no billed GET operation. |

Policy order:

1. Disabled → `DISABLED / NOT_EVALUATED`, no network and no response additions.
2. Missing context → `UNAVAILABLE / DEEPER_ANALYSIS`.
3. Existing brand errors → `DETERMINISTIC / BLOCKED`, no network.
4. Missing title/description → `DETERMINISTIC / DEEPER_ANALYSIS`, no network.
5. Provider failure, invalid response or interruption → `UNAVAILABLE / DEEPER_ANALYSIS`.
6. Tone or category confidence below 0.8 → `ASSESSED / DEEPER_ANALYSIS`.
7. Confident legal category → `ASSESSED / SPECIALIST_REVIEW`.
8. Brand warnings → `ASSESSED / DEEPER_ANALYSIS`.
9. Tone below 1.5 (0–2), unsupported-claim probability above 0.2 or editorial category
   → `ASSESSED / DEEPER_ANALYSIS`.
10. Otherwise → `ASSESSED / STANDARD_REVIEW`.

Thresholds are illustrative and require independent calibration. A review summary
describes the generated draft, not subsequent user edits. The UI offers advice;
existing apply-time server validation still decides whether a write can proceed.

## Provider contract

`POST https://api.typesafe.ai/v1/systemone` with `model`, structured `state` and
three `questions`: `tone` (Score), `unsupported_claim` (Noul), `review_category`
(Choice: standard/editorial/legal). No new SDK is required.

The adapter verifies model ID, integral nonnegative input-token usage, answer
types, finite probabilities/confidences in 0–1, exact distribution keys, sum within
0.001, chosen maximum-probability option and weighted tone score within 0.01.
Missing or malformed values are failures. Noul has no separate confidence field.

Calls have a 20-second timeout, no redirect following and no automatic retry. Each
draft makes at most one call; the existing suggestion count limits a task to up to
three variations. Keys and provider response bodies are not included in errors.
The integration adds no cache, background scheduler, database or AEM bundle.

## Verification and limits

From `agent-java`:

```sh
mvn clean test
```

`JevDecisionServiceTest` covers disabled mode, deterministic errors, context,
thresholds, specialist routing, outages, interruption, request projection and
read-only review metadata. `JevClientTest` checks the real HTTP wire contract against
a loopback server, failure statuses, malformed responses and timeouts.
`JevReviewFlowTest` verifies the active service returns the artifact and summary and
preserves the disabled shape. Existing controller tests exercise Spring startup
and `/tasks` without a TypeSafe key.

Live provider quality and latency are not verified by local stubs. No production
accuracy or cost advantage is claimed. SSE streaming, demos, bulk generation,
publish enforcement and a reusable upstream Embabel module are outside this scope.
The separate cost-optimization lab remains the place for comparative evaluation.

Sources: [TypeSafe API](https://docs.typesafe.ai/api),
[confidence](https://docs.typesafe.ai/confidence),
[model versions](https://docs.typesafe.ai/models), and
[Embabel action/domain contracts](https://hub.embabel.com/reference/annotations).
