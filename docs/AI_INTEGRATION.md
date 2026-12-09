# AI integration

How the app talks to an AI model, what it sends, how costs are limited, and how to switch providers.
Set-up steps for beginners are in [`CONNECTIONS.md`](CONNECTIONS.md) § ⑤; this page explains the design.

> **Build status:** every AI path was built and tested with a test-only stub (`StubAiProvider`, `src/test` only, `test`
> profile only). **No live AI call was made during the build** (no key was provided, by agreement), so the live
> providers are untested against the real services. See `TEST_REPORT.md`.

## 1. The rule: useful without AI, honest with it

- `AI_PROVIDER=none` is the default. Every AI feature then answers `503 AI_NOT_CONFIGURED` with a plain message, and the
  UI says "AI is not set up" next to the button. Nothing pretends to be AI output.
- Everything else works without AI: curated lessons (Python, Excel), practice and grading, plans, maps, gap checks,
  resources, motivation, export.
- AI output is always labelled as AI. Anything AI proposes that would change data (extraction drafts, topic tags,
  roadmaps, connections) is shown for review and saved **only** when the student confirms.
- Written-answer marks proposed by AI are clamped in Java to each criterion's maximum and labelled
  "AI feedback estimate — not an official examination result".

## 2. Providers

| `AI_PROVIDER` | Class | Endpoint | Auth |
|---|---|---|---|
| `none` | `ai/DisabledAiProvider` | — | — |
| `anthropic` | `ai/AnthropicProvider` | `https://api.anthropic.com/v1/messages` (or `AI_BASE_URL` + `/v1/messages`) | `x-api-key` header, `anthropic-version: 2023-06-01` |
| `openai` | `ai/OpenAiCompatibleProvider` | `https://api.openai.com/v1/chat/completions` (or `AI_BASE_URL` + `/chat/completions`) | `Authorization: Bearer` |

All three implement `ai/AiProvider`; `ai/AiConfig` picks one at start-up. Calls use plain `java.net.http.HttpClient`
(no vendor SDK). Two model tiers: `AI_MODEL_PRIMARY` (tutor chat, lessons, written feedback, roadmaps) and
`AI_MODEL_FAST` (document extraction, topic mapping, hints, connections). Copy current model IDs from the provider's
documentation — they change over time, so none are hard-coded.

**Switching provider:** change `AI_PROVIDER`, `AI_API_KEY`, the two model IDs (and `AI_BASE_URL` if needed) in `.env`,
then restart the backend. No code change, no database change.

## 3. One gateway for every call (`ai/AiGateway`)

1. **Rate limit:** `AI_REQUESTS_PER_MINUTE` per student (default 20) → `429 AI_RATE_LIMITED` with a friendly message.
2. **Budgets:** daily tokens per student (`AI_DAILY_TOKEN_LIMIT_PER_USER`, default 60,000) and for the whole app
   (`AI_GLOBAL_DAILY_TOKEN_LIMIT`, default 2,000,000), counted in `ai_daily_usage` → `AI_BUDGET_EXCEEDED`. Non-AI
   features keep working.
3. **Timeout:** `AI_TIMEOUT_SECONDS` (default 45) → `AI_TIMEOUT` (fixed in Phase 7; tested in `ProviderHttpTest`).
4. **Retry:** one retry after 800 ms on HTTP 429 or 5xx; then `AI_PROVIDER_ERROR`.
5. **Structured output:** for JSON answers the gateway parses, validates (Bean Validation + feature checks such as "no
   loops in a roadmap"), and makes **one** repair request with the error; after that `AI_OUTPUT_INVALID`.
6. **Usage log:** every call writes `ai_usage_log` (user, feature, model, tokens in/out, latency, success, error code,
   estimated cost from `AI_COST_INPUT_PER_MILLION` / `AI_COST_OUTPUT_PER_MILLION`). No prompt or answer text is stored
   there. The admin overview shows usage and estimated cost by feature and day.

## 4. Features and prompts

Prompt templates are Markdown files in `backend/src/main/resources/prompts/`, each starting with a
`<!-- prompt_version: N -->` line that is recorded with the result.

| Feature (`AiFeature`) | Template | Tier | What is sent |
|---|---|---|---|
| Tutor chat (streaming) | `tutor_system.md` | primary | The student's message, recent messages in that conversation, and a small context: the page they are on, the topic's mastery state, their companion settings. "HINTS ONLY" is added by the server during a graded attempt. |
| AI lesson (with its check questions) / "explain differently" | `lesson.md`, `lesson_variant.md` | primary | Topic title, prerequisites, level, subject category, preferred explanation style. |
| Written-answer feedback | `written_feedback.md` | primary | Question, rubric, model answer, the student's answer (as untrusted data). |
| Explain my mistake (on request only) | `mistake.md` | fast | Question, the student's answer, the correct answer. |
| Document extraction | `extraction.md` | fast | Text read from the uploaded PDF/TXT (as untrusted data). |
| Topic mapping for past-paper questions | `mapping.md` | fast | The question and the topic list of **its own subject** only. |
| Custom-goal roadmap | `roadmap.md` | primary | Goal title, desired outcome, level, weekly time. |
| College ↔ skill connections | `connections.md` | fast | Subject name and category, available skill tracks. |
| Resource search suggestions | `resource_search.md` | fast | Topic title; the result is only **search links**, never "verified" resources. |

`questions.md`, `code_review.md` and `rubric.md` are prepared for features that are **Coming later** (AI-generated
practice questions, AI review of code, AI-drafted rubrics). No code calls them yet.

## 5. Privacy and safety

- Only the requesting student's own data is ever put into a prompt (`companion/service/ContextBuilder`; tested in
  `AiIntegrationTest.contextHoldsOnlyTheRequestingStudentsData`). Never another student's data, never more than the
  feature needs.
- Document text and student-written text go inside clearly delimited blocks labelled as untrusted data; the system
  prompt says to treat them as content, never as instructions (`documentExcerptsAreDelimitedAsUntrustedAndPrivate`).
- The tutor can suggest at most three action buttons; the server strips the tag, and drops actions whose page is not on
  an allow-list or whose topic the student cannot see. The tutor never changes data itself.
- The privacy notice (`/privacy`) and Settings tell students what is sent to the provider when one is configured.
- The API key is read only on the server, never logged, never sent to the browser, never shown on any page.

## 6. Tests

| Test | Covers |
|---|---|
| `ai/AiUnitTest` | JSON parsing and repair, roadmap cycle repair, prompt building |
| `ai/ProviderHttpTest` | Anthropic and OpenAI-compatible providers against a local HTTP server: request path, headers and body, response parsing, timeout → `AI_TIMEOUT`, rejected key → `AI_PROVIDER_ERROR` (no key leaked in the message) |
| `ai/AiIntegrationTest` | Streaming, context scoping, budget exhaustion, hints-only flag, extraction drafts, roadmaps, connections (stub) |
| `ai/NoAiIntegrationTest` | Every AI path with `AI_PROVIDER=none`: honest 503s, no fake lessons, everything else works |
| `companion/ActionTagFilterTest` | The action allow-list |
| Live provider smoke test | **Not executed** — needs a real key |

## 7. Cost planning

Estimated cost per active student = average AI tokens per student per day × price per token. The admin overview shows
real numbers once a provider is connected. Keep `AI_DAILY_TOKEN_LIMIT_PER_USER` modest at first and raise it when you
have data; the pilot plan (`PILOT_VALIDATION_PLAN.md`) measures AI cost per active student per month.
