# Architecture

Status: Phase 0 design. Will be updated as each phase is built.

## 1. The big picture (for beginners)

The app has three main parts that talk to each other in a chain:

```
 ┌──────────────┐  HTTP/JSON   ┌─────────────────┐   JDBC (SQL)   ┌──────────────┐
 │ Browser      │ ───────────▶ │ Spring Boot     │ ─────────────▶ │ PostgreSQL   │
 │ React app    │ ◀─────────── │ Java backend    │ ◀───────────── │ database     │
 │ (what you    │  cookie +    │ (all the rules) │   HikariCP     │ (all data)   │
 │  see)        │  CSRF token  │  :8080          │   pool         │  :5432       │
 └──────────────┘              └───────┬─────────┘                └──────────────┘
   Vite dev :5173                      │ HTTPS (optional)
   proxies /api → :8080                ├──▶ AI provider (Anthropic / OpenAI-compatible)
                                       └──▶ Judge0 code runner
```

- **React** only *shows* things and *asks* the backend. It never decides mastery, XP or plans.
- **Spring Boot** receives requests, checks who you are, runs the business rules, and reads/writes the database.
- **PostgreSQL** stores everything, including login sessions (so you stay logged in after a restart).
- **AI and Judge0** are optional. Only Java talks to them; the browser never sees their keys.

## 2. Runtime view

```
 Browser (React SPA)
   │  session cookie (HttpOnly) + X-XSRF-TOKEN header
   ▼
 Spring Boot
   ├─ Security filter chain ── session lookup (Spring Session JDBC) · CSRF check · role check · 401/403 JSON
   ├─ RequestIdFilter ── X-Request-Id header + SLF4J MDC "traceId"
   ├─ Controllers (/api/**) ── DTO records + Bean Validation ── GlobalExceptionHandler → ProblemDetail
   ├─ Services (business logic, @Transactional)
   │     └─ ApplicationEventPublisher ── domain events (Observer)
   ├─ Repositories (NamedParameterJdbcTemplate, RowMappers, user-scoped queries)
   ├─ AiGateway → AiProvider {Anthropic | OpenAiCompatible | Disabled | Stub(test only)}
   ├─ StorageService → LocalFileStorageService (STORAGE_DIR/{userId}/{uuid})
   ├─ CodeRunner → {Judge0CodeRunner | DisabledCodeRunner}
   └─ @Async ThreadPoolTaskExecutor "jobs" (extraction, lesson generation) + job rows polled by UI
   ▼
 PostgreSQL — app tables · SPRING_SESSION tables · flyway_schema_history
```

## 3. Request lifecycle (example: submitting a practice answer)

1. React calls `POST /api/practice/sessions/{id}/attempts` with the answer; Axios adds `X-XSRF-TOKEN`.
2. Spring Security loads the session from PostgreSQL, checks CSRF, puts the user in the SecurityContext.
3. `PracticeController` validates the DTO (`@Valid`) and calls `PracticeService.submit(currentUserId, …)`.
   The user id always comes from the security context, never from the body.
4. `PracticeService` (in one transaction) loads the session with `findByIdForUser` (404 if not owned), picks a
   `QuestionEvaluator` from `EvaluatorFactory`, grades, saves the `attempts` row, and publishes
   `AttemptGradedEvent`.
5. **Synchronous listener** `MasteryEvidenceListener` (same transaction) updates `concept_mastery`, writes
   `mastery_events`, runs `AdaptationRules`, may publish `ConceptStateChangedEvent`.
6. Transaction commits. **After-commit listeners** award XP (`xp_ledger`, idempotent), update `daily_activity`
   and `streaks`, progress missions, evaluate badges, record `learning_outcome_events`, and check replan triggers.
7. Controller returns the feedback DTO; React shows it and invalidates TanStack Query caches.

## 4. Module responsibilities (package-by-feature under `com.smartstudy`)

| Package | Responsibility | Key types |
|---|---|---|
| `common` | config, exceptions, ProblemDetail, paging, JDBC base classes, time, security, events | `BaseJdbcRepository<T,ID>`, `JsonbSupport`, `SqlBuilder`, `GlobalExceptionHandler`, `UserTimeService`, `CurrentUser` |
| `auth` | register, login, logout, csrf, rate limiting, admin bootstrap | `AuthController`, `AuthService`, `LoginRateLimiter` |
| `user` | profile, preferences, export, delete | `UserService`, `PreferencesRepository`, `DataExportService` |
| `catalog` | institutions, programmes, regulations, search, student-added entries | `CatalogService` |
| `academic` | profiles, curricula (subjects/units/concepts), documents, extraction, calendar, exams, marks, planner, readiness, sharing | `CurriculumMatcher`, `ExtractionService`, `ExamPlanner extends AbstractPlanner`, `ReadinessCalculator` |
| `question` | question bank, PYQ import, concept tagging, patterns | `QuestionRepository` (+`SqlBuilder` filters), `PyqPatternService` |
| `assessment` | practice sessions, attempts, evaluators, hints/solutions, mistake analysis, written answers | `QuestionEvaluator`, `AbstractQuestionEvaluator`, `EvaluatorFactory`, `MistakeAnalyzer`, `WrittenFeedbackService` |
| `studio` | lessons, block model, teaching strategies, lesson generation & cache, hooks, controls | `TeachingStrategy`, `LessonService`, `LessonGenerationService` |
| `learning` | mastery engine, error classifier, state machine, spaced review, adaptation rules, dependency graph, gap diagnosis, knowledge maps | `MasteryEngine`, `ConceptMastery`, `ErrorClassifier`, `MasteryStateMachine` (EnumMap), `AdaptationRules`, `DependencyGraph`, `GapDiagnosisService` |
| `skill` | tracks, goals, placement, skill roadmaps, projects, connections | `SkillRoadmapService`, `PlacementService`, `ProjectService` |
| `roadmap` | shared roadmap/items/plan changes, replan triggers | `RoadmapRepository`, `ReplanTrigger` implementations |
| `resource` | organiser, links, recommendations, feedback | `RecommendationRanker` |
| `companion` | settings, conversations, context builder, tutor policy, SSE | `ContextBuilder`, `TutorService` |
| `ai` | gateway, providers, prompts, structured output, usage & budget | `AiGateway`, `AiProvider`, `PromptBuilder`, `StructuredOutputParser`, `AiBudgetService` |
| `coderunner` | Judge0 / disabled | `CodeRunner`, `CodeExecutionService` |
| `storage` | file storage | `StorageService`, `LocalFileStorageService`, `UploadValidator` |
| `motivation` | XP, streaks, badges, missions, weekly goals, reminders | `XpService`, `StreakService`, `BadgeEvaluator`, `MissionGenerator` |
| `intelligence` | next-activity ranking, lanes, dashboard aggregation | `NextActivityService` (PriorityQueue), `DashboardService` |
| `analytics` | learning-outcome events for the pilot | `OutcomeEventRecorder` |
| `system` | status endpoint, feature flags, coming-later registry, startup summary | `SystemStatusService` |
| `admin` | verification queue, reports, curated resources, AI usage, temp-password reset (if R-05) | `AdminService` |

