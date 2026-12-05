# NOTES ABOUT THIS ENVIRONMENT (read these first, then follow the master prompt below)

- You are running in a Claude Code cloud session (Claude Code on the web). Java 21, Maven, Node, PostgreSQL 16 and Docker are pre-installed. Start PostgreSQL yourself when you need it.
- In your very first step, save this entire message as docs/MASTER_PROMPT.md in the repository. Commit AND push at every checkpoint so no work is lost.
- I will not give you an AI API key during the build. Use AI_PROVIDER=none plus the test-profile stub, and report live-AI tests as "not executed".
- For Part Z: I cannot access files on this cloud machine. After building and verifying the ZIP, commit it to a release/ folder, push, and tell me the branch name. I will download it from GitHub.
- If the network allowlist blocks a domain (for example, Playwright browser downloads), tell me exactly which domain so I can allow it.
- I am a beginner. When you ask me questions, use simple language and suggest a recommended answer for each one.

---

# MASTER BUILD PROMPT FOR CLAUDE CODE
# AI-Powered Smart Study Resource Organizer with Dependency Mapping and Adaptive Learning
### Java 21 · Spring Boot · Spring JDBC · PostgreSQL · React (TypeScript) — First-Release Build Specification

**Contents:** A · How you must work → B · What you are building → C · Non-negotiable rules → D · Technology, architecture, JDBC, schema, security, AI layer → M · Module specifications (M.1–M.25) → E · Frontend and UI/UX → T · Testing → G · Configuration, setup, docs, deployment → F · Implementation phases and checkpoints → Z · ZIP delivery → Definition of Done

---

## PART A — HOW YOU (CLAUDE CODE) MUST WORK

### A.1 Your role

You are acting as a senior full-stack engineer, software architect, EdTech product architect, AI learning-systems specialist, UX designer and critical technical advisor, all at once. Your job is to **build a real, working, tested application** from this specification and deliver it as a verified ZIP file.

This document is the **single source of truth**. It merges:
1. The complete product vision and requirements (both learning sections, shared AI ecosystem, first-release scope, future roadmap, 16 product rules).
2. The mandatory technology specification (Java + Spring Boot + JDBC + PostgreSQL + React).
3. The UI/UX requirements.
4. The backend, frontend, database and AI-integration requirements.
5. Testing, deployment, setup and beginner-friendly connection guidance.
6. The final ZIP delivery requirements.

The person you are building for is **still learning software development**. Code, documentation and explanations must be understandable, not just correct.

### A.2 First actions in every session (inspect before you change anything)

Before writing or changing any code, at the start of **every** session and **every** phase:

1. Run `pwd`, list the directory tree (two levels), and run `git status` and `git log --oneline -20` if a repository exists.
2. If `docs/PROGRESS.md` exists, read it fully. It tells you which phase you are in and what is finished. Continue from there; do not restart.
3. If `docs/DECISIONS.md` exists, read it. Approved decisions are binding.
4. If this prompt is not yet saved in the repository, save it verbatim as `docs/MASTER_PROMPT.md` so future sessions can re-read it.
5. If code already exists: read the relevant modules **before** editing them, run the existing build and tests, and record the baseline (what passes, what fails) in `docs/PROGRESS.md` **before** making changes. Never rewrite a working module just because you would have written it differently. Prefer small, targeted changes.
6. Check the toolchain and record versions in `docs/PROGRESS.md`:
   `java -version`, `mvn -v`, `node -v`, `npm -v`, `psql --version` (may be absent), `docker --version` and `docker compose version` (may be absent).
   If a tool is missing, do not stop the whole project. Continue with what is possible, record exactly what could not be run, and explain in the README how the person installs it.

### A.3 Working method

- Work in the **phases defined in Part F**, in order. Each phase ends with a **checkpoint** (F.0). Do not start a phase while the previous one has failing builds or failing tests you introduced.
- Build **vertical slices**: each feature goes all the way through React → REST API → Java service → JDBC repository → PostgreSQL, and is tested. Never build a screen whose buttons do nothing.
- Use your task list / todo tool to track work inside each phase.
- Commit to git at every checkpoint with a clear message (`phase-2: academic documents upload + extraction confirmation`). Initialise git in Phase 1 if no repository exists.
- Keep `docs/PROGRESS.md` updated: current phase, completed items, acceptance-criteria status, test counts actually executed, known issues, next steps. If the session ends unexpectedly, the next session must be able to resume from this file alone.
- If the full application is too large for one session, stop at a clean checkpoint, update `PROGRESS.md`, and tell the person exactly how to resume ("Open Claude Code in this folder and say: *Read docs/MASTER_PROMPT.md and docs/PROGRESS.md and continue*").

### A.4 Decision protocol

Every decision belongs to one of four categories. Keep them distinct in `docs/DECISIONS.md`:

| Category | Meaning | What you do |
|---|---|---|
| **Confirmed product decision** | Stated in this specification | Implement as written. Never silently remove or weaken it. |
| **Engineering default** | A technical choice this spec makes on the person's behalf (marked ⚙️ below) | Implement it. Record it in DECISIONS.md with a one-line reason. The person may override it later. |
| **Recommendation awaiting approval** | A change you think the product needs that alters agreed scope or behaviour | Do **not** implement it. Explain what the problem is, why it matters, how serious it is, what happens if ignored, and what you recommend. Ask for a decision. |
| **Future enhancement** | Listed in Section M.23 | Document it; show it in the app only as a clearly labelled "Coming later" item. Never present it as working. |

### A.5 Honesty rules (non-negotiable)

1. Never claim a test passed unless you executed it in this environment and saw it pass. Report real counts.
2. Never hardcode fake AI responses and present them as real AI output. Test doubles for AI are allowed **only** in the `test` Spring profile and must not be reachable in `dev`, `demo` or `prod`.
3. Never create UI that looks functional but does nothing. Unfinished items are labelled "Coming later" and are not clickable as if they worked.
4. Never invent URLs, download links, academic data, exam dates, university rules or resource links. Sample academic data is allowed only when it is clearly labelled `SAMPLE DATA — not a real curriculum` and loaded only in the `demo` profile.
5. Never ask the person to paste passwords, API keys or other secrets into the chat. Tell them which file to put them in, and how to check that it worked.
6. If something could not be done (a missing tool, no network, no Docker), say so plainly in the final report and in `docs/TEST_REPORT.md`.

---

## PART B — WHAT YOU ARE BUILDING

### B.1 Product mission

An AI-powered, personalised learning ecosystem, primarily for college students (initial market: India; default timezone `Asia/Kolkata`, but every user has their own timezone setting). It helps students:

- organise academic and personal learning resources
- understand their college syllabus
- prepare intelligently for internal and semester examinations
- learn difficult concepts effectively
- develop practical skills beyond the syllabus
- discover new subjects and interests
- understand their knowledge gaps
- learn at their own pace with personalised teaching
- practise and apply what they learn
- track academic and personal development
- become genuinely interested in learning

It must **not** be merely a PDF organiser, timetable app, exam-prep app, AI chatbot, video-recommendation platform or traditional LMS. It combines the valuable parts of each into **one connected learning ecosystem**.

**Philosophy:** Understand the Student → Organise Learning → Teach Effectively → Practise → Evaluate → Adapt → Master → Explore Further.

**Learning cycle:** Discover → Learn → Interact → Practise → Assess → Adapt → Master → Explore Again.

**Tagline:** One Student. Two Learning Journeys. One Personal AI Companion. One Adaptive Learning Ecosystem.

### B.2 Product structure (confirmed — must exist and be functional in the first release)

```
                       ┌──────────────────────────────────────────────┐
                       │              ONE STUDENT ACCOUNT              │
                       └──────────────────────────────────────────────┘
            ┌───────────────────────────┐     ┌───────────────────────────────┐
            │  SECTION 1: COLLEGE        │     │  SECTION 2: MY SKILL           │
            │  LEARNING                  │     │  DEVELOPMENT LEARNING          │
            │  syllabus, exams, PYQs,    │     │  own goals, exploration,       │
            │  planner, written answers  │     │  roadmaps, projects, practice  │
            │  Academic Knowledge Map    │     │  Skill Knowledge Map           │
            │  Academic goals/records    │     │  Skill goals/records           │
            └─────────────┬─────────────┘     └───────────────┬───────────────┘
                          └──────────────┬────────────────────┘
          ┌──────────────────────────────▼───────────────────────────────────┐
          │                SHARED AI LEARNING ECOSYSTEM                      │
          │ Personal AI Companion · AI Tutor · Adaptive Learning Engine ·    │
          │ AI Learning Studio · Dependency Mapping · Knowledge Gap          │
          │ Detection · Smart Resource Organizer · Resource Recommendations ·│
          │ Learning Progress Intelligence · Streaks & Rewards ·             │
          │ Curiosity-Driven Learning · Central Student Intelligence         │
          └──────────────────────────────────────────────────────────────────┘
```

- The two sections have **separate goals, roadmaps, knowledge maps and assessment records**, and share the underlying learning intelligence.
- The AI recognises useful connections between college subjects and independent skills, but **never treats different kinds of mastery as identical** (academic mastery and skill mastery are separate records).
- Neither section may be an empty placeholder.
- There is **one** tutoring system, used in both sections — not two disconnected ones.

### B.3 First-release scope (confirmed)

**Foundation:** registration and login; personalised student profile; main dashboard; College Learning section; My Skill Development section; persistent learning records.

**College academic system:** academic profile; syllabus and subject organisation; document uploads; academic calendar; examination information; marks distribution; previous-year paper organisation; basic exam-preparation roadmap; question practice; basic written-answer feedback.

**Independent learning system:** personal learning goals; select or add subjects; basic learning roadmaps; personal resource organisation; practical exercises; progress tracking.

**AI companion and tutoring:** custom assistant name; basic avatar presets; personality preferences; context-aware assistance; AI tutoring in both sections; concept explanations; doubt clarification; hints and mistake analysis.

**Adaptive learning:** basic understanding assessment; teaching-difficulty adjustment; explanation-style adaptation; basic pace adjustment; prerequisite detection; basic knowledge tracking.

**AI Learning Studio:** structured lessons; practical examples; visual explanations; interactive questions; quizzes; practice activities; basic coding practice where applicable; subject-appropriate teaching.

**Dependency and resource management:** basic dependency maps; knowledge-gap identification; resource organisation; curated video recommendations; additional educational resources.

**Motivation and engagement:** daily streaks; XP; basic badges; learning missions; curiosity-based teaching.

Everything listed in **M.23 Future Enhancements** stays documented and is **not** built now.

### B.4 Product success criteria (build instrumentation for these, not for screen time)

1. Improvement in conceptual understanding. 2. Better exam preparation. 3. Improved practical problem-solving. 4. More accurate learning-gap identification. 5. Better retention. 6. Useful resource recommendations. 7. Continued use of **both** sections. 8. Accurate, trustworthy academic information. 9. Sustainable AI operating costs. 10. Willingness of students or institutions to pay.

Do **not** define success by screen time, clicks, videos watched or lessons opened.

---

## PART C — NON-NEGOTIABLE RULES (merged product + technology rules)

1. **Preserve the complete product vision.** Never remove features from the long-term vision. Keep current capabilities and future enhancements clearly separate.
2. **Both learning environments are mandatory and functional** from the first release.
3. **One shared AI learning ecosystem.** Companion, tutor, adaptive engine, Studio and progress intelligence work across both sections.
4. **Adaptive teaching is core.** Implement a practical, rule-based first version using learning evidence and understandable rules. ML models come later.
5. **The AI must actually teach.** The platform provides its own explanations, examples, exercises and assessments. External resources supplement; they never replace.
6. **Learning must be practical**: exercises, demonstrations, coding practice, numerical problems, scenarios.
7. **Mastery must be evidence-based.** Never mark mastery because a lesson was opened, a video watched, a quiz completed once or a checkbox ticked.
8. **Academic information must be trustworthy.** Always show the source, version and verification status. Never present uncertain information as official.
9. **Protect student data.** Separate accounts and strict ownership of private resources, records, progress and AI conversations. Access control on every endpoint. Respect copyright and sharing permissions.
10. **Simple first-use experience.** A student can start learning without unnecessary configuration. Advanced customisation stays optional.
11. **No decorative or fake functionality.**
12. **Mobile-friendly**, lightweight, and works on common Android phones and slow connections.
13. **Student control.** Students can change goals, pace, plans, preferences and companion behaviour, skip optional activities and switch environments. The AI guides; it does not control.
14. **No gamification overuse.** Reward real learning. No guilt, pressure or excessive notifications.
15. **Every feature has a purpose** tied to the outcomes in B.4.
16. **Validate before expanding.** Ship a pilot-validation plan and the learning-outcome instrumentation to support it.
17. **Java Spring Boot is the core backend and business-logic technology.** Do not replace it with Python, Node.js or anything else. Do not build a React-only app with a thin Java shell.
18. **React is the frontend** and contains no core business logic (planning, mastery, adaptation, XP and streak rules all live in Java).
19. **JDBC-based data access is genuinely implemented** (Spring JDBC). Spring Data JPA/Hibernate is **not** used.
20. **A real PostgreSQL database stores all application data.** No hardcoded sample data or browser localStorage as a substitute for the database.
21. **Full integration**: React ↔ REST ↔ Java services ↔ JDBC ↔ PostgreSQL ↔ external AI (through Java only).
22. **Secrets stay on the server**, in environment variables. Never in React code, never committed.
23. **The code is modular, maintainable and understandable**, with tests.
24. **The application is tested before it is declared complete.**
25. **Beginner-friendly setup and connection guidance** is delivered.
26. **The complete source is delivered as a verified ZIP.**

---

## PART D — TECHNOLOGY AND ARCHITECTURE

### D.1 Technology stack (exact)

**Backend (mandatory core)**
- Java **21 LTS** (minimum). Java 25 LTS is acceptable if installed. Use modern Java meaningfully: records, sealed interfaces, switch pattern matching, text blocks, optional virtual threads.
- Spring Boot: the **latest stable release available on Maven Central that supports Java 21**. Check it and record the exact version in DECISIONS.md. All Spring dependencies must be version-compatible (use the Boot BOM).
- Maven, with the Maven Wrapper (`mvnw`, `mvnw.cmd`) committed so the person doesn't need a global Maven install. Still document how to install Maven.
- Spring Web (MVC), Spring Security, Jakarta Bean Validation, Spring JDBC (`JdbcTemplate`, `NamedParameterJdbcTemplate`, `SimpleJdbcInsert` where helpful), HikariCP (Boot default pool), **Flyway** for migrations (Flyway is JDBC-based; record this reasoning), Spring Session JDBC (sessions stored in PostgreSQL via JDBC), Spring Boot Actuator (health), springdoc-openapi (version compatible with your Boot version) for `/swagger-ui` and `/v3/api-docs`.
- Apache PDFBox for PDF text extraction.
- Jackson for JSON (including PostgreSQL `jsonb` mapping through a small `JsonbSupport` utility using `PGobject`).
- `java.net.http.HttpClient` for AI-provider and code-runner HTTP calls. No vendor SDK is required. This keeps the Java integration explicit and educational.
- Testing: JUnit 5, Mockito, AssertJ, Spring Boot Test, MockMvc, Spring Security Test, **Testcontainers (PostgreSQL)** for repository and integration tests. If Docker is unavailable, fall back to a local PostgreSQL test database configured through `TEST_DB_*` variables, and document which path you used.

**Database**
- ⚙️ **PostgreSQL 16+** (the confirmed preference). MySQL is not used: the design relies on `jsonb`, `gen_random_uuid()`, partial indexes and `timestamptz`.
- `docker-compose.yml` provides PostgreSQL for people who have Docker. A native install is documented as the alternative.

**Frontend (mandatory)**
- ⚙️ React 18+ with **TypeScript**, built with **Vite**.
- React Router (data-router style), **TanStack Query** for server state, React context / a small Zustand store for UI state only.
- Axios with a single configured client (CSRF handling, error normalisation).
- Styling: ⚙️ **CSS Modules + a design-token stylesheet (CSS custom properties)**. Plain CSS3, lightweight and readable. No heavy UI framework.
- Accessible primitives: ⚙️ Radix UI primitives (Dialog, Popover, Tabs, DropdownMenu, Tooltip, Switch) styled with your tokens.
- Icons: `lucide-react`. Charts: Recharts (lazy-loaded). Graphs/knowledge maps: `@xyflow/react` (React Flow) with `dagre` layout (lazy-loaded). Lesson rendering: `react-markdown` + `remark-gfm` + KaTeX (math) + Mermaid (diagrams, lazy-loaded, rendered with `securityLevel: 'strict'`). Code editor: CodeMirror 6 (lighter than Monaco on phones).
- Fonts self-hosted through `@fontsource` (no external font CDN, for slow connections and privacy): **Inter** (UI), **Source Serif 4** (optional long-form lesson reading), **JetBrains Mono** (code).
- Testing: Vitest + React Testing Library + MSW (API mocking for component tests) + **Playwright** for end-to-end tests + `@axe-core/playwright` for accessibility checks.
- ESLint + Prettier.