Inside each feature: `controller/ service/ repository/ model/ dto/ mapper/`.

## 5. Domain events (Observer pattern)

| Event | Published by | Listeners (phase) | Mode |
|---|---|---|---|
| `AttemptGradedEvent` | PracticeService, WrittenAnswerService, CodeExecutionService | MasteryEvidenceListener (sync), XpListener, DailyActivityListener, MissionListener, BadgeListener, OutcomeEventRecorder | sync + after-commit |
| `LessonCheckpointPassedEvent` | LessonProgressService | DailyActivityListener, MissionListener | after-commit |
| `ConceptStateChangedEvent` | MasteryEngine | XpListener (+25/+50), ReplanTriggerListener, BadgeListener, OutcomeEventRecorder | after-commit |
| `RoadmapItemCompletedEvent` | RoadmapService | DailyActivityListener, XpListener, MissionListener | after-commit |
| `ExamChangedEvent` | ExamService | ExamReplanListener | after-commit |
| `GapRemediatedEvent` | GapDiagnosisService | XpListener, BadgeListener, OutcomeEventRecorder | after-commit |
| `MilestoneSubmittedEvent` | ProjectService | MasteryEvidenceListener (application evidence), XpListener | sync + after-commit |

Rule: **anything that changes mastery runs synchronously in the same transaction as the evidence**; everything
motivational or analytical runs after commit and is idempotent.

## 6. Async jobs
- Executor `jobsExecutor`: core 2, max 4, queue 50, rejection → job marked FAILED with `JOB_QUEUE_FULL`.
- Job rows (`extraction_jobs`, `lesson_jobs`) carry status; UI polls `GET …/jobs/{id}` every 2 s with backoff.
- AI HTTP calls may use virtual threads (`Executors.newVirtualThreadPerTaskExecutor()`) since they block on I/O.

## 7. AI layer
See `docs/AI_INTEGRATION.md` (written in Phase 3). Summary: feature services → `PromptBuilder` + `ContextBuilder`
→ `AiGateway` (budget, rate limit, timeout, 1 retry on 429/5xx, usage log, JSON parse + validation + 1 repair)
→ `AiProvider`. With `AI_PROVIDER=none`, `DisabledAiProvider` throws `AiUnavailableException` → ProblemDetail
`AI_NOT_CONFIGURED` → calm UI notice.

## 8. Security architecture
See `docs/SECURITY_PRIVACY.md` (Phase 1/7). Summary: cookie sessions in PostgreSQL; CSRF SPA pattern; BCrypt-12;
rate limiting on login (5 failures / email+IP / 15 min); `STUDENT`/`ADMIN` roles; user-scoped repository methods
(`…ForUser(id, userId)`) so a foreign id returns 404; magic-byte upload validation; CSP and security headers;
markdown rendered without raw HTML; Mermaid strict mode; prompt-injection delimiting.

## 9. Frontend architecture
```
src/app            router (lazy routes), providers, guards
src/design-system  tokens + components (Radix-based)
src/lib/api        axios client (CSRF, error normalisation → ApiError{code,status,detail,fieldErrors})
src/features/*     one folder per feature: pages, components, hooks (useQuery/useMutation), *.module.css
```
State: server state in TanStack Query; UI state (theme, companion open, sidebar) in a small Zustand store.
No business rules — the API returns states, lanes, XP, plan diffs; React renders them.

## 10. Build and deployment
- Dev: `docker compose up -d postgres` → `./mvnw spring-boot:run` → `npm run dev` (Vite proxy `/api` → 8080).
- Prod: `./mvnw -Pprod-bundle package` builds the frontend and embeds it into the jar (`static/`); an SPA
  fallback controller forwards non-API, non-file paths to `index.html`. `docker-compose.full.yml` runs both.
- Profiles: `dev`, `demo` (sample data), `test` (stub AI, Testcontainers), `prod` (secure cookies, no stack
  traces, reduced logging).