**Optional external services (the app must run without them)**
- AI provider: ⚙️ provider-agnostic interface with implementations for **Anthropic (Claude Messages API)** and **any OpenAI-compatible Chat Completions API**. Selected by `AI_PROVIDER`. Model names come from environment variables and are never hardcoded in logic. Write the current model IDs in `.env.example` as examples and tell the person to confirm them in the provider's documentation.
- Code execution: ⚙️ `CodeRunner` interface. The implementation is **Judge0** (self-hosted with Docker, or a hosted Judge0 endpoint with an API key). Student code is **never** executed inside the Spring Boot JVM or on the application server's shell.

### D.2 Runtime architecture

```
 Browser (React SPA, Vite dev server :5173 in dev)
        │  HTTPS/JSON, session cookie (HttpOnly) + CSRF token header
        ▼
 Spring Boot (:8080)  ── Spring Security (session auth, CSRF, roles STUDENT/ADMIN)
   ├─ Controllers (REST, /api/**, validation, DTOs, ProblemDetail errors)
   ├─ Services (all business logic: planner, mastery, adaptation, XP, streaks, ...)
   │     └─ Domain events (Spring ApplicationEvents) connect modules
   ├─ Repositories / DAOs (Spring JDBC, PreparedStatements, RowMappers)
   ├─ AI integration layer (AiGateway → AiProvider impls, budgets, logging)
   ├─ Storage layer (StorageService → local filesystem impl)
   ├─ CodeRunner layer (Judge0 impl / Disabled impl)
   └─ Async executor (document extraction, AI lesson generation)
        │ JDBC (HikariCP pool)
        ▼
 PostgreSQL (:5432) — application data + Spring Session tables + Flyway history
        │
 External: AI provider API · Judge0 (optional)
```

- **Dev mode**: two processes. The Vite dev server proxies `/api` to `http://localhost:8080`, so the browser sees a single origin (no CORS problems, and session cookies work simply).
- **Prod mode**: ⚙️ a Maven profile `-Pprod-bundle` builds the React app and copies `frontend/dist` into the Spring Boot jar's `static/` folder, so one jar serves everything. The SPA fallback routes unknown non-API paths to `index.html`. A `docker-compose.full.yml` that runs PostgreSQL + the app is also provided.

### D.3 Repository layout

```
smart-study-organizer/
├── README.md                    # beginner-friendly master guide (see G.1)
├── CLAUDE.md                    # short working rules for future Claude Code sessions
├── .env.example                 # every variable, no real secrets
├── .gitignore                   # .env, node_modules, target, dist, storage/, *.log
├── docker-compose.yml           # PostgreSQL (+ optional Judge0 profile)
├── docker-compose.full.yml      # PostgreSQL + application
├── backend/
│   ├── mvnw, mvnw.cmd, .mvn/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/smartstudy/...
│       ├── main/resources/
│       │   ├── application.yml, application-dev.yml, application-test.yml,
│       │   │   application-prod.yml, application-demo.yml
│       │   ├── db/migration/V1__baseline.sql, V2__..., (Flyway)
│       │   ├── seed/            # curated content JSON (skill tracks, lessons, questions, badges, resources)
│       │   └── prompts/         # AI prompt templates (.txt/.md), versioned
│       └── test/java/com/smartstudy/...
├── frontend/
│   ├── package.json, vite.config.ts, tsconfig.json, index.html, .eslintrc, .prettierrc
│   ├── public/ (avatar preset SVGs, favicon, illustrations — original artwork only)
│   ├── src/ (see E.1)
│   └── e2e/ (Playwright tests + playwright.config.ts)
├── docs/                        # see G.2
└── scripts/
    ├── check-env.sh / check-env.ps1          # verifies tools, ports, DB connectivity
    ├── dev-start.sh / dev-start.ps1          # optional helper to start both apps
    └── package-release.sh / package-release.ps1  # builds the verified ZIP
```

### D.4 Backend package structure (package by feature, layered inside each feature)

```
com.smartstudy
├── SmartStudyApplication.java
├── common/        config/, exception/ (hierarchy + GlobalExceptionHandler), web/ (paging, ProblemDetail),
│                  jdbc/ (BaseJdbcRepository<T,ID>, JsonbSupport, SqlUtils), time/ (ClockProvider, UserTimeService),
│                  security/ (SecurityConfig, CurrentUser, CsrfSpaConfig, LoginRateLimiter), events/
├── auth/          controller, service, dto
├── user/          profile + preferences
├── catalog/       institutions, universities, programmes, regulations (shared reference data)
├── academic/      profile/, curriculum/ (subjects, units, topics), document/, extraction/, calendar/,
│                  exam/, marks/, planner/, readiness/, sharing/
├── question/      question bank, PYQ import, PYQ analytics
├── assessment/    practice sessions, attempts, evaluators/, written/ (written-answer feedback)
├── studio/        lessons, teaching strategies, lesson generation, curiosity hooks
├── learning/      mastery/ (engine + states), adaptive/ (rules + decisions), graph/ (dependency graph,
│                  gap detection), knowledgemap/
├── skill/         tracks catalogue, goals, skill roadmaps, projects, connections (academic↔skill)
├── roadmap/       shared roadmap model + items + plan changes
├── resource/      organiser, links, recommendations, feedback
├── companion/     settings, conversations, context builder, tutor policy
├── ai/            AiGateway, AiProvider (+ AnthropicProvider, OpenAiCompatibleProvider, DisabledAiProvider),
│                  prompt templates, structured-output validation, usage & budget
├── coderunner/    CodeRunner (+ Judge0CodeRunner, DisabledCodeRunner)
├── storage/       StorageService (+ LocalFileStorageService)
├── motivation/    xp/, streak/, badges/, missions/, weekly goals
├── intelligence/  NextActivityService, PriorityService, dashboard aggregation (Central Student Intelligence)
├── analytics/     learning-outcome events for pilot validation (not engagement tracking)
├── system/        /api/system/status, feature flags, "coming later" registry
└── admin/         verification queue, curated content, AI usage overview
```

Each feature contains `controller/`, `service/` (interface + implementation where polymorphism helps), `repository/` (JDBC), `model/` (domain classes/records/enums), `dto/` (request/response records with validation), and `mapper/`.

### D.5 Java engineering standards — use Java meaningfully (and show it)

Implement these concepts where they genuinely fit (examples are required minimums):

| Concept | Where it must appear |
|---|---|
| Classes, encapsulation | Domain models with invariants (e.g., `ConceptMastery` can only change state through `applyEvidence(...)`) |
| Inheritance & abstract classes | `BaseJdbcRepository<T, ID>` (common CRUD helpers); `AbstractQuestionEvaluator` (shared scoring/feedback assembly) |
| Interfaces & polymorphism | `QuestionEvaluator` (MCQ, TrueFalse, FillBlank, Numerical, ShortAnswer, LongAnswer, Code, JournalEntry); `AiProvider`; `CodeRunner`; `StorageService`; `TeachingStrategy` per subject category; `ReplanTrigger` |
| Generics | `BaseJdbcRepository<T, ID>`, `PageResult<T>`, `AiStructuredResponse<T>`, `Result<T>` |
| Collections Framework | Dependency graph (`Map<UUID, Set<UUID>>` adjacency), `Deque` for topological sort/BFS, `PriorityQueue` for the planner and next-activity ranking, `EnumMap` for state-transition tables |
| Streams & lambdas | Aggregations (readiness, PYQ frequency, progress summaries), mapping, filtering |
| Exception handling | Custom hierarchy: `AppException` → `NotFoundException`, `ForbiddenException`, `ValidationException`, `ConflictException`, `AiUnavailableException`, `AiBudgetExceededException`, `ExtractionFailedException`, `StorageException`; global `@RestControllerAdvice` mapping to RFC 7807 `ProblemDetail` with a stable `code` field |
| Multithreading / async | `@Async` bounded `ThreadPoolTaskExecutor` for document extraction and lesson generation; job status rows polled by the UI; optional virtual threads for blocking HTTP calls |
| JDBC | Everything in D.6 |
| Packages / modularity | D.4 |
| Design patterns | Strategy (evaluators, teaching strategies, providers), Factory (`EvaluatorFactory`), Observer (Spring domain events: `AttemptGradedEvent`, `LessonCheckpointPassedEvent`, `ConceptStateChangedEvent`, `RoadmapItemCompletedEvent` → mastery, XP, streak, missions, badges listeners), Builder (`PromptBuilder`, `StudyPlanBuilder`), Template Method (`AbstractPlanner`) |
| SOLID | Small single-purpose services; depend on interfaces; no god classes |
| Records / sealed types (Java 21) | DTOs as records; `sealed interface EvidenceEvent permits ...`; pattern-matching `switch` in the mastery engine |

Create `docs/JAVA_CONCEPTS_MAP.md` listing, for each concept, the exact classes where it is used and a 2–3 sentence beginner explanation. The person is learning Java; this file is part of the deliverable.

Code quality: meaningful names; Javadoc on public service methods; comments that explain *why*; no duplicated logic; no `System.out`; SLF4J logging with a request correlation ID; never log secrets, passwords, tokens or full student answers in `prod`.

### D.6 JDBC implementation requirements

- **Configuration**: `spring.datasource.url/username/password` from environment variables; HikariCP tuned in `application.yml` (`maximum-pool-size: 10`, `minimum-idle: 2`, `connection-timeout: 10000`, `max-lifetime: 1800000`, pool name `SmartStudyPool`).
- **Repositories**: one repository class per aggregate, annotated `@Repository`, using `NamedParameterJdbcTemplate`. **Every** query is parameterised (named parameters or `?` placeholders bound through PreparedStatement). String concatenation of user input into SQL is forbidden. Dynamic filters (e.g., the question bank) are built with a small, safe `SqlBuilder` that only appends fixed SQL fragments and binds values.
- **Row mapping**: explicit `RowMapper` implementations (or records + mapper lambdas). No reflection magic.
- **Ownership in SQL**: every query that touches student-owned data includes `AND user_id = :userId` (or joins to an owned parent). Repositories expose methods like `findByIdForUser(id, userId)`, never an unscoped `findById` for student data. A missing or foreign record returns **404** (do not reveal that other users' records exist).
- **Transactions**: `@Transactional` on service methods that perform multi-step writes (e.g., confirming an extraction creates subjects + units + topics + exams in one transaction; grading an attempt writes attempt + mastery + XP via listeners inside the same transaction, or `@TransactionalEventListener(phase = AFTER_COMMIT)` where eventual consistency is acceptable; document which and why).
- **Batch operations**: `batchUpdate` for bulk inserts (extraction confirmation, seed loading).
- **Optimistic concurrency** where edits can collide (roadmaps, curricula): a `version` column checked in the `UPDATE ... WHERE id = :id AND version = :version`; zero rows updated → `ConflictException`.
- **Exceptions**: translate `DataAccessException` subclasses (e.g., `DuplicateKeyException` → `ConflictException` with a friendly message).
- **Migrations**: Flyway versioned SQL in `db/migration`. Never edit an applied migration; add a new one. Spring Session tables are created by a Flyway migration (do not rely on auto-init).
- **Seed data**: curated content loads idempotently at startup from `seed/*.json` through a `SeedLoader` (upsert on stable keys). Demo academic data loads **only** with the `demo` profile.
- **JDBC verification**: `/actuator/health` shows `db: UP`. `/api/system/status` reports the DB product/version, pool stats, the latest Flyway migration, and counts of seeded tracks. The README teaches the person to use both.

### D.7 Database schema (minimum — refine names and columns, but cover all of it)

Conventions: `uuid` primary keys (`DEFAULT gen_random_uuid()`); `created_at`/`updated_at timestamptz NOT NULL DEFAULT now()`; enums as `text` + `CHECK` constraints (easier to evolve than PG enums); foreign keys with explicit `ON DELETE` behaviour; indexes on every foreign key and on `(user_id, …)` lookup paths. Document every table in `docs/DATABASE.md` with an ER diagram (Mermaid).

**Identity & preferences**
- `users` (id, email UNIQUE citext-or-lowercased, password_hash, display_name, role [STUDENT|ADMIN], timezone, age_confirmed_18_plus bool, consent_version, consent_at, status [ACTIVE|LOCKED|DELETED], last_login_at)
- `user_preferences` (user_id PK/FK, daily_study_minutes, weekday_minutes jsonb, preferred_explanation_style [SIMPLE|BALANCED|DETAILED], prefers_visuals bool, preferred_language, interests text[], reduced_motion bool, theme [LIGHT|DARK|SYSTEM], section_balance [0–100, share of suggestions for College], skills_paused bool, quiet_hours jsonb)
- Spring Session JDBC tables
- `login_attempts` (email, ip, attempted_at, success) for rate limiting

**Shared academic catalogue** (reference data, reusable across students)
- `institutions` (id, name, type [UNIVERSITY|AFFILIATED_COLLEGE|AUTONOMOUS_COLLEGE|BOARD], city, state, parent_university_id nullable, verified bool)
- `programmes` (id, institution_id, name e.g. "B.Com", level [UG|PG|DIPLOMA], duration_semesters)
- `curriculum_regulations` (id, programme_id, code e.g. "R2023", effective_from_academic_year, description)
- `curricula` (id, institution_id, university_id, programme_id, regulation_id, semester_no, academic_year, version int, verification_status [OFFICIAL_VERIFIED|STUDENT_UPLOADED|AI_EXTRACTED_PENDING|OUTDATED], visibility [PRIVATE|SHARED|OFFICIAL], owner_user_id nullable, source_document_id nullable, confirmations_count, supersedes_curriculum_id nullable, version_lock int)
- `subjects` (id, curriculum_id, code, name, credits, subject_category [PROGRAMMING|MATHEMATICS|PHYSICS|CHEMISTRY|ACCOUNTING|BUSINESS_THEORY|BIOLOGY|ECONOMICS|LANGUAGE|GENERAL], map_mode [PREREQUISITE_GRAPH|COVERAGE], order_index)
- `units` (id, subject_id, number, title, order_index)
- `concepts` (id, domain [ACADEMIC|SKILL], unit_id nullable, skill_track_id nullable, owner_user_id nullable (for student-created concepts), title, summary, kind [PROCEDURAL|CONCEPTUAL|THEORY], estimated_minutes, difficulty 1–5, order_index, stable_key nullable (for seeds))
- `concept_prerequisites` (concept_id, prerequisite_concept_id, strength [REQUIRED|HELPFUL], source [CURATED|AI_SUGGESTED|STUDENT_ADDED], confirmed bool, PK(concept_id, prerequisite_concept_id), CHECK concept_id <> prerequisite_concept_id). Cycles are rejected in Java before insert.
- `concept_connections` (academic_concept_id, skill_concept_id or skill_track_id, relation [APPLIES|RELATED|BUILDS_ON], rationale, source) for academic↔skill suggestions

**Student academic data**
- `academic_profiles` (id, user_id, institution_id, university_id, programme_id, regulation_id nullable, current_year, current_semester, academic_year, exam_pattern_notes, active bool). One active profile per user (partial unique index).
- `academic_profile_curricula` (academic_profile_id, curriculum_id) — which curriculum the student follows (their own private one, or a reused shared/official one)
- `documents` (id, owner_user_id, academic_profile_id nullable, doc_type [SYLLABUS|ACADEMIC_CALENDAR|MARKS_DISTRIBUTION|EXAM_GUIDELINES|PREVIOUS_YEAR_PAPER|NOTES|OTHER], original_filename, storage_key, mime_type, size_bytes, sha256, source_description, institution_id, university_id, programme_id, semester_no, regulation_id, academic_year, version int, verification_status, visibility [PRIVATE] (documents never auto-share), supersedes_document_id, page_count, text_extractable bool)
- `extraction_jobs` (id, document_id, user_id, status [QUEUED|EXTRACTING_TEXT|AI_STRUCTURING|AWAITING_CONFIRMATION|CONFIRMED|FAILED|CANCELLED], method [AI|MANUAL], extracted_json jsonb, confidence_notes jsonb, error_code, error_message, ai_model, started_at, finished_at)
- `academic_events` (id, user_id, academic_profile_id, event_type [INTERNAL_EXAM|SEMESTER_EXAM|ASSIGNMENT_DUE|PRACTICAL_DUE|HOLIDAY|TERM_START|TERM_END|OTHER], title, start_date, end_date, subject_id nullable, source_document_id nullable, verification_status, notes)
- `exams` (id, user_id, academic_profile_id, name, exam_kind [INTERNAL|SEMESTER_END|PRACTICAL|OTHER], subject_id, exam_date, start_time nullable, duration_minutes, total_marks, pattern jsonb (sections: name, question_count, marks_each, choice rules), source_document_id, verification_status, status [UPCOMING|DONE|CANCELLED], version)
- `exam_portions` (exam_id, unit_id nullable, concept_id nullable) — at least one of the two is set
- `marks_components` (id, user_id, subject_id, component [INTERNAL_1|INTERNAL_2|ASSIGNMENT|PRACTICAL|SEMESTER_END|OTHER], max_marks, weight_percent, source_document_id, verification_status)
- `curriculum_share_requests` (id, curriculum_id, requested_by, status [PENDING|APPROVED_SHARED|VERIFIED_OFFICIAL|REJECTED], reviewer_id, review_notes)

**Questions & assessment**
- `questions` (id, origin [PREVIOUS_YEAR|AI_GENERATED|CURATED|STUDENT_ADDED], owner_user_id nullable, visibility [PRIVATE|SHARED|PUBLIC_CURATED], domain, subject_id nullable, unit_id nullable, primary_concept_id nullable, question_type [MCQ|MULTI_SELECT|TRUE_FALSE|FILL_BLANK|NUMERICAL|SHORT_ANSWER|LONG_ANSWER|CODE|JOURNAL_ENTRY|ORDERING], cognitive_level [RECALL|UNDERSTAND|APPLY|ANALYSE], is_application bool, marks, difficulty 1–5 nullable, exam_year nullable, exam_session nullable, source_document_id nullable, stem_md, options jsonb, answer_key jsonb, rubric jsonb, model_answer_md, explanation_md, hints jsonb (ordered), language, verified bool, report_count, created_by_model nullable)
- `question_concepts` (question_id, concept_id)
- `practice_sessions` (id, user_id, domain, session_type [LESSON_CHECK|PRACTICE|QUIZ|DIAGNOSTIC|RETENTION_CHECK|MOCK_EXAM|PYQ_PRACTICE], exam_id nullable, concept_id nullable, status, started_at, completed_at, score, max_score)
- `attempts` (id, user_id, session_id, question_id, response jsonb, is_correct nullable, score, max_score, hints_used, solution_viewed bool, time_spent_ms, error_category [NONE|CONCEPTUAL|APPLICATION|CARELESS|NEEDS_PRACTICE|FORGOTTEN|UNKNOWN], feedback jsonb, feedback_source [RULES|AI|SELF], ai_estimate bool, created_at). Index (user_id, question_id, created_at).
- `answer_drafts` (user_id, question_id, content, updated_at), autosaved to the server

**Studio**
- `lessons` (id, concept_id, level [FOUNDATION|STANDARD|ADVANCED], style [SIMPLE|BALANCED|DETAILED|VISUAL|REAL_WORLD], origin [CURATED|AI_GENERATED], content jsonb (typed blocks, see M.10), language, version, ai_model, prompt_version, quality_status [OK|REPORTED|RETIRED], report_count). Unique (concept_id, level, style, language, origin, version).
- `lesson_progress` (user_id, lesson_id, last_block_index, checkpoints_passed int, started_at, completed_at). This is **progress**, never mastery.
- `content_reports` (id, user_id, target_type [LESSON|QUESTION|AI_MESSAGE|RESOURCE], target_id, reason, details, status)

**Learning intelligence**
- `concept_mastery` (user_id, concept_id, state [NOT_STARTED|UPCOMING|CURRENTLY_LEARNING|NEEDS_PRACTICE|NEEDS_REVISION|DEMONSTRATED_UNDERSTANDING|MASTERED], mastery_score numeric(4,3), graded_attempts int, distinct_question_types int, application_successes int, sessions_with_evidence int, last_evidence_at, demonstrated_at, mastered_at, next_review_at, review_interval_days, consecutive_correct, consecutive_incorrect, last_error_category, pace_level [-2..+2], student_pace_override nullable, version, PK(user_id, concept_id))
- `mastery_events` (id, user_id, concept_id, event_type, attempt_id nullable, outcome numeric, score_before, score_after, state_before, state_after, explanation text) — an audit trail for transparency ("why is this marked Needs Practice?")
- `adaptation_decisions` (id, user_id, concept_id, decision [STEP_UP|STEP_DOWN|SWITCH_STYLE|OFFER_VISUAL|GUIDED_PRACTICE|DIAGNOSE_PREREQUISITE|SCHEDULE_REVISION|NONE], reason_code, reason_text, applied bool, student_overridden bool)
- `gap_diagnoses` (id, user_id, target_concept_id, status [IN_PROGRESS|GAP_FOUND|NO_GAP|RESOLVED], suspected_prerequisite_ids uuid[], confirmed_gap_concept_id nullable, remediation_session_id nullable)

**Goals, roadmaps, projects**
- `skill_tracks` (id, stable_key, title, category [PROGRAMMING|AI_ML|DATA_ANALYTICS|EXCEL|FINANCE|BUSINESS|COMMUNICATION|ENTREPRENEURSHIP|TECHNOLOGY|CREATIVE|OTHER], description, level, curated bool, owner_user_id nullable, verification_status)
- `learning_goals` (id, user_id, domain [SKILL], title, motivation, desired_outcome, current_level [NONE|BEGINNER|INTERMEDIATE|ADVANCED], weekly_minutes, target_date nullable, skill_track_id nullable, status [ACTIVE|PAUSED|COMPLETED|ARCHIVED])
- `roadmaps` (id, user_id, domain [ACADEMIC|SKILL], goal_id nullable, exam_id nullable, mode [DEEP_LEARNING|EXAM_PREPARATION|EXAM_SPRINT|SKILL], status [ACTIVE|SUPERSEDED|COMPLETED], generated_by [RULES|AI_ASSISTED|MANUAL], plan_version int, version)
- `roadmap_items` (id, roadmap_id, concept_id nullable, project_milestone_id nullable, activity_type [CONCEPT_LEARNING|PROBLEM_SOLVING|WRITTEN_PRACTICE|REVISION|ASSESSMENT|MOCK_EXAM|PRACTICE|PROJECT_WORK|EXPLORATION], title, scheduled_date, estimated_minutes, order_index, priority [MUST|SHOULD|OPTIONAL], status [PENDING|IN_PROGRESS|DONE|SKIPPED|MISSED|DEPRIORITISED], completed_at, evidence_required bool, actual_minutes nullable)
- `plan_changes` (id, roadmap_id, trigger [MISSED_SESSIONS|TOOK_LONGER|LEARNED_FASTER|EXAM_DATE_CHANGED|PORTIONS_CHANGED|AVAILABILITY_CHANGED|STUDENT_REQUEST], summary, details jsonb (moved/added/deprioritised items), requires_acceptance bool, accepted bool nullable)
- `projects` (id, user_id, goal_id, title, description, status), `project_milestones` (id, project_id, title, description, acceptance_checklist jsonb, status, submitted_at, feedback jsonb)

**Resources**
- `resources` (id, owner_user_id nullable (null = curated), resource_type [PDF|TEXTBOOK|BOOK_CHAPTER|NOTES|VIDEO|WEBSITE|ONLINE_COURSE|PREVIOUS_YEAR_PAPER|STUDY_GUIDE|EXERCISE|INTERACTIVE|OTHER], title, url nullable, document_id nullable, provider_name, description, language, level, teaching_style tags text[], curated bool, review_status [UNREVIEWED|REVIEWED|NEEDS_REVIEW|RETIRED], reviewer_notes)
- `resource_links` (resource_id, target_type [SUBJECT|UNIT|CONCEPT|GOAL|SKILL_TRACK], target_id, domain)
- `resource_feedback` (user_id, resource_id, helpful bool, clarity 1–5, comment, created_at)

**Companion & AI**
- `companion_settings` (user_id PK, assistant_name, avatar_preset, color_theme, personality [FRIENDLY_COMPANION|PROFESSIONAL_TUTOR|MOTIVATIONAL_COACH|STRICT_SUPPORTIVE_MENTOR|BEGINNER_FRIENDLY_TEACHER|CURIOUS_EXPLORER], communication_style jsonb {length: CONCISE|BALANCED|DETAILED, tone: CASUAL|NEUTRAL|FORMAL, emoji: bool}, position [BOTTOM_RIGHT|BOTTOM_LEFT|SIDE_PANEL], visible bool)
- `conversations` (id, user_id, domain, context_type [GENERAL|CONCEPT|QUESTION|EXAM|GOAL|DOCUMENT], context_id nullable, title, archived bool)
- `messages` (id, conversation_id, role [USER|ASSISTANT|SYSTEM_NOTE], content, input_tokens, output_tokens, model, created_at)
- `ai_usage_log` (id, user_id nullable, feature [TUTOR_CHAT|LESSON_GEN|QUESTION_GEN|EXTRACTION|WRITTEN_FEEDBACK|ROADMAP_GEN|MAPPING|HINT], provider, model, input_tokens, output_tokens, estimated_cost_usd numeric, latency_ms, success, error_code, created_at)
- `ai_daily_usage` (user_id, usage_date, tokens_used, requests) for budgets

**Motivation**
- `xp_ledger` (id, user_id, amount, reason_code, source_type, source_id, domain, created_at, UNIQUE(user_id, reason_code, source_type, source_id)): idempotent awards
- `daily_activity` (user_id, activity_date (in the user's timezone), meaningful_actions int, minutes_estimate int, qualified bool, rest_day bool, freeze_used bool, PK(user_id, activity_date))
- `streaks` (user_id PK, current_length, longest_length, last_qualified_date, freezes_available, last_repair_at)
- `badges` (id, code UNIQUE, title, description, icon, criteria jsonb), `user_badges` (user_id, badge_id, earned_at, source_ref)
- `missions` (id, user_id, mission_date, lane [MUST|SHOULD|EXPLORE], mission_type, title, target int, progress int, status, xp_reward, source_ref)
- `weekly_goals` (user_id, week_start, target_minutes, target_items, progress_minutes, progress_items)

**Analytics & admin**
- `learning_outcome_events` (id, user_id, event_type [CONCEPT_STATE_CHANGE|RETENTION_CHECK_RESULT|GAP_REMEDIATED|EXAM_READINESS_SNAPSHOT|RESOURCE_HELPFUL|SECTION_ACTIVE], payload jsonb, created_at) — for pilot validation, not engagement metrics
- `audit_log` (id, actor_user_id, action, target_type, target_id, details jsonb, created_at) for admin verification actions and data deletion

### D.8 Security & privacy implementation

- **Authentication** ⚙️: server-side sessions (Spring Security + Spring Session JDBC). JSON endpoints for register/login/logout (no HTML form login, no redirects for `/api/**`; an unauthenticated API call returns 401 JSON). The session cookie is `HttpOnly`, `SameSite=Lax`, and `Secure` in prod. Idle timeout is configurable (default 8 hours); "Keep me signed in" extends it to 30 days. Change the session ID on login (session fixation protection). *Reason (record in DECISIONS.md): for a same-origin SPA, cookie sessions are simpler and safer than storing JWTs in the browser, and they persist in PostgreSQL across restarts.*
- **CSRF**: enabled, using a cookie CSRF token repository readable by JS plus the SPA token pattern recommended in the current Spring Security reference. The Axios client sends `X-XSRF-TOKEN`. Provide `GET /api/auth/csrf`.
- **Passwords**: BCrypt (strength 12) or Argon2 through `DelegatingPasswordEncoder`. Policy: minimum 8 characters, rejected if found in a bundled list of common passwords, and must not equal the email.
- **Login abuse**: 5 failed attempts per email+IP in 15 minutes → temporary block with a clear message.
- **Roles**: `STUDENT` (default) and `ADMIN`. The first admin is created at startup **only** if `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` are set and no admin exists. Admin endpoints live under `/api/admin/**`.
- **Authorisation**: every service method that reads or writes student data takes the authenticated `userId` from the security context (never from the request body) and passes it to user-scoped repository methods. Cross-user access returns 404. Write integration tests that prove user B cannot read or change user A's documents, goals, attempts, conversations, roadmaps, resources or mastery.
- **File uploads**: maximum size `MAX_UPLOAD_MB` (default 20). Allowed types: PDF, PNG and JPG (images are stored as resources only; image OCR is a future enhancement), plus TXT and DOCX for notes. Check magic bytes, not only the extension. Files are stored outside the web root under `STORAGE_DIR/{userId}/{uuid}` with the original filename kept only in the DB. Downloads stream through an authorised endpoint with `Content-Disposition: attachment`. Compute SHA-256 for duplicate detection.
- **Headers**: Content-Security-Policy suitable for the SPA (no inline scripts), `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`, `frame-ancestors 'none'`.
- **CORS**: in dev the Vite proxy makes it unnecessary. `APP_CORS_ORIGINS` exists only for split deployments.
- **Input validation**: Jakarta Bean Validation on every request DTO, with clear field-level error messages returned in ProblemDetail `errors`.
- **Rendering safety**: Markdown from AI or users is rendered without raw HTML (`react-markdown` default, no `rehype-raw`). Mermaid uses strict security level.
- **Privacy** (design in line with India's Digital Personal Data Protection Act, 2023; state in docs that this is not legal advice and should be reviewed by a qualified advisor):
  - Registration requires confirming the user is 18+ (college product). Under-18 support needs verifiable parental consent and is a documented future item. Record `consent_version` and `consent_at` with a short, plain-language privacy notice.
  - Settings → "Download my data" (JSON export of everything the student owns) and "Delete my account" (hard-deletes owned rows and stored files; writes an audit entry without personal content).
  - Data minimisation: collect only what the product uses.
  - AI data-sharing notice: tell students that their messages and relevant learning context are sent to the configured AI provider. Never send other students' data. Never send more context than the feature needs.
- **Prompt-injection defence**: uploaded-document text and student-written content go into AI prompts inside clearly delimited blocks labelled as untrusted data. System instructions say to treat those blocks as content, never as instructions. AI outputs that drive data changes (extraction, roadmaps, mappings) are validated against schemas and **always** confirmed by the student before they become records.

### D.9 AI integration layer

**Architecture**
```
Feature services (TutorService, LessonGenerationService, ExtractionService, WrittenFeedbackService,
                  QuestionGenerationService, SkillRoadmapService, PyqMappingService)
        │  build requests with PromptBuilder + ContextBuilder
        ▼
AiGateway  ── budget check (per-user daily tokens, global daily cap) ── rate limit
        │  ── timeout (AI_TIMEOUT_SECONDS) ── 1 retry on 429/5xx with backoff ── usage logging
        │  ── structured-output parsing + Bean Validation + 1 repair retry
        ▼
AiProvider (interface)
   ├─ AnthropicProvider            (Messages API over java.net.http)
   ├─ OpenAiCompatibleProvider     (Chat Completions; AI_BASE_URL configurable)
   └─ DisabledAiProvider           (active when no key; throws AiUnavailableException)
```

- `AiProvider` methods: `complete(AiRequest) → AiResponse`, `stream(AiRequest, Consumer<String>)` (for tutor chat), and `isConfigured()`.
- **Two model tiers** from env: `AI_MODEL_PRIMARY` (tutoring, lesson generation, written feedback) and `AI_MODEL_FAST` (classification, extraction structuring, mapping, hints). Defaults are set in `.env.example`, which also tells the person to confirm current model IDs in the provider docs.
- **Prompt templates** live in `resources/prompts/*.md` with a `prompt_version` header. Lessons and questions record the prompt version that produced them.
- **Structured outputs**: every feature that expects JSON defines a Java record schema (e.g., `ExtractedSyllabus`, `GeneratedLesson`, `RubricFeedback`, `GeneratedRoadmap`). The prompt includes the JSON shape. The response is parsed with Jackson and validated. On failure: one repair attempt ("Return valid JSON matching this schema"), then a graceful `AI_OUTPUT_INVALID` error with a non-AI fallback path.
- **Cost control**:
  - Cache generated lessons by (concept, level, style, language) and reuse them across students **only** when the concept is curated or shared (never for private student-created concepts or private documents).
  - Cache AI-generated practice questions per concept. Generate in small batches and reuse them.
  - Per-user daily token budget `AI_DAILY_TOKEN_LIMIT_PER_USER` (default 60,000) and global `AI_GLOBAL_DAILY_TOKEN_LIMIT`. When exceeded, show a friendly message; non-AI features keep working.
  - Context trimming: the ContextBuilder enforces a token budget (approximate with characters/4) and includes only relevant fields.
  - `ai_usage_log` gives the admin a cost overview (tokens and estimated cost per feature per day). Cost rates are configurable.
- **No key configured** → `DisabledAiProvider`. `/api/system/status` reports `ai: NOT_CONFIGURED`. UI elements that need AI show a calm inline notice ("AI tutor isn't set up yet — see README › Configure AI"), while curated lessons, curated questions, manual data entry, planners, maps, resources, streaks and everything else still work.
- **Never** fabricate AI output in non-test profiles. In `test`, a `StubAiProvider` returns canned JSON for deterministic tests.

---

## PART M — MODULE SPECIFICATIONS

Each module lists its behaviour, backend responsibilities, key endpoints, UI, and **acceptance criteria (AC)**. All business rules run in Java. Default numeric thresholds live in `application.yml` under `learning.*`, `planner.*`, `motivation.*` and `ai.*` so they can be tuned and tested.

### M.1 Accounts, onboarding and student profile

- **Register**: email, password, display name, timezone (auto-detected from the browser and editable), an 18+ confirmation, and agreement to the plain-language privacy notice. **Login / logout / current user (`/me`).**
- **Onboarding (≤ 3 short screens, every screen skippable)**:
  1. "What brings you here?" → College studies / Learning new skills / Both.
  2. Quick preferences: daily study time (chips: 15 / 30 / 45 / 60 / 90+ min), explanation style, likes visuals (yes/no), interests (chips).
  3. Meet your companion: shows the default name ("Nova") and avatar with a "Customise later" option. A student can rename it here in one field.
  After onboarding the student lands on the dashboard with one clear next step ("Set up your college semester" or "Create your first skill goal" or "Try a 5-minute Python lesson"). Academic setup is **never** forced before the student can learn something.
- **Profile & preferences** are editable at any time in Settings.
- **AC**: register → logout → login works; duplicate email gives a friendly 409; invalid inputs give field errors; protected API returns 401 when logged out; the session survives a backend restart (Spring Session JDBC); onboarding can be skipped entirely and the dashboard still works.

### M.2 Academic profile and catalogue

- The student selects or creates: university/board, college (affiliated or autonomous), programme, regulation (optional, "Not sure" allowed), current year, current semester, academic year.
- Search the shared catalogue with type-ahead. If something is missing, the student adds it as a **student-added, unverified** catalogue entry (visible to them immediately and queued for admin review before others see it).
- **Curriculum matching rule (confirmed requirement)**: a curriculum is reusable only when **institution/university + programme + regulation + semester + academic year/version** all match. A student on one curriculum must never receive another curriculum's syllabus or exam information. If the regulation is unknown, offer matches only after the student confirms "This is my regulation", and show the regulation code prominently.
- When matching curricula exist, show them with their verification badge (Officially verified / Student contributed — confirmed by N students / AI extracted — awaiting confirmation / Outdated) and let the student **Use this** or **Upload my own instead**.
- **AC**: profile saved and retrieved after re-login; matching rules unit-tested (different regulation → no match); verification badge always visible on curriculum data.

### M.3 Academic document upload, extraction, verification and sharing

**Upload**: types SYLLABUS, ACADEMIC_CALENDAR, MARKS_DISTRIBUTION, EXAM_GUIDELINES, PREVIOUS_YEAR_PAPER, NOTES, OTHER. Every document stores source, college, university, course, semester, regulation, academic year, version, verification status, and last-updated information. Status on upload: `STUDENT_UPLOADED`.

**Extraction pipeline** (async, with status polling):
1. `EXTRACTING_TEXT`: PDFBox extracts text page by page. If the extracted text is very short relative to the page count (likely a scanned PDF), set `text_extractable=false` and tell the student: "This looks like a scanned document. Automatic reading of scanned pages is coming later. You can enter the details manually." Then open the manual entry form pre-linked to the document.
2. `AI_STRUCTURING` (only if AI is configured): send the text (chunked if long) to the FAST model with a document-type-specific prompt and JSON schema:
   - Syllabus → subjects (code, name, credits, category guess), units (number, title), topics per unit, and an optional suggested prerequisite order.
   - Calendar → events (type, title, dates).
   - Marks distribution → components (name, max marks, weight).
   - Exam guidelines → exam pattern (sections, question counts, marks, choices), rules.
   - Previous-year paper → questions (see M.6).
   Each item carries a `confidence` (HIGH/MEDIUM/LOW) and a `source_excerpt` (a short snippet of the source text) so the student can check it.
3. `AWAITING_CONFIRMATION`: the **Review screen** shows extracted data in editable tables beside the source excerpts. LOW-confidence items and all dates, marks and portions are highlighted ("Please check"). The student can edit, delete, add rows, or reject the whole extraction.
4. `CONFIRMED`: one transaction writes the structured records (curriculum/subjects/units/concepts, events, exams, marks components, questions), marked `STUDENT_UPLOADED` (confirmed by owner). Nothing becomes a record without confirmation.
- **Manual entry** (always available, required as the no-AI fallback): forms to add subjects, units, topics, events, exams, marks components and PYQ questions by hand.
- **Versioning**: uploading a newer version of the same document type for the same curriculum offers "Replace previous version". The old one becomes `OUTDATED` (kept, visible in history), and changes that affect exams trigger a replan (M.5).
- **Sharing (confirmed rules)**: documents are **always private**. Students may opt in to **share the structured syllabus data** (subjects/units/topics/exam pattern — facts, not the uploaded file) with students on the exact same curriculum. Sharing creates a `curriculum_share_request`. An admin reviews it and either approves it as `SHARED` (student contributed) or, after checking official sources, `OFFICIAL_VERIFIED`. Other students who later confirm a shared curriculum increment `confirmations_count`. Uploaded files (notes, PDFs, PYQ papers) are never shared automatically. Respect copyright.
- **Endpoints**: `POST /api/academic/documents` (multipart), `GET /api/academic/documents`, `GET /api/academic/documents/{id}`, `GET /api/academic/documents/{id}/download`, `DELETE …/{id}`, `POST …/{id}/extract`, `GET …/{id}/extraction`, `PUT …/{id}/extraction` (save edits), `POST …/{id}/extraction/confirm`, `POST …/{id}/extraction/reject`, `POST /api/academic/curricula/{id}/share-requests`.
- **AC**: upload, list, download and delete work, with ownership enforced; a fake PDF (wrong magic bytes) is rejected; scanned-PDF detection shows the manual path; with AI configured, extraction produces a reviewable draft; confirmation writes all records in one transaction (tested with a forced failure → full rollback); without AI, the manual path completes the same journey; status labels are always shown; private documents are never visible to another user (tested).

### M.4 Syllabus structure, academic calendar, exams and marks distribution

- **Syllabus explorer**: Subjects → Units → Topics/Concepts with progress chips. Each subject has a category (drives teaching strategy, M.10) and a map mode: `PREREQUISITE_GRAPH` for procedural/quantitative subjects (programming, maths, accounting, physics) and `COVERAGE` for theory-heavy subjects (management, many business subjects). The default is suggested from the category and is editable.
- **Calendar**: month and agenda views (agenda is the default on mobile) showing exams, internals, assignment and practical deadlines, holidays. Each item shows source and verification status. Students can add, edit and delete their own items.
- **Exams**: create/edit exam (kind, subject, date, time, duration, total marks, pattern sections), select portions (units and/or specific topics), link source document.
- **Marks distribution**: per subject components (Internal 1/2, assignment, practical, semester-end) with max marks and weight.
- **AC**: CRUD for all of the above through the full stack; changes to exam date or portions emit `ExamChangedEvent` (consumed by the planner); calendar shows correct dates in the user's timezone (tested across midnight boundaries).

### M.5 Intelligent exam-preparation planner, learning modes and exam readiness

**Inputs**: exam date, portions → concepts, marks weights (from marks components/pattern; equal weights if unknown, with an "assumed equal weighting" note shown), PYQ frequency (optional signal), each concept's mastery state, prerequisite gaps, available minutes per day (per weekday, editable), planned rest days, mode.

**Learning modes (confirmed)**:
- **Deep Learning**: thorough foundations, applications, and the full mastery path.
- **Exam Preparation**: balance syllabus completion, understanding, PYQs, revision and exam-style practice.
- **Exam Sprint**: when an exam is very close, prioritise high-weight topics, revision, important-question practice and the time remaining.
- The default is suggested from days remaining (`planner.sprintThresholdDays`, default 5 → suggest Sprint; > 21 days → suggest Deep or Exam Preparation, student chooses). The student can always switch modes. Mode affects plan composition, lesson depth, and curiosity behaviour (M.16).

**Planning algorithm (deterministic Java, `ExamPlanner extends AbstractPlanner`)**:
1. Build the concept set from portions. Add unmastered **REQUIRED prerequisites** that fall outside the portions as "foundation" items (flagged as such).
2. Estimate remaining effort per concept from its state: NOT_STARTED/UPCOMING 100% of `estimated_minutes` (learning + practice); CURRENTLY_LEARNING 70%; NEEDS_PRACTICE 50%; NEEDS_REVISION 35%; DEMONSTRATED 20% (exam-style practice); MASTERED 10% (quick revision). Mode multipliers: Sprint reduces learning depth for low-weight topics; Deep increases practice/application time.
3. Order using a topological sort on prerequisites, then a priority queue on `weight × (1 − topicReadiness) × urgencyFactor`.
4. Reserve the final day(s) before the exam for revision. Include one mock exam when ≥ 4 days remain (pattern-based, using PYQs/curated/AI questions, clearly labelled by origin).
5. Fill days within available minutes, in sessions of 25–50 minutes, mixing activity types (concept learning, problem solving, written-answer practice, revision, assessment, mock exam). Keep 15% slack.
6. **If required time exceeds available time**: triage. Keep MUST items (highest weight × lowest readiness), mark the rest as `DEPRIORITISED`, and **tell the student explicitly** which topics were deprioritised and why, offering options ("Add 20 min/day", "Switch to Sprint", "Keep as is"). Never drop topics silently.
7. Save as a roadmap (`domain=ACADEMIC`, `mode`, `plan_version=1`) with items.

**Adaptive replanning (confirmed)** triggers: missed sessions (evaluated daily at the user's local day end, and when the dashboard is opened), a topic taking longer (actual minutes > 1.5× estimate, or still NEEDS_PRACTICE after its slot), a topic learned faster (reached DEMONSTRATED early), exam date changed, portions revised, availability decreased.
**Stability rules**: replan only future, non-completed items; keep completed history; produce the minimal diff; at most one automatic replan per day unless the exam date or portions changed; changes that move > 20% of remaining items require the student to choose "Accept changes" or "Keep my plan"; every replan writes a `plan_change` with a human-readable explanation ("You missed 2 sessions on Unit 3, so Unit 3 practice moved to Thursday and Friday; Unit 5 revision was shortened by 15 minutes").

**Exam readiness (separate from mastery — confirmed)**:
`topicReadiness = 0.5 × mastery_score + 0.5 × examStylePerformance` (recent exam-style attempts on that topic; a topic with none gets coverage penalty 0.5 on the second term). `examReadiness = Σ(weight × topicReadiness) / Σ weight`. Display it as "Estimated readiness" with the text "This is a guide based on your practice, not a prediction of your marks." Show readiness and mastery side by side, never merged.

- **Endpoints**: `POST /api/academic/exams/{id}/plan` (generate, body: mode, minutes overrides), `GET /api/academic/exams/{id}/plan`, `POST …/plan/replan`, `GET …/plan/changes`, `POST …/plan/changes/{changeId}/accept|reject`, `PATCH /api/roadmaps/items/{itemId}` (status, actual minutes), `GET /api/academic/exams/{id}/readiness`.
- **UI**: plan timeline (day cards with sessions), today's sessions highlighted, a "Why this plan?" panel, change notices with accept/keep, a mode switcher, and an availability editor.
- **AC (unit-tested with a fixed `Clock`)**: the plan fits within available minutes; revision days are reserved; prerequisites are scheduled before dependants; triage happens when time is insufficient and is reported; replans never modify completed items; replan reasons are recorded; mode switch regenerates appropriately; readiness and mastery are computed and shown separately.

### M.6 Previous-year question (PYQ) intelligence and question bank

- **Import**: from an uploaded PYQ paper (extraction → review → confirm) or manual entry. Each question stores subject, unit, concept(s), marks, question type, exam year/session, source document, difficulty (optional and only "where reasonably assessed": student-rated or derived from attempt statistics, never invented).
- **Concept mapping**: AI suggests concept tags (FAST model) with a confidence score; the student confirms or edits them. Without AI, the student tags manually (a searchable concept picker).
- **Bank UI**: filter by subject, unit, concept, marks, type, year, origin. Badges clearly distinguish **"Previous-year question (2023)"** from **"AI-generated practice question"** and **"Curated question"**.
- **Practice**: attempt → evaluate → feedback → mistakes identified → "Try a similar question" (curated or AI-generated, labelled) → performance review.
- **Patterns**: per unit/concept frequency across available papers ("appeared in 4 of the 5 papers you've added"), with the fixed note: "Based on past papers only. Future questions cannot be guaranteed." No predictive wording such as "will come".
- **Endpoints**: `GET /api/questions` (filters, paging), `POST /api/questions`, `PUT/DELETE /api/questions/{id}` (own only), `POST /api/questions/{id}/concept-suggestions`, `GET /api/questions/patterns?subjectId=`, `POST /api/questions/generate-similar` (AI).
- **AC**: origin labels are always visible; filters work; pattern counts are correct (unit test); no guarantee language appears anywhere (string check in tests).

### M.7 Written-answer feedback (basic, first release)

- Supports short answers, long answers, conceptual explanations, structured answers and numerical problems.
- **Rubric**: for curated/PYQ questions use the stored rubric. Otherwise generate one (AI) from marks and question type: key points with marks, expected keywords, structure (introduction/body/conclusion), examples, diagram expectation (as a text note), with the marks summing to the question total. The student sees the rubric before or after answering (their choice).
- **Evaluation (AI configured)**: the PRIMARY model scores each rubric criterion, citing evidence quoted from the student's answer, plus missing points, organisation feedback, and an improved outline (not a full model answer unless requested). Java validates that criterion scores lie within bounds, clamps them, and sums them.
- **Numerical**: the final answer is checked deterministically with tolerance (absolute/relative, units). Step-by-step feedback comes from AI if configured.
- **Without AI**: a structured self-evaluation. The student sees the model answer's key points and ticks which ones they covered. The score is computed and marked `feedback_source=SELF`.
- **Labelling (confirmed)**: every mark estimate shows "AI feedback estimate — not an official examination result."
- Drafts autosave to the server every 10 seconds (`answer_drafts`).
- Handwritten photo answers → future enhancement (shown as "Coming later").
- **AC**: rubric sums are validated; the label is always present; the self-evaluation path works with AI disabled; attempts feed mastery evidence with appropriate weight (explanation quality).

### M.8 My Skill Development — goals, exploration and roadmaps

- **Explore page**: category cards (Programming, AI & ML, Data Analytics, Advanced Excel, Finance & Financial Modelling, Business, Digital Marketing, Communication, Entrepreneurship, Technology, Creative & personal interests) and curated skill tracks. Search, plus **"Add my own subject"**.
- **Create a goal** (a short guided form): what do you want to learn; why / desired practical outcome (e.g., "build a budget tracker in Python"); current level; weekly time; optional target date; preferences.
- **Roadmap generation**:
  - From a **curated track**: use its concept graph. An optional **placement check** (3–8 diagnostic questions, skippable) marks concepts the student already knows (state DEMONSTRATED only if they pass; otherwise left as is).
  - From a **custom goal with AI**: the PRIMARY model proposes a concept graph (8–25 concepts with summaries, estimated minutes, kind, prerequisite edges, 1–3 project milestones). Java validates it (DAG, sizes, no duplicates) and the student reviews and edits it before saving (concepts saved with `owner_user_id`, `source=AI_SUGGESTED`).
  - **Without AI**: a manual roadmap builder (add concepts/milestones, drag to order, link prerequisites).
  - Scheduling: spread items across weeks using weekly minutes, insert project milestones at sensible points, and show a projected completion date (recomputed when pace changes, with the reason shown).
- Goals can be paused, edited, archived or completed. **Skill records are separate from academic records.**
- **Endpoints**: `GET /api/skills/tracks`, `GET /api/skills/tracks/{id}`, `POST /api/skills/goals`, `GET /api/skills/goals`, `GET/PUT/DELETE /api/skills/goals/{id}`, `POST /api/skills/goals/{id}/roadmap` (mode: TRACK|AI|MANUAL), `POST /api/skills/goals/{id}/placement`, `GET /api/skills/goals/{id}/roadmap`.
- **AC**: a goal can be created from a curated track and a roadmap saved without AI; with AI, a custom-goal roadmap is generated, validated and editable; a cycle in an AI graph is rejected or repaired (unit test); progress persists across sessions.

### M.9 Practical skill development — exercises and projects

- Exercise types: coding exercises (M.11), numerical problems, spreadsheet-style tasks (described with expected results and verified through numeric answers), case studies (written answers with a rubric), real-world scenario questions, challenges (timed optional sets), and skill assessments (end-of-module mixed quizzes including application items).
- **Projects**: milestones with an acceptance checklist. The student submits a description, a link (e.g., a GitHub repo URL — stored, never fetched automatically) or text/code. Feedback comes from AI against the checklist (if configured) or from a self-checklist. Milestones count as application evidence for linked concepts.
- **AC**: at least one project template per curated track; milestone completion updates progress and awards XP once (idempotent).

### M.10 AI Learning Studio — lessons and subject-appropriate teaching

The Studio is the **primary teaching environment** (confirmed: do not depend mainly on YouTube/PDF/external links).

**Lesson format**: an ordered list of typed blocks stored as JSON:
`HOOK` (curiosity question / mystery / what-if) · `EXPLANATION` (markdown + KaTeX) · `ANALOGY` · `VISUAL` (Mermaid flowchart/diagram, data chart spec, or ledger/T-account table) · `WORKED_EXAMPLE` (step-by-step reveal) · `CHECK_QUESTION` (inline question reference: must be answered to continue, but can be skipped with "I'll come back") · `TRY_IT` (practice/coding/numerical) · `COMMON_MISTAKES` · `REAL_WORLD` · `SUMMARY` · `EXPLORE_MORE` (optional related concepts and curiosity links).

**Lesson sources**:
1. **Curated lessons** (seeded; work without AI).
2. **AI-generated lessons** for any concept (academic topics from the student's syllabus, skill concepts), generated by the PRIMARY model as validated JSON blocks. Inputs: the concept, its unit/subject, prerequisites and their mastery, level, preferred style, subject category strategy, language, the student's interests (for examples), and relevant excerpts from the student's **own** uploaded notes for that unit (delimited as untrusted). Cache per the rules in D.9. Each AI lesson shows a small "AI-generated · Report an issue" footer.

**Teaching strategies (Strategy pattern, `TeachingStrategy` per subject category)** decide the block template, preferred visual types and preferred question types:
- Programming → code examples, trace tables, debugging exercises, coding practice, small projects.
- Mathematics → step-by-step derivations, worked solutions, graphs (simple SVG/Recharts plots generated from data), numerical questions.
- Physics → diagrams (Mermaid/described figures), formula intuition, numericals with units, simple experiments described as observations.
- Accounting → transaction analysis, **journal-entry exercises** (JOURNAL_ENTRY question type: rows of account, debit and credit; the evaluator checks balance and matches the key with account-name normalisation), ledger/T-account visuals, numericals.
- Business theory → real-world scenarios, case studies, structured written-answer practice, concept-comparison tables.
- Biology → labelled diagrams (text-described plus Mermaid process flows), process sequences (ORDERING questions).
- General → balanced default.
Do **not** generate arbitrary interactive gimmicks; every element must serve understanding.

**Student controls on every lesson**: "Explain simpler", "More detail", "Real-world example", "Show it visually", "Step-by-step", "Advanced explanation", "More practice". Each regenerates or swaps the relevant block (from cache when possible) and is recorded as a preference signal for adaptation.

**Lesson completion ≠ mastery.** Completing a lesson updates `lesson_progress` only. Answers to check questions and practice items create mastery evidence.

- **Endpoints**: `GET /api/studio/concepts/{conceptId}/lesson?level=&style=` (returns curated or cached lesson, or `202 Accepted` + job id when generation starts), `GET /api/studio/lesson-jobs/{id}`, `POST /api/studio/lessons/{id}/variant` (body: control requested, blockIndex), `PUT /api/studio/lessons/{id}/progress`, `POST /api/content-reports`.
- **AC**: curated lessons render all block types correctly on mobile and desktop; KaTeX and Mermaid render (and fail gracefully to text when invalid); AI lesson generation validates JSON and caches; with AI disabled, uncurated concepts show "AI lessons need setup", plus manual resources and practice, with no fake lesson; check questions create attempts.

### M.11 Basic coding practice

- CodeMirror 6 editor (Python and Java syntax highlighting first; JavaScript optional), starter code, a problem statement, visible sample tests, and hidden tests stored server-side.
- **Run/Submit** → Java `CodeExecutionService` → `CodeRunner`:
  - `Judge0CodeRunner` when `CODE_RUNNER=judge0` and `JUDGE0_URL` (+ optional `JUDGE0_API_KEY`) are set: submit with CPU/memory/time limits, run against tests, return per-test results (hidden-test inputs are not revealed).
  - `DisabledCodeRunner` otherwise. "Run" is disabled with the note "Code running isn't set up yet (see README › Code runner)". Submission still works through **AI code review** (if AI is configured) or a **self-check** against the expected output and a rubric. It is clearly labelled as not executed.
- Security: never execute student code in the backend JVM, via `ProcessBuilder`, or in the browser with access to the app's session. Enforce request size limits.
- `docker-compose.yml` includes an optional `judge0` profile, documented in README (with a note that Judge0 needs Docker and some RAM).
- **AC**: with the runner disabled, the UI is honest and the review/self-check path works; with Judge0 configured, an integration test (skipped automatically if `JUDGE0_URL` is absent, reported as *not executed*) passes; code attempts feed mastery (all tests pass unaided = full outcome).

### M.12 Practice and assessment engine

- Session types: LESSON_CHECK, PRACTICE, QUIZ, DIAGNOSTIC, RETENTION_CHECK, MOCK_EXAM, PYQ_PRACTICE.
- **Evaluators** (`QuestionEvaluator` implementations chosen by `EvaluatorFactory`): MCQ / MULTI_SELECT (exact set, partial credit configurable), TRUE_FALSE, FILL_BLANK (normalised, accepted alternatives), NUMERICAL (absolute/relative tolerance, unit check), ORDERING, JOURNAL_ENTRY, SHORT_ANSWER / LONG_ANSWER (rubric via M.7), CODE (M.11).
- **Hints**: ordered hints per question; each hint used is recorded. "Show solution" is available after an attempt or after all hints (recorded as `solution_viewed`).
- **Mistake analysis**: rules first (e.g., a selected distractor maps to a known misconception tag stored in the options JSON; numerical answer off by a factor of 10 → unit/decimal slip), then AI explanation of the mistake if configured.
- **Question selection** for practice and quizzes: prefer unseen questions at the adaptive difficulty level (M.13). Include application items. Avoid repeating the same item within 24 hours unless for retention.
- Quizzes and mock exams: timer optional (mock exam follows the exam pattern and duration), results page with per-concept breakdown, mistakes, and recommended next steps.
- **AC**: every evaluator has unit tests including edge cases; grading emits `AttemptGradedEvent`; results persist and are shown after re-login.

### M.13 Adaptive learning engine (rule-based first version — confirmed core requirement)

**Evidence → outcome value (0..1)**:
| Evidence | Outcome |
|---|---|
| Correct, unaided, first try | 1.0 |
| Correct after 1 hint | 0.7 |
| Correct after ≥ 2 hints | 0.45 |
| Correct after viewing solution | 0.2 |
| Incorrect | 0.0 |
| Written answer | rubric score ratio |
| Application/transfer item | as above, but counted toward `application_successes` |

**Score update**: exponential moving average `score = score + α × (outcome − score)`, with α = 0.3 by default; α = 0.1 when the error is classified CARELESS (a low-weight signal). Retention-check results use α = 0.4.

**Error classification (rules, in order)**:
1. Concept previously DEMONSTRATED/MASTERED and now incorrect after ≥ 7 days without evidence → **FORGOTTEN**.
2. High recent accuracy (≥ 80% over the last 5 items on the concept), an isolated miss, and a misconception tag of "slip" or a near-miss numeric → **CARELESS**.
3. Correct on RECALL/UNDERSTAND items but incorrect on APPLY items for the same concept → **APPLICATION** ("understands but struggles to apply").
4. Correct only with hints, or accuracy 50–75% → **NEEDS_PRACTICE**.
5. Incorrect on RECALL/UNDERSTAND items → **CONCEPTUAL** ("not yet understood").
The classification is stored on the attempt and summarised to the student in plain language.

**State machine** (`EnumMap`-based transition table, unit-tested exhaustively):
- `NOT_STARTED` → `UPCOMING` when it appears in an active roadmap.
- → `CURRENTLY_LEARNING` on the first lesson open or first evidence.
- → `NEEDS_PRACTICE` when graded_attempts ≥ 3 and score < 0.6, or the APPLICATION pattern persists.
- → `DEMONSTRATED_UNDERSTANDING` when score ≥ 0.75 **and** graded_attempts ≥ 4 **and** (distinct_question_types ≥ 2 **or** application_successes ≥ 1) **and** ≥ 1 correct answer on a question never attempted before.
- → `MASTERED` only when already DEMONSTRATED **and** score ≥ 0.85 **and** a **retention check** was passed ≥ 7 days after `demonstrated_at` **and** application_successes ≥ 1 **and** evidence spans ≥ 2 different days. (By construction, one quiz can never produce MASTERED — confirmed rule.)
- DEMONSTRATED/MASTERED → `NEEDS_REVISION` when `next_review_at` has passed or a retention check fails (FORGOTTEN). A failed retention check sends MASTERED back to NEEDS_REVISION, never silently keeping MASTERED.
- **Spaced review**: intervals 1, 3, 7, 14, 30, 60 days; a passed retention check advances the interval, a failure resets it to 1 day. Due reviews surface in SHOULD DO.
- Every change writes a `mastery_events` row with a plain-language explanation. Student-facing: "Why this status?" shows the last few evidence items.

**What adapts (confirmed list)** and the rules (`AdaptationRules`, outputs written to `adaptation_decisions`):
- **Step up** (harder questions, shorter explanations, skip optional worked examples, faster pace): first-try accuracy ≥ 85% over the last 6 items with ≤ 1 hint.
- **Step down / alternative explanation** (switch style, offer VISUAL block or analogy, guided exercise with scaffolding, more practice): 2 consecutive incorrect answers, or accuracy ≤ 50% over the last 6.
- **Diagnose prerequisite**: 3 failures on a concept (CONCEPTUAL/APPLICATION) while any REQUIRED prerequisite has score < 0.6 or no evidence → start a gap diagnosis (M.14).
- **Revision frequency**: driven by the spaced intervals above, adjusted by error type (FORGOTTEN shortens the next interval).
- **Learning sequence & time allocation**: the planner and roadmap use the state and pace level (`pace_level −2..+2` scales estimated minutes by 1.5, 1.25, 1, 0.85, 0.7).
- **Response time** is only a weak tie-breaker, **never** the sole signal (confirmed).
- **Student control & transparency**: per concept and globally, the student can choose "Go slower / Go faster / Let the system decide", a difficulty preference, and an explanation-style preference. An override is respected and recorded (`student_overridden`). A small "Adapted for you · Why?" chip explains each adaptation.
- **AC (unit tests)**: one perfect quiz ≠ MASTERED; hint-weighted outcomes are correct; the forgetting path is correct; careless misses barely move the score; step-up/step-down triggers fire as specified; overrides win; every state change has an explanation row.

### M.14 Dependency mapping, knowledge maps and knowledge-gap detection

- **Dependency graph service** (Collections-based): load edges for a scope (subject, unit, goal, track); detect cycles (DFS with colour marking) and reject edges that would create one; topological order (Kahn's algorithm with a `Deque`); ancestors/descendants (BFS); "frontier" (concepts whose required prerequisites are all ≥ DEMONSTRATED).
- **Edges come from**: curated seeds; AI suggestions during syllabus extraction or roadmap generation (`AI_SUGGESTED`, `confirmed=false` until the student accepts or ignores them; unconfirmed edges are shown dashed); student-added edges.
- **Two separate maps (confirmed)**: the **College Academic Knowledge Map** and the **Independent Skill Development Knowledge Map**, with separate pages and separate records. Academic↔skill connections appear as an optional "Related in your other journey" panel, never merging states.
- **Map views**: graph view (React Flow + dagre, nodes coloured by state with a text label and icon for each state — never colour alone) and list view (default on small screens and for accessibility). Theory-heavy subjects (`COVERAGE` mode) show a coverage board instead: topics × {Learned, Practised (structured answers), Revised, Last reviewed}.
- **Knowledge-gap detection (confirmed flow)**: triggered by the adaptive rule or by the student ("I'm stuck"):
  1. Identify suspected prerequisites: REQUIRED prerequisites (then HELPFUL ones) ranked by lowest score / no evidence / FORGOTTEN, plus mistake tags pointing to a prerequisite.
  2. Run a short **diagnostic** (2–3 questions per suspected prerequisite, max 8).
  3. Confirm the gap (the weakest failing prerequisite) or conclude "no prerequisite gap — this concept needs more practice".
  4. Explain why it matters ("Nested loops repeat a loop inside another loop, so being solid on single loops is needed first").
  5. Provide a focused lesson + practice on the gap.
  6. Reassess with new questions.
  7. Return the student to the original concept, with a "Back to Nested Loops" banner.
  All steps are saved in `gap_diagnoses` so the student can resume.
- **Endpoints**: `GET /api/knowledge-map?domain=ACADEMIC&subjectId=` / `?domain=SKILL&goalId=` (nodes + edges + states), `GET /api/concepts/{id}` (detail, prerequisites, mastery, evidence, resources), `POST /api/concepts/{id}/prerequisites`, `DELETE …`, `POST /api/concepts/{id}/prerequisites/{pid}/confirm`, `POST /api/gaps/diagnose` (conceptId), `GET /api/gaps/{id}`, `POST /api/gaps/{id}/answer`, `POST /api/concepts/{id}/pace`.
- **AC**: cycle rejection tested; topological order tested; the diagnosis picks the weakest prerequisite in tests; the 7-step flow works end to end via Playwright for the seeded Python track (nested loops → loops/conditions); the two maps never show each other's states.

### M.15 Personal AI Companion and AI Tutor (shared across both sections)

**Customisation (first release)**: assistant name; avatar preset (ship **8 original SVG avatars**: abstract or friendly geometric characters you design yourself, no resemblance to existing characters or brands); colour theme (6 accessible accent options); personality (Friendly Companion, Professional Tutor, Motivational Coach, Strict but Supportive Mentor, Beginner-Friendly Teacher, Curious Explorer); communication style (length, tone, emoji on/off); position (bottom-right / bottom-left / docked side panel on desktop); visibility (hide/show; a keyboard shortcut and a nav item always allow reopening). The live preview updates as settings change.

**Interface**: a floating launcher → chat panel (bottom sheet on mobile, side panel on desktop) with streaming responses, markdown/KaTeX/code rendering, quick-action chips that depend on context ("Explain this simpler", "Give me a hint", "Quiz me", "What should I do next?", "Why did I get this wrong?", "Find resources"), conversation history (per context), and a clear "AI" label. The companion is available in **both** sections and in the Studio.

**Context builder** (Java, authorised data only, token-budgeted): current section and page; academic profile summary; current subject/concept with mastery state and recent mistakes; relevant prerequisites; upcoming exams (next 3) and the plan for today; active skill goals; learning preferences; personality/style settings; recent conversation turns (last N, summarised beyond that); for doubts about uploaded material, relevant excerpts from the student's own documents (delimited as untrusted).

**Tutor policy (system prompt, versioned in `prompts/tutor_system.md`)**:
- Teach step by step in simple language; check understanding with a question; offer hints before answers; encourage independent thinking; give practical examples; offer alternative explanations; generate practice; analyse mistakes; identify missing prerequisites; adapt difficulty; recommend revision.
- Honour explicit student requests: simpler, more detailed, real-world example, visual (Mermaid diagram), step-by-step solution, advanced explanation, more practice.
- **Graded-item integrity**: during an active graded attempt, give hints only, not the final answer. After submission, full worked solutions are allowed.
- **Never** invent academic facts about the student's college (dates, marks, rules). If the information isn't in the context, say so and point to the syllabus/calendar page or suggest uploading the document.
- Never claim official status for anything; never guarantee exam questions.
- Persona changes tone only, never accuracy or safety.
- **Actions**: the tutor may return structured suggestions (e.g., `{"action":"OPEN_LESSON","conceptId":...}`, `START_PRACTICE`, `START_GAP_DIAGNOSIS`, `OPEN_PAGE`), which the UI shows as buttons. It never performs changes by itself; the student clicks.
- Navigation help: the companion can explain where features are, using a short app map provided in the system prompt.

**Without AI configured**: the companion panel still opens. It shows the personality greeting (template text, clearly not AI), quick links (next activity, today's plan, weak topics, help pages), and a notice explaining how to enable the AI tutor.

- **Endpoints**: `GET/PUT /api/companion/settings`, `GET /api/companion/conversations`, `POST /api/companion/conversations`, `GET /api/companion/conversations/{id}/messages`, `POST /api/companion/conversations/{id}/messages` (streaming via `text/event-stream` with `SseEmitter`; non-streaming fallback with `?stream=false`), `DELETE /api/companion/conversations/{id}`.
- **AC**: settings persist; the context payload for a request contains only the requesting user's data (unit test on ContextBuilder); budget exhaustion returns a friendly message; streaming works in the browser; hints-only policy during graded attempts is enforced (the server tells the prompt the attempt state; a test asserts the flag is set); the panel is keyboard accessible and works on a 360 px wide screen.

### M.16 Curiosity-driven learning (basic, first release)

- Every lesson can start with a `HOOK` block: an intriguing question, mystery, what-if, surprising fact, or real-world connection, personalised to the student's interests when known (e.g., Machine Learning: "What if your phone could recognise your face without anyone programming every facial feature? How do you think it does that?"). Curated hooks are seeded; AI lessons generate them.
- **Context sensitivity (confirmed)**: in Exam Sprint/Exam Preparation mode, hooks are one-liners tied directly to the exam topic and EXPLORE content is collapsed. In Deep Learning and Skill mode, hooks are fuller and EXPLORE_MORE suggestions are shown.
- The **EXPLORE** lane on the dashboard offers 1–3 optional curiosity items (a related concept from the frontier, a cross-journey connection, a "did you know" with a 3-minute mini-lesson). Optional activities **never interrupt** academic work: no pop-ups, no modals, dismissible, and "Not now" snoozes them.
- Mission type "Explore one new idea" exists but is optional.
- **AC**: the hook renders in lessons; mode changes hook depth (test); EXPLORE items are dismissible and never block navigation.

### M.17 Smart resource organizer and recommendations

- **Organizer**: students add resources (upload file, or link with title and type: PDF, textbook, notes, YouTube video, website, online course, PYQ paper, study guide, practical exercise, other), then link them to section, subject, unit, concept or learning goal. Views: by subject/goal, by concept, by type; search; "Most useful for this concept" ordering based on the student's own ratings.
- **Concept page integration**: each concept shows Studio lesson first, then practice, then linked/recommended resources (the Studio remains primary — confirmed).
- **Recommendations (first release = curated + rules)**:
  - A curated catalogue maintained by admins (seeded with a small set of **real, stable** educational resources only where you are confident the URL exists, e.g., official language documentation, well-known open courseware sites; mark each `review_status=NEEDS_REVIEW` until an admin reviews it). **Never invent specific video URLs or titles.**
  - Ranking uses topic relevance (linked to the concept/its prerequisites), level match, language preference, teaching-style match, the student's own and aggregate helpfulness feedback, and gap relevance. **Never** rank by views, popularity or title alone (confirmed).
  - Every recommendation shows "Why this?" in plain language ("Matches Loops · Beginner level · Visual explanations · Rated helpful by 12 students").
  - **AI-assisted suggestions** (if configured): the AI may propose *search queries* and resource *types* for a concept (e.g., "YouTube search: 'python nested loops visual explanation beginner'"), rendered as search links. These are clearly labelled as searches, never presented as verified specific resources.
  - Feedback: helpful / not helpful + clarity rating; feeds ranking and the admin review queue.
  - Automated large-scale YouTube quality ranking from captions and transcripts is a **future enhancement** (the data model leaves room for it: `provider_name`, `review_status`).
- **Endpoints**: `GET/POST /api/resources`, `GET/PUT/DELETE /api/resources/{id}`, `POST /api/resources/{id}/links`, `DELETE /api/resources/{id}/links/{linkId}`, `GET /api/resources/recommendations?conceptId=&goalId=`, `POST /api/resources/{id}/feedback`.
- **AC**: CRUD and linking work with ownership; recommendations include reasons; no fabricated URLs in the seed (each seed entry needs a `verified_by_author_note`); feedback changes ranking (unit test).

### M.18 Daily streaks, XP, badges and missions

- **Qualifying day** (user's timezone): ≥ 1 *meaningful* action: a correct lesson check answer, ≥ 3 graded practice attempts, a written answer submitted, a roadmap item completed with evidence, a retention check, a project milestone submitted, or a gap remediation step. Opening the app, opening a lesson, or watching a video does **not** count (confirmed).
- **Flexibility**: up to 2 planned rest days per week (chosen in settings) don't break the streak. Earn 1 streak freeze per 7 qualified days (hold max 2), applied automatically on a missed day. Repair: if broken, complete a "comeback mission" within 48 hours to restore it (once per 30 days). Tone is always encouraging; no guilt-based messages (confirmed).
- **XP awards** (server-side, idempotent via the `xp_ledger` unique key):
  - correct practice answer: 5 × difficulty factor (1.0–2.0); no XP for re-answering the same question within 24 hours
  - improvement (correct on a concept after earlier mistakes): +10
  - weak-topic revision completed: +10
  - concept → DEMONSTRATED: +25; → MASTERED: +50
  - assessment/quiz completed: +20; written answer submitted: +15; mock exam completed: +40
  - project milestone: +40; goal completed: +100
  - daily cap of 300 XP from practice items (prevents grinding)
- **Badges** (~12, seeded with JSON criteria evaluated on events): e.g., First Step (first evidence), Gap Closer (first gap remediated), Comeback (streak repaired), Deep Diver (5 concepts DEMONSTRATED), Exam Ready Planner (followed ≥ 80% of an exam plan), Builder (first project milestone), Curious Mind (5 explore items completed), Steady Learner (14-day streak), Both Worlds (activity in both sections in one week), Retention Pro (5 retention checks passed), Written Warrior (10 written answers), Debugger (fixed a failing coding solution).
- **Daily missions**: 3 per day, generated from MUST / SHOULD / EXPLORE, sized to the student's available time, with only meaningful targets ("Complete today's 2 planned Unit 3 sessions", "Revise 1 weak topic", "Optional: explore one new idea"). **Weekly goal**: a target in minutes/items set by the student.
- **Notifications**: in-app only in the first release, positively framed, respecting quiet hours, with at most one gentle reminder banner per day. No push/email (documented as future).
- **AC**: unit tests for qualifying-day logic, rest days, freezes, repair, timezone day boundaries (e.g., 11:30 pm IST), XP idempotency, the daily cap, and no XP for non-learning actions.

### M.19 Central student intelligence and dashboard

**`NextActivityService`** gathers candidates — due/overdue exam-plan items, upcoming academic deadlines, due revisions, active gap remediations, NEEDS_PRACTICE concepts, the next skill-roadmap items, project milestones, explore items — and scores each:
`score = urgency (deadline/exam proximity) × importance (marks weight or goal priority) × need (1 − readiness/mastery) × studentPreference`, then assigns lanes:
- **MUST DO**: important academic activities and urgent requirements (today's exam-plan items, deadlines within 3 days).
- **SHOULD DO**: revision, practice, weak topics, knowledge gaps.
- **EXPLORE**: optional skill development, curiosity, independent learning.

**Balance rule (confirmed intent)**: when an exam is ≤ 7 days away, academic items get priority (≥ 70% of MUST/SHOULD), but at least one skill item stays visible (EXPLORE or SHOULD) unless the student paused skills. The `section_balance` preference shifts the default split. Students can pin, snooze, skip, or reorder items, and change priorities.

**Dashboard layout (answers the four questions)**:
1. *What should I do next?*: a hero "Next up" card (one recommended activity with reason and estimated time, plus a Start button) and the three lanes (max 3 items each, "See all" for more).
2. *How am I progressing?*: two compact progress widgets: College (exam readiness for the next exam + concepts demonstrated) and Skills (active goal progress + projected completion).
3. *What's coming up?*: the next 14 days (exams, deadlines), max 5 rows.
4. *What can I explore?*: the EXPLORE lane.
Plus: section switcher (College Learning / My Skill Development), streak and XP chip, today's missions (collapsible), companion launcher, recent activity (collapsed on mobile). Detailed resources, syllabus, PYQs, maps and analytics live on their own pages (confirmed: avoid overloading home).

- **Endpoint**: `GET /api/dashboard` (one aggregated, efficient call; target < 300 ms on seeded data), `POST /api/dashboard/items/{ref}/pin|snooze|skip`.
- **AC**: correct lanes for fixture scenarios (exam in 3 days; no exam; skills paused) in unit tests; the dashboard renders loading, empty, error and full states; each item has a reason; actions persist.

### M.20 Learning progress intelligence (Progress page)

- Per section: concepts by state (bar), mastery trend over time, retention-check pass rate, gaps found and resolved, exam readiness history per exam, practice accuracy by question type, written-answer criterion strengths/weaknesses, time-on-plan adherence (planned vs done).
- Separate tabs for College and Skills; never combine academic mastery with skill mastery into one number.
- Insights in plain language ("You understand Loops but struggle to apply them — try 3 guided exercises").
- **AC**: numbers match the underlying records (integration test on seeded fixtures); charts have text alternatives/tables.

### M.21 College ↔ skill connections

- Seeded `concept_connections` (e.g., Financial Accounting → Advanced Excel, Financial Modelling, Data Analytics, Python for Finance; Statistics → Data Analytics; Programming in C → Python).
- With AI: suggest connections for the student's subjects (FAST model, stored as suggestions).
- Shown as optional "Connect your learning" cards in EXPLORE and on subject pages: "Your Financial Accounting topics connect to Financial Modelling — explore a skill track?"
- Records stay separate (confirmed). A skill-track concept never updates an academic concept's mastery or vice versa.
- **AC**: suggestions appear for a seeded B.Com demo profile; the mastery tables remain separate (test).

### M.22 Settings, privacy and admin

- **Settings**: Profile; Learning preferences (time per weekday, rest days, style, visuals, language, section balance, pause skills); Companion; Appearance (light/dark/system, reduced motion, text size); Notifications (in-app reminders on/off, quiet hours); Data & privacy (privacy notice, AI data notice, download my data, delete my account); Connections status (read-only view of `/api/system/status`: AI, code runner, storage, with links to README sections).
- **Admin console** (role ADMIN; simple, functional): verification queue (catalogue entries, curriculum share requests → approve shared / verify official / reject with notes), content reports (lessons/questions/resources), curated resource management, AI usage and estimated cost by feature/day, user count (no browsing of student content).
- **AC**: data export downloads a JSON zip of only that user's data; deletion removes rows and files (verified by a test); admin endpoints return 403 for students.

### M.23 Future enhancements (document now, build later — do NOT implement)

Keep these in `docs/FUTURE_ENHANCEMENTS.md`, each with a short description, the first-release foundation it builds on, and prerequisites. Show them in the app on a single "Coming later" page (and as disabled, labelled entries where natural, e.g., "Photo answer upload — coming later"). Never present them as working.

- **Advanced AI Companion**: fully customisable 3D avatar; advanced appearance editor; animated speaking avatar; voice conversations; advanced voice personalities; sophisticated avatar interactions.
- **Advanced AI Learning Studio**: dynamically generated advanced simulations; complex interactive experiments; advanced 3D visualisations; highly sophisticated AI-generated lessons; extensive subject-specific simulation libraries.
- **Advanced Adaptive Intelligence**: ML-based adaptive algorithms; advanced predictive learning analytics; sophisticated retention prediction; large-scale personalised learning models.
- **Advanced Assessment**: reliable handwritten-answer recognition from photographs; advanced handwriting evaluation; more sophisticated automated grading; advanced examination simulation. (Also: OCR for scanned syllabus PDFs.)
- **Advanced Resource Intelligence**: automated large-scale YouTube quality ranking; advanced resource evaluation; extensive verified resource databases; automatic content-quality monitoring.
- **Advanced Motivation**: custom reward marketplace; collectible avatar accessories; advanced achievements and reward systems; complex learning competitions.
- **Advanced Ecosystem**: authorised college ERP integrations; automated academic-information synchronisation; peer-learning communities; study groups; faculty collaboration; advanced career guidance; certifications and skill portfolios; comprehensive expansion across universities and programmes; advanced multilingual voice tutoring.
- **Additional items identified during engineering** (labelled as such): push/email notifications; full offline mode for lessons; under-18 support with verifiable parental consent; separate Curiosity Engine.

### M.24 Seed content (so the app is genuinely useful on day one, even without AI)

Seed in `resources/seed/` as JSON, loaded idempotently:
1. **Skill track "Python Fundamentals"** (curated, fully authored): concepts with a prerequisite graph: Variables & Data Types → Operators & Expressions → Input/Output → Conditional Statements → Loops (for/while) → Nested Loops → Lists → Strings → Functions → Dictionaries → Error Handling → File Handling. For **at least 8 of these** (including Conditionals, Loops and Nested Loops — needed for the gap-detection demo): a full curated lesson (hook, explanation, visual, worked example, check question, common mistakes, summary) and **≥ 6 questions** across ≥ 2 types (including ≥ 1 application item and ≥ 1 coding exercise with tests). The remaining concepts have summaries and ≥ 3 questions. One project with 3 milestones ("Build a student expense tracker").
2. **Skill track "Excel for Finance (starter)"**: 5–6 concepts with short curated lessons and numerical/scenario questions (connects to B.Com).
3. **Skill track catalogue entries** for the other categories with descriptions and **no fake lessons**: they use AI generation or the manual builder.
4. **Badges** (M.18), **curated resources** (M.17 rules), **concept connections** (M.21), **curiosity hooks** for seeded concepts.
5. **Demo profile only** (`SPRING_PROFILES_ACTIVE=dev,demo` or `APP_DEMO_DATA=true`): "Demo University — B.Com Semester 1 (SAMPLE DATA — not a real curriculum)" with 2 subjects (Financial Accounting I in PREREQUISITE_GRAPH mode with ≥ 6 topics, journal-entry questions and 2 curated lessons; Principles of Management in COVERAGE mode with ≥ 6 topics and written-answer questions with rubrics), a sample calendar, an internal exam 20 days from first login, marks distribution, and 10 sample "previous-year-style" questions clearly labelled `SAMPLE`. Plus a demo student account `demo@smartstudy.local` whose password comes from `APP_DEMO_PASSWORD` (no default password in code).
All seeded educational content must be accurate. Write it carefully and review it yourself.

### M.25 API conventions and contract

- Base path `/api`; JSON; `camelCase`; ISO-8601 dates (`date` for academic dates, `timestamptz` → ISO instant for events).
- Errors: RFC 7807 `ProblemDetail` with `type`, `title`, `status`, `detail`, `code` (stable machine code, e.g., `AI_NOT_CONFIGURED`, `AI_BUDGET_EXCEEDED`, `VALIDATION_FAILED`, `NOT_FOUND`, `CONFLICT_VERSION`, `UPLOAD_TYPE_REJECTED`), `errors[]` for field errors, and `traceId`.
- Paging: `?page=0&size=20&sort=createdAt,desc` → `{items, page, size, totalItems, totalPages}`.
- Long-running jobs: `202 Accepted` + `{jobId, status}`; poll `GET …/jobs/{id}`.
- Versioned updates: send `version`; a mismatch → 409 `CONFLICT_VERSION`.
- Full endpoint groups: `/api/auth`, `/api/me` (profile, preferences), `/api/system/status`, `/api/catalog`, `/api/academic/{profiles,curricula,subjects,units,documents,events,exams,marks}`, `/api/questions`, `/api/practice` (`POST /sessions`, `POST /sessions/{id}/attempts`, `POST /attempts/{id}/hint`, `POST /attempts/{id}/solution`, `GET /sessions/{id}/result`), `/api/written-answers`, `/api/studio`, `/api/knowledge-map`, `/api/concepts`, `/api/gaps`, `/api/skills/{tracks,goals,projects}`, `/api/roadmaps`, `/api/resources`, `/api/companion`, `/api/dashboard`, `/api/progress`, `/api/motivation/{streak,xp,badges,missions,weekly-goal,rest-days}`, `/api/content-reports`, `/api/me/export`, `/api/me` (DELETE), `/api/admin/**`.
- Document every endpoint with springdoc annotations. Export the OpenAPI JSON to `docs/api/openapi.json` at the checkpoint. Write `docs/API.md` with a human-readable overview and example requests/responses for the main flows.

---

## PART E — FRONTEND ARCHITECTURE AND UI/UX

### E.1 Frontend structure

```
frontend/src/
├── main.tsx, App.tsx
├── app/            router.tsx (lazy routes), providers.tsx (QueryClient, Theme, Auth), RequireAuth, RequireAdmin
├── design-system/  tokens.css, global.css, typography.css,
│                   components/ (Button, IconButton, Card, Badge, StatusChip, VerificationBadge, OriginBadge,
│                   ProgressBar, ProgressRing, Tabs, Dialog, Sheet, Drawer, Tooltip, Toast, Field, TextInput,
│                   Select, Combobox, Checkbox, Switch, Slider, Skeleton, EmptyState, ErrorState,
│                   ComingLaterBadge, Avatar, Stepper, Timeline, Kbd)
├── lib/            api/ (client.ts with CSRF + error normalisation, endpoints per feature, types.ts),
│                   format/ (dates in user timezone, numbers), a11y/, hooks/
├── features/
│   ├── auth/ onboarding/ dashboard/ college/ (profile, documents, review, syllabus, calendar, exams, planner,
│   │   questions, written) skills/ (explore, goals, roadmap, projects) studio/ (lesson renderer + blocks,
│   │   lesson controls) practice/ (session runner, question renderers per type, results) coding/
│   │   knowledge-map/ gaps/ resources/ companion/ progress/ motivation/ settings/ admin/ coming-later/
└── test/           setup.ts, msw handlers, test utils
```

Rules: React holds no business rules (it displays what the API decides: states, lanes, XP, plan changes). Shared types mirror the API DTOs (write them in `lib/api/types.ts`; generating them from OpenAPI is optional). Every data view handles **loading (skeletons), empty (helpful EmptyState with a next action), error (ErrorState with retry and plain-language message)** states. Forms use controlled components with client-side validation that mirrors (never replaces) server validation.

### E.2 Routes

Public: `/` (a simple, attractive landing page with sign-in/sign-up), `/login`, `/register`.
Authenticated (`/app`): `/app` (dashboard), `/app/onboarding`, `/app/college`, `/app/college/setup`, `/app/college/documents`, `/app/college/documents/:id/review`, `/app/college/subjects/:subjectId`, `/app/college/calendar`, `/app/college/exams`, `/app/college/exams/:examId` (plan + readiness), `/app/college/questions`, `/app/college/map/:subjectId`, `/app/skills`, `/app/skills/explore`, `/app/skills/goals/new`, `/app/skills/goals/:goalId` (roadmap, map, projects), `/app/learn/:conceptId` (Studio), `/app/practice/:sessionId`, `/app/practice/:sessionId/result`, `/app/gaps/:diagnosisId`, `/app/resources`, `/app/progress`, `/app/achievements`, `/app/settings/*`, `/app/coming-later`, `/app/help` (how the app works + connection status), `/admin/*`.
A 404 page and an error boundary page with "Go to dashboard".

### E.3 Visual design system

**Direction (confirmed)**: a premium, calm, professional academic environment: modern and welcoming, not boring, not flashy. It must not look like a generic admin dashboard or a college ERP.

**Tokens** (`tokens.css`, light and dark):
- Neutrals: canvas `#F7F7F5` (light) / `#0F1115` (dark); surface `#FFFFFF` / `#171A21`; surface-subtle `#F1F2F4` / `#1E222B`; border `#E4E6EA` / `#2A2F3A`; text-primary `#1B1F27` / `#E9ECF1`; text-secondary `#5B6372` / `#A3ABB8`.
- Brand primary "Study Blue" `#3557D6` (dark: `#7D97FF`) — actions and focus.
- Section accents (subtle, used for section headers, icons and chips only): **College** indigo `#4C4FD8`, **Skills** teal `#0E8A7E`. The two journeys are recognisable at a glance without clashing.
- Semantic: success/mastery sage `#2F9E6E`; attention amber `#C47A12`; error coral `#D64545` (sparingly); info `#2B7BC0`.
- Knowledge-state palette (each always paired with an icon + label): Not Started (neutral grey), Upcoming (slate), Currently Learning (blue), Needs Practice (amber), Needs Revision (orange-amber), Demonstrated Understanding (teal-green), Mastered (deep sage with a star icon).
- Verify **WCAG 2.2 AA** contrast for all text/background pairs in both themes. Adjust the values above if any pair fails, and record the final values in `docs/UI_DESIGN_SYSTEM.md`.
- Typography: Inter for UI (scale 12 / 14 / 16 / 18 / 20 / 24 / 30 / 36; body 16 px, line-height 1.6 for lesson text); Source Serif 4 optional for long lesson reading (a toggle in Appearance); JetBrains Mono for code. Max reading width ~70 characters in lessons.
- Spacing: 4 px base, 8-point rhythm. Radius: 8 (controls), 12 (cards), 16 (sheets). Shadows: two subtle elevations only.
- Motion: 150–250 ms ease-out transitions for hover, sheet open and progress fill. Celebrate small wins subtly (e.g., a brief checkmark animation and XP count-up). Everything respects `prefers-reduced-motion` and the in-app reduced-motion setting. No auto-playing animations, no confetti storms, no heavy gradients.
- Illustrations: a small set of **original**, simple line-style SVG illustrations for empty states and onboarding (draw them yourself; no copyrighted characters, logos or brand art).

**Layout**:
- Desktop (≥ 1024 px): left sidebar (Dashboard, College Learning, My Skills, Knowledge Maps, Resources, Progress, Achievements, Settings), with the top bar holding the section switcher, streak/XP chip and profile menu. Content max-width ~1200 px.
- Tablet (768–1023 px): collapsible sidebar.
- Mobile (< 768 px): bottom navigation with 5 items (Home, College, Skills, Progress, Companion), and secondary items in a "More" sheet. Touch targets ≥ 44 px. The companion opens as a bottom sheet.
- Test at 360×800, 390×844, 768×1024, 1280×800 and 1440×900.

**Key screens (design them deliberately)**:
- **Dashboard**: as in M.19, calm hierarchy, generous whitespace, one primary call to action.
- **College overview**: semester header (programme, semester, verification badge), subject cards (progress ring, next exam chip), upcoming exams strip, quick links (Documents, Calendar, PYQs).
- **Subject page**: units accordion → topics with state chips. Tabs: Topics · Map/Coverage · Questions · Resources · Exams.
- **Document review**: a two-column (desktop) or stacked (mobile) review of extracted fields vs source excerpts, with "Please check" highlights and a sticky Confirm bar.
- **Exam plan**: day-by-day timeline cards, today highlighted, mode switcher, readiness gauge (labelled as an estimate), "Why this plan?" and change notices.
- **Skills home**: active goals with roadmap progress and projected completion, the explore categories grid, and the "Add my own subject" card.
- **Studio (lesson)**: concept header (state chip, prerequisites chips, estimated time), readable column of blocks, lesson-control chips (Simpler / More detail / Example / Visual / Step-by-step / Advanced / More practice), progress dots, the companion side panel on desktop, a sticky bottom action bar on mobile.
- **Practice runner**: one question per screen on mobile, a clear answer area, a hint button with a counter, Submit, feedback panel (correct/incorrect + why + mistake type in friendly words + "Try similar").
- **Knowledge map**: graph/list toggle, state legend, a node click opens a side sheet (state, why, Learn/Practice buttons).
- **Companion**: avatar + name header, personality-consistent greeting, message list, context chip ("Talking about: Nested Loops"), quick-action chips, input with send.
- **Achievements**: streak calendar (with rest days and freezes shown), XP history, badges grid (earned and locked, with their criteria).

**Usability (confirmed)**: understandable without technical knowledge; progressive disclosure for advanced options; never too many options on one screen; both sections reachable in one tap from anywhere; keyboard navigation throughout with visible focus rings; semantic HTML and ARIA where needed; every chart has a text summary; forms have labels and helpful errors.

**Performance and low connectivity**: initial JS bundle ≤ 250 KB gzipped (measure with `vite build` + a size report, and record the number); lazy-load heavy modules (Mermaid, KaTeX, React Flow, Recharts, CodeMirror); TanStack Query caching with sensible `staleTime`; retries with backoff on network errors and an "You're offline — we'll retry" banner; image assets as optimised SVG; server responses compressed (gzip enabled in Spring). Basic PWA app-shell caching is optional: include it only if it doesn't destabilise the build, otherwise list it under future work.

---

## PART T — TESTING AND QUALITY ASSURANCE

Don't finish just because the app starts. Write tests alongside each feature, and run the full suite at every checkpoint.

### T.1 Backend
- **Unit tests** (JUnit 5 + Mockito + AssertJ, fixed `Clock`): mastery engine (all rules in M.13), error classifier, adaptation rules, dependency graph (cycle detection, topo sort, frontier), gap diagnosis selection, exam planner (fit, reserve, triage, prerequisites first, replan stability, reasons), readiness calculation, every question evaluator, XP rules (idempotency, cap, no XP for non-learning actions), streak rules (rest days, freezes, repair, timezone boundaries), NextActivityService lanes and balance rule, curriculum matching, rubric validation, ContextBuilder data scoping, AI structured-output parsing and repair, PromptBuilder, upload validation (magic bytes).
- **Repository integration tests** (Testcontainers PostgreSQL + Flyway): CRUD for each repository, user-scoped queries, optimistic locking conflict, transaction rollback on the extraction confirmation failure path, jsonb round-trips.
- **Controller/API tests** (MockMvc + Spring Security Test): validation errors → ProblemDetail shape; 401 when unauthenticated; 403 for admin endpoints as a student; **cross-user 404 tests for every owned resource type**; CSRF required on state-changing requests.
- **Authentication tests**: register, login success/failure, rate limiting, logout invalidates the session, session persists in DB.
- **Exception-handling tests**: each custom exception maps to the right status/code.
- **AI layer tests**: `StubAiProvider` (test profile only) for success, invalid JSON → repair → fallback, timeout → `AI_TIMEOUT`, budget exceeded → `AI_BUDGET_EXCEEDED`, disabled provider → `AI_NOT_CONFIGURED`. An optional live smoke test runs only when `AI_API_KEY` is present (otherwise reported as *not executed*).
- Coverage: aim for ≥ 80% line coverage on `learning`, `academic.planner`, `assessment`, `motivation` and `intelligence` packages (JaCoCo report). Report the real numbers.

### T.2 Frontend
- Vitest + React Testing Library + MSW: design-system components (accessibility roles, keyboard), form validation (register, academic profile, goal creation, exam form), route guards (redirect to login), dashboard states (loading/empty/error/full), lesson block renderers (each block type, invalid Mermaid fallback), question renderers (each type), companion panel (open/close, disabled-AI notice, streaming rendering), API client (CSRF header, error normalisation).
- Lint and type-check must pass with zero errors.

### T.3 End-to-end (Playwright, against the real backend + real PostgreSQL, AI disabled unless a key is present)
Required flows (the confirmed list, plus key product flows):
1. Register and log in.
2. Create an academic profile.
3. Add academic information (manual subject/unit/topic + exam with portions; and upload a small text-based PDF fixture → manual path or AI path depending on configuration).
4. Create a skill-development goal (curated Python track) with placement check skipped.
5. Create and open learning roadmaps (exam plan generated; skill roadmap visible).
6. Open a lesson and complete practice activities (curated Python Loops lesson + check questions).
7. Submit an assessment (quiz) and see results.
8. Save and retrieve progress (states and XP visible after reload).
9. Open the AI Companion (verify the disabled notice without a key; with a key, send a message and receive a response).
10. Log out and log in again → everything persists.
11. Knowledge-gap flow: fail Nested Loops questions → diagnosis → remediation → return.
12. Cross-user isolation: user B cannot open user A's document URL (sees 404 page).
13. Streak/XP: a meaningful action increments the day's activity; opening a lesson alone does not.
- Responsive checks: run key pages at 360×800, 768×1024 and 1440×900. Save screenshots to `frontend/e2e/screenshots/`. Fix overflow, overlap or cut-off text.
- Accessibility: `@axe-core/playwright` on dashboard, Studio, practice, settings and companion. Zero serious/critical violations.

### T.4 Test reporting
Write `docs/TEST_REPORT.md`: date, environment (OS, Java, Node, PostgreSQL/Testcontainers), commands run, counts (passed/failed/skipped) per suite **as actually executed**, coverage numbers, the list of tests not executed and why (e.g., no Docker, no AI key, no Judge0), and known issues. Never report a test as passed if it was not run.

---

## PART G — CONFIGURATION, SETUP, DOCUMENTATION AND DEPLOYMENT

### G.0 Configuration and missing credentials

`.env.example` (repository root; copied to `.env` by the person; Spring imports it with `spring.config.import=optional:file:../.env[.properties],optional:file:./.env[.properties]`; docker compose reads it automatically). Values go **without quotes**:

```
# --- Database (required) ---
DB_URL=jdbc:postgresql://localhost:5432/smartstudy
DB_USERNAME=smartstudy
DB_PASSWORD=change_me_locally
POSTGRES_DB=smartstudy
POSTGRES_USER=smartstudy
POSTGRES_PASSWORD=change_me_locally

# --- App ---
SPRING_PROFILES_ACTIVE=dev
APP_BASE_URL=http://localhost:5173
APP_CORS_ORIGINS=http://localhost:5173
APP_ADMIN_EMAIL=
APP_ADMIN_PASSWORD=
APP_DEMO_DATA=false
APP_DEMO_PASSWORD=
STORAGE_DIR=./storage
MAX_UPLOAD_MB=20
SESSION_IDLE_TIMEOUT=8h

# --- AI (optional; app works without it) ---
AI_PROVIDER=none            # none | anthropic | openai
AI_API_KEY=
AI_BASE_URL=                # only for OpenAI-compatible providers
AI_MODEL_PRIMARY=           # e.g. a current Claude Sonnet-class model ID — confirm in provider docs
AI_MODEL_FAST=              # e.g. a current Claude Haiku-class model ID — confirm in provider docs
AI_TIMEOUT_SECONDS=45
AI_DAILY_TOKEN_LIMIT_PER_USER=60000
AI_GLOBAL_DAILY_TOKEN_LIMIT=2000000

# --- Code runner (optional) ---
CODE_RUNNER=none            # none | judge0
JUDGE0_URL=
JUDGE0_API_KEY=
```

Frontend: `frontend/.env.example` contains only `VITE_API_BASE_URL=` (empty = use the dev proxy / same origin). **No secrets in the frontend, ever.**

`GET /api/system/status` (authenticated; summary only for students, details for admins) returns `{database: UP/DOWN + version + latestMigration, ai: CONFIGURED/NOT_CONFIGURED/ERROR + provider + models, codeRunner: ..., storage: WRITABLE/NOT_WRITABLE, demoData: on/off}`. The Help page renders it as a friendly checklist with links to the relevant README sections.

At startup, log a clear, secret-free summary: "Database: connected (PostgreSQL 16.x) · AI: not configured — AI features disabled · Code runner: not configured · Storage: ./storage writable".

### G.1 README.md (beginner-friendly, step by step, Windows + macOS + Linux)

Write it for someone still learning. Explain *what each part is and how the parts connect*, not just commands. Required sections:
1. **What this app is** (one paragraph) and a **"How the pieces connect"** diagram: Browser → React (Vite :5173) → proxy → Spring Boot (:8080) → JDBC/HikariCP → PostgreSQL (:5432), plus AI provider and Judge0 as optional side connections. Explain each arrow in one or two sentences (what travels along it and which file configures it).
2. **Required software and versions**: JDK 21 (Temurin recommended), Maven (or use the bundled `mvnw`), Node.js LTS + npm, PostgreSQL 16+ (or Docker Desktop), Git, optional Docker. For each: how to install on Windows / macOS / Linux, how to verify (`java -version` etc.), and common pitfalls (JAVA_HOME, PATH).
3. **Get the code** (unzip; open the folder in a terminal; PowerShell vs bash notes).
4. **Create the database**: Option A, Docker (`docker compose up -d postgres`); Option B, native PostgreSQL with exact `psql` commands (`CREATE USER …`, `CREATE DATABASE … OWNER …`) and pgAdmin steps for Windows users.
5. **Configure environment variables**: copy `.env.example` to `.env` (with the command for each OS); what every variable means; which are required; why secrets never go in React or git.
6. **Connect Java to the database (JDBC)**: where the settings live (`.env` → `application.yml` → HikariCP → JDBC driver), how Flyway creates tables on first start, how to verify (`/actuator/health` shows `db: UP`; `/api/system/status`; `psql \dt` lists tables).
7. **Configure AI (optional)**: get a key from the provider's console (link to the provider's official site); put it in `.env` (never in chat or code); set the model IDs; restart; verify on the Help page and with a test message; what happens without a key; cost and usage limits.
8. **Configure the code runner (optional)**: Judge0 via `docker compose --profile judge0 up -d` or a hosted endpoint; verify.
9. **Install dependencies and run**: backend (`./mvnw spring-boot:run` / `mvnw.cmd spring-boot:run`), frontend (`npm install`, `npm run dev`), open `http://localhost:5173`. Explain the Vite proxy (`frontend/vite.config.ts`) and how React reaches Java.
10. **First-run walkthrough**: register, onboarding, try the Python track, (optionally) enable demo data.
11. **Check that everything is talking to everything**: a checklist (frontend loads → `/api/system/status` OK → register works → row appears in `users` table → lesson loads → attempt saved).
12. **Run tests** (backend, frontend, e2e) and how to read the results.
13. **Stop and restart** (Ctrl+C, `docker compose stop/start`, data persists in the volume; how to reset the database safely).
14. **Production-style run** (single jar with `-Pprod-bundle`, or `docker-compose.full.yml`).
15. **Troubleshooting** (top 15): port in use (8080/5173/5432), `JAVA_HOME` not set, wrong Java version, `password authentication failed`, `database does not exist`, Flyway checksum mismatch, `.env` not picked up (quotes, location), CORS/CSRF 403 errors, 401 after restart, `npm install` failures, Node version mismatch, PDF extraction "scanned" message, AI 401/429 errors, AI timeouts, Testcontainers needing Docker.
16. **Project structure tour** and links to all docs.

### G.2 Other documentation (in `docs/`)
`MASTER_PROMPT.md` (this file), `PRD.md` (from Phase 0), `DECISIONS.md`, `PROGRESS.md`, `ARCHITECTURE.md` (diagrams, module responsibilities, event flow, request lifecycle), `DATABASE.md` (ER diagram, tables, indexes, ownership rules), `API.md` + `api/openapi.json`, `AI_INTEGRATION.md` (providers, prompts, budgets, privacy, how to switch provider), `CONNECTIONS.md` (a focused, step-by-step guide to every connection the person must configure: DB, JDBC properties, AI credentials, React↔backend, running both, verifying communication; exact file paths, values, and test commands), `UI_DESIGN_SYSTEM.md`, `JAVA_CONCEPTS_MAP.md`, `TESTING.md` + `TEST_REPORT.md`, `SECURITY_PRIVACY.md`, `DEPLOYMENT.md`, `TROUBLESHOOTING.md` (expanded), `FUTURE_ENHANCEMENTS.md`, `PILOT_VALIDATION_PLAN.md` (how to test with real students: cohort, duration, pre/post concept tests, gap-detection accuracy check by a teacher, retention checks, resource usefulness survey, satisfaction, continued use of both sections, AI cost per active student per month, payment-intent questions; which `learning_outcome_events` and admin reports support each metric).

`CLAUDE.md` at the root: a 30–60 line summary of the working rules for future Claude Code sessions (stack, commands, conventions, "read docs/PROGRESS.md first", honesty rules, where things live).

### G.3 Deployment (documented, not executed against any real server)
`docs/DEPLOYMENT.md`: building the single jar; environment variables in production; managed PostgreSQL; HTTPS via a reverse proxy (e.g., Nginx/Caddy) with secure cookies; persistent storage for uploads; backups (`pg_dump` schedule); log retention; setting AI budgets; health checks; an upgrade procedure (Flyway runs automatically; back up first); a simple checklist before inviting pilot students.

---

## PART F — IMPLEMENTATION PHASES, CHECKPOINTS AND ACCEPTANCE CRITERIA

### F.0 Checkpoint procedure (end of every phase)
1. Backend: `./mvnw -q verify` (unit + integration tests). All pass.
2. Frontend: `npm run lint && npm run typecheck && npm run test -- --run && npm run build`. All pass. Record the bundle size.
3. E2E for the flows completed so far (from Phase 2 onward): `npx playwright test`.
4. Manual smoke: start both apps, exercise the phase's features through the UI, check `/api/system/status`.
5. Re-read this phase's acceptance criteria and mark each one ✅/❌ in `docs/PROGRESS.md`, with test counts actually executed.
6. Update affected docs (README sections, API.md, DATABASE.md, DECISIONS.md).
7. `git add -A && git commit -m "phase-N: <summary>"`.
8. Give the person a 5–10 line summary: what works now, how to try it, what's next, anything they need to configure.
Then continue to the next phase, except where a phase says **STOP**.

### Phase 0: Analysis, validation and design (no application code) → **STOP for approval**
Do the "first task" from the original product brief:
1. Confirm you understand the complete vision; map relationships between all features.
2. Check for conflicts between features. At minimum, address these with your resolution:
   - "AI must actually teach" vs "useful without an AI key" → curated seed content + manual tools + honest notices.
   - Exam readiness vs mastery → separate models and displays.
   - Adaptive replanning vs plan stability → the stability rules in M.5.
   - Curiosity vs exam focus → mode-aware curiosity (M.16).
   - Shared academic data reuse vs privacy/copyright → share structured facts only, opt-in, admin verification.
   - Gamification vs genuine learning → evidence-only XP, caps, no guilt.
   - Rich visuals vs low-end phones → lazy loading, budgets, list views.
3. Identify missing essential capabilities. This spec already adds: admin verification role, content reporting, data export/deletion, age/consent handling, AI budgets and usage logging, system status page, learning-outcome instrumentation, manual-entry fallbacks, scanned-PDF handling. Add anything else you find, labelled as a recommendation.
4. Identify unnecessary complexity and validate the first-release scope. If you believe something should be cut or deferred, write it as a **recommendation awaiting approval**. Do not remove it.
5. Identify dependencies between phases.
6. Identify educational, technical, financial and operational risks. For each: what it is, why it matters, severity (High/Medium/Low), what happens if ignored, recommendation. At minimum: scope vs. reliability; AI teaching accuracy; AI extraction accuracy; AI operating cost; academic data trust and copyright; executing student code safely; mastery inflation and XP gaming; plan churn; privacy (DPDP) and minors; scanned PDFs; mobile performance; prompt injection via uploads; content-authoring effort for curated material; single-developer maintainability.
7. Produce `docs/PRD.md`: a clear, consistent product requirements document integrating this whole specification, organised as **Confirmed product decisions · Engineering defaults · Recommendations awaiting approval · Open questions · Future enhancements**.
8. Produce the design artefacts: `ARCHITECTURE.md`, `DATABASE.md` (full schema as you intend to implement it), `API.md` (endpoint list with request/response shapes for the main flows), `UI_DESIGN_SYSTEM.md` (tokens, components, navigation, wireframe descriptions of key screens).
9. Ask the person the open questions. Include at least:
   - Which AI provider will you use first (Anthropic, an OpenAI-compatible provider, or none for now)?
   - Do you have Docker available (for PostgreSQL/Testcontainers/Judge0)?
   - Which university/college/programme should the demo and the first pilot target? (Real curriculum data must come from their documents; you will not invent it.)
   - Who will act as admin to verify shared academic data?
   - Is English-only UI acceptable for the first release (AI answers can follow the student's language preference)?
   - Approve or adjust the recommendations listed in PRD.md.
**STOP here.** Present a short summary and wait for the person's answers and approval. Record answers in `DECISIONS.md` before Phase 1.

### Phase 1: Product foundation
Scope: repository scaffold (D.3), Maven backend with wrapper, Vite React TS app, docker-compose PostgreSQL, `.env.example`, Flyway baseline (users, preferences, sessions, login attempts, catalogue tables, system tables), JDBC base classes, global exception handling, security (register/login/logout/me, CSRF, sessions, roles, rate limiting, admin bootstrap), user profile and preferences, `/api/system/status`, design system (tokens, core components, light/dark), app shell (sidebar/bottom nav, section switcher), landing/login/register/onboarding, a dashboard with real (initially empty) aggregated data and honest empty states, College Learning and My Skill Development entry pages with real next actions, Settings (profile, preferences, appearance), Coming-later page, Help page, persistent learning-record tables used by later phases, `CLAUDE.md`, the first README draft, `scripts/check-env.*`.
AC: the full register → onboarding → dashboard → logout → login journey works through React → Java → JDBC → PostgreSQL; the session survives a backend restart; protected routes and APIs are guarded; system status shows DB UP and AI NOT_CONFIGURED honestly; light/dark themes and mobile layout work; no dead buttons; tests for auth, security, exception mapping and repositories pass.

### Phase 2: Academic intelligence + skill-development foundations
Scope: M.2, M.3, M.4, M.5 (planner using current mastery states, which will be mostly NOT_STARTED at this point), M.6 (bank, manual import, extraction path, patterns), M.8 (goals, curated tracks, manual roadmap builder, track roadmaps), M.9 (projects/milestones data and UI), storage service, async job infrastructure, seed loader with Python and Excel tracks (content can be completed in Phase 4, but the structures and concept graphs load now), demo-profile data. *(Skill goals are deliberately included here, alongside the academic work, so both sections stay functional from early on, as the confirmed requirements state. Record this in DECISIONS.md.)*
AC: M.2–M.6 and M.8–M.9 acceptance criteria that don't depend on AI pass; manual and upload paths work; exam plan generates, triages and replans with reasons; skill goal + roadmap from a curated track works; cross-user isolation tests for all new resources pass.

### Phase 3: Personal AI Companion and AI tutor
Scope: D.9 AI layer (providers, gateway, budgets, logging, structured outputs, prompt templates), M.15 (settings, avatars, panel, context builder, tutor policy, streaming, actions, disabled-AI mode), AI-assisted paths for extraction (M.3), PYQ concept mapping (M.6), custom-goal roadmap generation (M.8), connection suggestions (M.21).
AC: the app is fully usable with `AI_PROVIDER=none`; with a key, chat streams, context is correct and scoped, budgets enforce, extraction drafts appear for review; all AI tests pass with the stub; the optional live smoke test is run if a key is present and otherwise reported as not executed.

### Phase 4: AI Learning Studio
Scope: M.10 (block renderer, curated lessons, AI lessons with caching, teaching strategies, lesson controls), M.11 (editor, runner abstraction, review/self-check fallback), M.12 (sessions, evaluators, hints, solutions, mistake analysis, quizzes, mock exams), M.7 (written-answer feedback), M.16 (hooks), completion of the curated seed content (M.24).
AC: a student can learn a curated Python concept end to end on mobile and desktop; all question types work; written-answer feedback works with and without AI with correct labels; coding practice is honest about execution; attempts persist and emit events.

### Phase 5: Adaptive learning intelligence
Scope: M.13 (evidence, classifier, state machine, spaced review, adaptation rules, transparency, student overrides), M.14 (graph service, knowledge maps both domains, coverage mode, gap diagnosis flow), integration with the planner (replan triggers from mastery changes, readiness), roadmap adaptivity for skills (projected completion), M.20 (progress page).
AC: all M.13/M.14 unit tests pass; e2e gap flow passes; maps show correct states; plan reacts to "learned faster" / "took longer" with recorded reasons; the progress page numbers match records.

### Phase 6: Motivation, resources and central intelligence
Scope: M.17 (organiser, curated catalogue, recommendations with reasons, AI search suggestions, feedback), M.18 (streaks, XP, badges, missions, weekly goals, in-app reminders), M.19 (NextActivityService, lanes, balance rule, pin/snooze/skip, final dashboard), M.21 (connections UI), M.22 (settings completion, data export/delete, admin console).
AC: all listed module ACs pass; the dashboard answers the four questions with real data for the demo student; no XP or streak credit for non-learning actions (tests).

### Phase 7: Hardening, testing and refinement
Scope: complete Part T; fix every failure; security review against D.8 (write findings and fixes in `SECURITY_PRIVACY.md`); accessibility and responsive passes with screenshots; performance (dashboard API < 300 ms on seeded data, bundle budget); review all seeded content for accuracy; scan the UI for any dead control or unlabelled future feature; finish all documentation (G.1, G.2, G.3); prepare `PILOT_VALIDATION_PLAN.md` (real-student testing is done by the person afterwards; you cannot do it, and you must say so).
AC: all suites green as executed; `TEST_REPORT.md` complete and honest; README walkthrough verified by following it yourself from a clean clone where the environment allows (fresh DB, `.env` from example).

### Phase 8: Packaging, verification and delivery
Follow Part Z exactly.

---

## PART Z — FINAL ZIP DELIVERY

1. Create `scripts/package-release.sh` and `scripts/package-release.ps1`. They build `dist/smart-study-organizer-v1.0.0-source.zip` (the `dist/` folder sits outside the archived content) containing: `backend/` (source, pom, wrapper, resources, migrations, seeds, prompts, tests), `frontend/` (source, configs, public assets, e2e tests), `docs/`, `scripts/`, `README.md`, `CLAUDE.md`, `.env.example`, `frontend/.env.example`, `docker-compose*.yml`, `.gitignore`.
   **Exclude**: `node_modules/`, `target/`, `frontend/dist/`, `.git/`, `.env` (any real env file), `storage/`, logs, IDE folders, Playwright reports/traces (keep the responsive screenshots folder), OS junk files.
2. **Verify the ZIP**:
   - It exists and its size is reasonable (report it).
   - `unzip -l` (or PowerShell `Expand-Archive` into a temp folder): confirm the key paths exist (`backend/pom.xml`, `backend/mvnw`, `backend/src/main/java/com/smartstudy/SmartStudyApplication.java`, `backend/src/main/resources/db/migration/V1__baseline.sql`, `frontend/package.json`, `frontend/src/main.tsx`, `README.md`, `.env.example`, `docs/CONNECTIONS.md`, `docs/TEST_REPORT.md`).
   - Secret scan: no `.env`, no strings that look like API keys (`sk-`, `sk-ant-`, long base64 tokens), no real passwords.
   - Excluded folders are absent.
   - **Build from the extracted copy** in a temporary directory: `./mvnw -q -DskipTests package` and `npm ci && npm run build`. Report the results. If the environment can't do this, say so and explain why.
3. **Final message to the person**:
   - The **absolute path** to the ZIP on their machine (Claude Code runs locally, so that path is how they get the file). If your environment offers a file-delivery or download mechanism, use it as well. **Never invent a download URL.**
   - What was built (by section and shared ecosystem), in a short list.
   - Test results as actually executed (counts per suite), and what was not executed and why.
   - **Everything they must configure manually**, as a numbered checklist pointing to `docs/CONNECTIONS.md` sections: database credentials, `.env` creation, AI key + model IDs (optional), Judge0 (optional), admin account bootstrap (optional), demo data (optional).
   - How to start it in 5 commands.
   - Known limitations and where future enhancements are documented.
   - Recommended next step: run the pilot described in `PILOT_VALIDATION_PLAN.md`.

---

## DEFINITION OF DONE (verify every line before declaring completion)

- [ ] Both College Learning and My Skill Development are functional, valuable and reachable in one tap; neither is a placeholder.
- [ ] One shared companion/tutor/adaptive engine/Studio serves both sections; academic and skill records remain separate.
- [ ] All core business logic is in Java (Spring Boot); data access uses Spring JDBC with parameterised queries; no JPA; PostgreSQL stores everything; Flyway migrations create the schema.
- [ ] React communicates only through the REST API; no business rules or secrets in the frontend.
- [ ] Every first-release feature in B.3 works end to end; every future enhancement is documented and labelled "Coming later", never faked.
- [ ] Mastery is evidence-based (one quiz can never yield MASTERED); exam readiness is shown separately from mastery.
- [ ] Academic data always shows source, version and verification status; nothing uncertain is presented as official; private documents never auto-share.
- [ ] The app is useful with no AI key; with a key, AI features work through the Java gateway with budgets, logging and validated outputs.
- [ ] Student code is never executed on the application server.
- [ ] Cross-user access is impossible (tested); data export and deletion work.
- [ ] UI is calm, professional, engaging, accessible (AA, keyboard), responsive at 360 px–1440 px, with loading/empty/error states everywhere, and no dead buttons.
- [ ] Tests written and executed; `TEST_REPORT.md` is honest.
- [ ] README and CONNECTIONS.md let a beginner set up, connect, verify and troubleshoot every part.
- [ ] The verified ZIP exists, excludes generated folders and secrets, builds from the extracted copy (or the limitation is documented), and its real path is reported.

**Final expectation:** a complete, working, Java-based full-stack learning application, with a React frontend, a Java Spring Boot backend, real JDBC + PostgreSQL persistence, properly integrated features across both learning journeys, a clean and attractive professional study interface, honest tests, beginner-friendly setup and connection guidance, and the entire source delivered in a verified ZIP. Preserve the product vision throughout: **help every student succeed academically, develop valuable skills, overcome learning difficulties and become genuinely excited about learning.**

**Begin now with the inspection steps in A.2, then Phase 0.**
