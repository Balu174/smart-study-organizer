# Decisions Log

This file records every decision, using the four categories from MASTER_PROMPT.md A.4.
Approved decisions are binding for all future sessions.

Legend: ✅ confirmed · ⚙️ engineering default (may be overridden) · ❓ awaiting approval · 🔮 future

---

## 1. Confirmed product decisions (from the specification)

These are taken directly from `docs/MASTER_PROMPT.md` and are implemented as written. The full list lives in
`docs/PRD.md` §2. The most important ones:

| ID | Decision | Source |
|---|---|---|
| C-01 | Two functional learning sections (College Learning, My Skill Development) from release 1 | B.2, C.2 |
| C-02 | One shared AI ecosystem (one companion/tutor, one adaptive engine, one Studio) | B.2, C.3 |
| C-03 | Academic and skill records (goals, roadmaps, maps, mastery) are kept separate | B.2, M.14, M.21 |
| C-04 | Mastery is evidence-based; one quiz can never produce MASTERED | C.7, M.13 |
| C-05 | Exam readiness is a separate model and display from mastery | M.5 |
| C-06 | Academic data always shows source, version and verification status | C.8, M.2, M.3 |
| C-07 | Uploaded documents are always private; only structured facts may be shared, opt-in, admin-verified | M.3 |
| C-08 | Curriculum reuse only on an exact match of institution/university + programme + regulation + semester + academic year/version | M.2 |
| C-09 | Nothing extracted by AI becomes a record without student confirmation | M.3, D.8 |
| C-10 | App is useful without an AI key; no fake AI output outside the `test` profile | A.5, D.9 |
| C-11 | Student code never runs on the app server (Judge0 only, or not executed) | D.1, M.11 |
| C-12 | XP/streaks only for meaningful learning actions; no guilt-based messaging | M.18, C.14 |
| C-13 | Never invent URLs, academic data, dates or rules; demo data is clearly labelled SAMPLE | A.5 |
| C-14 | Java Spring Boot holds all business logic; React holds none; Spring JDBC (no JPA); PostgreSQL stores everything | C.17–C.20 |
| C-15 | Registration requires 18+ confirmation; under-18 support is a future item | D.8 |
| C-16 | Skill goals are built in Phase 2 alongside academic work so both sections are functional early | F, Phase 2 |
| C-17 | Future enhancements (M.23) are documented and shown only as "Coming later" | M.23 |

---

## 2. Engineering defaults ⚙️

| ID | Decision | Reason |
|---|---|---|
| E-01 | **Java 21** (21.0.13 installed) | Required LTS minimum; it is what this environment has. |
| E-02 | **Spring Boot 4.2.0** — latest stable on Maven Central on 2026-12-05 (checked `maven-metadata.xml`), supports Java 17+ so Java 21 is fine | Spec requires the latest stable release that supports Java 21. All Spring deps come from the Boot BOM. If a required library (e.g. springdoc) proves incompatible in Phase 1, fall back to the newest compatible 4.x and record it here. |
| E-03 | **springdoc-openapi 3.x** (3.2.1 latest) | The 3.x line targets Spring Boot 4 / Spring Framework 7. |
| E-04 | **Flyway** for migrations (version from Boot BOM) | Flyway runs plain SQL over JDBC, so it fits the "JDBC, no ORM" rule and is easy for a beginner to read. |
| E-05 | **Testcontainers** (PostgreSQL 16 image) for integration tests; fallback to local PostgreSQL via `TEST_DB_*` | Docker daemon starts and pulls images in this environment (verified 2026-12-05). Fallback keeps tests runnable on machines without Docker. |
| E-06 | **PostgreSQL 16+** | Spec preference; uses jsonb, gen_random_uuid(), partial indexes, timestamptz. |
| E-07 | **Server-side sessions** (Spring Session JDBC), cookie `HttpOnly`, `SameSite=Lax`, `Secure` in prod | For a same-origin SPA, cookie sessions are simpler and safer than storing JWTs in the browser, and they survive restarts because they live in PostgreSQL. |
| E-08 | **CSRF** via cookie token repository + SPA handler; Axios sends `X-XSRF-TOKEN` | Current Spring Security SPA recommendation. |
| E-09 | **BCrypt strength 12** behind `DelegatingPasswordEncoder` | Standard, well supported; delegating encoder lets us upgrade later. |
| E-10 | **React 18+ / TypeScript / Vite**, TanStack Query, React Router data router, Zustand only for UI state | Spec. |
| E-11 | **CSS Modules + CSS custom-property tokens**, Radix primitives, lucide icons | Lightweight, readable, accessible. |
| E-12 | **Lazy-loaded heavy modules**: Mermaid, KaTeX, React Flow + dagre, Recharts, CodeMirror 6 | Keeps the initial bundle ≤ 250 KB gzipped for low-end phones. |
| E-13 | **Self-hosted fonts** via @fontsource (Inter, Source Serif 4, JetBrains Mono) | No external CDN: privacy and slow connections. |
| E-14 | **AI provider-agnostic** `AiProvider` interface: Anthropic Messages API + OpenAI-compatible Chat Completions + Disabled; plain `java.net.http.HttpClient` | No vendor lock-in; educational, explicit Java code. |
| E-15 | **`AI_PROVIDER=none` during the whole build**; `StubAiProvider` exists only in the `test` profile | The person will not provide a key during the build (environment note). Live-AI tests are reported as "not executed". |
| E-16 | **Judge0** behind a `CodeRunner` interface; `DisabledCodeRunner` default | Never execute student code in the JVM. |
| E-17 | **Single-jar production build** with Maven profile `-Pprod-bundle` (frontend copied into `static/`), plus `docker-compose.full.yml` | One deployable artifact. |
| E-18 | Enums stored as `text` + `CHECK` constraints | Easier to evolve than PostgreSQL enum types. |
| E-19 | Business thresholds in `application.yml` under `learning.*`, `planner.*`, `motivation.*`, `ai.*` | Tunable and testable. |
| E-20 | Events: synchronous `@EventListener` inside the grading transaction for mastery (must be consistent with the attempt); `@TransactionalEventListener(AFTER_COMMIT)` for XP, streaks, badges, missions, analytics | Mastery must never disagree with the attempt that produced it; motivation side-effects may lag by milliseconds and must not roll back learning evidence if they fail. |
| E-21 | Release ZIP committed to `release/` on the development branch (person downloads it from GitHub) | Environment note: the person cannot access this cloud machine's files. |
| E-22 | Light-theme semantic colours used for **text** are darkened to pass WCAG AA (see `UI_DESIGN_SYSTEM.md`); original spec colours are kept for fills, icons and borders where 3:1 suffices | Spec requires AA; measured ratios in `UI_DESIGN_SYSTEM.md`. |
| E-23 | A `concepts` row represents both academic "topics" and skill concepts (one table, `domain` column) | One mastery engine for both sections while records stay separate by domain. |
| E-24 | Universities and colleges both live in `institutions` (with `type` and `parent_university_id`) | Matches the spec schema; avoids two near-identical tables. |
| E-25 | **Phase 1 confirmation of E-02**: Spring Boot 4.2.0 works with every library used (springdoc 3.2.1, Flyway 12, Testcontainers 2, PDFBox 3). Boot 4 brings **Jackson 3** (`tools.jackson.*` packages; annotations stay in `com.fasterxml.jackson.annotation`) and modular starters (`spring-boot-starter-webmvc`, `-flyway`, `-session-jdbc`, `-webmvc-test`). | Verified by `./mvnw verify` (65 tests green) on 2026-12-05. |
| E-26 | Jackson 3 rejects a missing JSON boolean/number for a primitive field by default; `spring.jackson.deserialization.fail-on-null-for-primitives: false` restores "missing = false/0" (e.g. `rememberMe`) | Found by an integration test; keeps request bodies forgiving for optional flags. |
| E-27 | `companion_settings` created in Phase 1 (V3) and `learning_goals` in V2 instead of later migrations | Onboarding step 3 and the dashboard need them now; see the renumbering note in `DATABASE.md`. |
| E-28 | Frontend versions: React 19.3, react-router 8.5, Vite 8.4, TypeScript 6.0, Vitest 5, MSW 3, ESLint 10. `@playwright/test` pinned to **1.63.0** (with an npm `overrides` for `playwright-core`) to match the browser pre-installed in the build environment | Latest stable at build time; the pin avoids downloading browsers. On a personal computer run `npx playwright install chromium` once. |
| E-29 | The CSRF token is read from the `XSRF-TOKEN` cookie and sent as `X-XSRF-TOKEN` by our own axios interceptor (fetches `/api/auth/csrf` when the cookie is missing; one automatic retry on `CSRF_INVALID`) | Works the same in every browser; the frontend and API are same-origin in dev (Vite proxy) and prod (bundled jar). A split-origin deployment would need extra CSRF configuration (noted in DEPLOYMENT.md later). |
| E-30 | `/actuator/health` shows only `{"status":"UP"}` to anonymous visitors; components (DB, disk paths) are shown to admins only. Students see connection status through `/api/system/status` | Avoids leaking server paths; found during Phase 1 review. |
| E-31 | Areas from later phases are visible in the sidebar but greyed out with a "Later" badge and are not links; their first-release actions (semester setup, skill goal) show a "Coming later" badge on the College/Skills pages. The pages offer only actions that already work (study week, balance, interests, pause skills) | Spec forbids buttons that look functional but do nothing. |
| E-32 | Catalogue entries added by students (colleges, programmes, regulations) are visible to all students, labelled "Student added — not verified yet" and sorted after verified entries | Found in Phase 2 testing: when they were visible only to the person who added them, a classmate could neither find the college nor add it again (duplicate check). Names of institutions are not personal data. |
| E-33 | Exam readiness without exam-style attempts: the second term (examStylePerformance) uses half of the mastery score (the "coverage penalty 0.5"), so readiness = 0.75 × mastery until exam-style practice exists | The spec names a 0.5 penalty on the second term but not what it multiplies; using mastery as the proxy keeps readiness ≤ mastery-based progress and never invents performance. Shown with the fixed "guide, not a prediction" note. |
| E-34 | Planner details: progress credits the *planned* minutes of finished sessions; a topic whose session took > 1.5× longer gets proportionally more remaining time (max 2×). No session is longer than the longest available study day; a mock exam needs the full paper or ≥ 45 minutes, otherwise a note asks for time. Missed sessions are checked when the plan is opened and by an hourly job (each student's own midnight); MISSED_SESSIONS / TOOK_LONGER / LEARNED_FASTER replan at most once per day; exam-date, portion, study-time changes and student requests always replan. Changes moving > 20% of remaining sessions wait for "Accept changes" / "Keep my plan" | Found and fixed during Phase 2 testing (crediting actual minutes shrank the remaining work; 36-minute sessions never fit 25-minute days). |
| E-35 | Document extraction in Phase 2 always takes the manual path: text is read with PDFBox and shown beside an empty, editable draft. AI structuring plugs in through the `DraftStructurer` interface when the AI layer is built (Phase 3); the pipeline status, review screen and one-transaction confirm are already in place | No AI key during the build; nothing is invented. |
| E-36 | Skill goals, curated tracks and roadmaps are built in Phase 2 alongside the academic work, as the specification requires, so both sections work from early on | Required by Phase 2 scope note. |
| E-37 | Skill roadmaps are weekly: topics in prerequisite order fill each week up to 85% of the goal's weekly minutes; project milestones go right after the topics they use; the projected finish date and its reason are stored on the goal and recomputed when weekly time, target date or projects change, or when unfinished work from earlier weeks is moved forward (at most once a day) | M.8 "Scheduling" without a fixed algorithm. |
| E-38 | The optional placement check (M.8) needs practice questions and the practice engine (Phase 4/5). Until then `POST /api/skills/goals/{id}/placement` answers 501 `COMING_LATER` and the UI shows "Coming later"; the student can skip it | Honest "Coming later" rule. |
| E-39 | Project milestones get an `estimated_minutes` column (V6) for scheduling. Self-check state is stored in `feedback` (`source: SELF`). A submitted link must start with http(s):// and is stored as text, never fetched. Completing a milestone is idempotent (`newlyCompleted` is true once); XP (Phase 6) and mastery evidence (Phase 5) will hang off that single transition | M.9 AC "awards XP once". |
| E-40 | The question bank shows the student's own questions plus `PUBLIC_CURATED` ones; only own PREVIOUS_YEAR / STUDENT_ADDED questions can be edited (If-Match version). Patterns count distinct papers (exam year + session) per unit and topic and always carry the fixed note; a test scans backend and frontend sources for predictive wording | M.6 AC. |
| E-41 | Demo data: the 10 sample questions are `CURATED` + `is_sample` (labelled "SAMPLE · Curated question"), never `PREVIOUS_YEAR`, because inventing past-paper years would be fake academic data. The sample exam is created on the demo student's first sign-in (dated +20 days); the demo student exists only when APP_DEMO_PASSWORD is set | M.24 item 5 + honesty rules. |
| E-42 | The nine category tracks without seeded topics (Business, Communication, Data analytics, …) are shown as "Starter — you choose the topics": their goals are built with the manual roadmap builder, and the "Use the learning path" option appears only for tracks that have topics | Found in the Phase 2 smoke test: the option would otherwise lead to an error. Real curated content for more tracks is Phase 4 (M.24). |
| E-43 | The review screen starts reading a document automatically the first time it is opened, polls while the job runs, and keeps the draft editable beside the text read from the file. Confirm saves an edited draft first, then confirms with its new version (If-Match) | One click for the student; no lost edits. |

| E-44 | AI layer (D.9): `AiProvider` (Anthropic, OpenAI-compatible, Disabled) behind `AiGateway` — per-user requests/minute, per-user and global daily token budgets (`ai_daily_usage`; the all-zero UUID is the global row), one retry (800 ms) on 429/5xx, usage log with estimated cost, structured output = parse + Bean Validation + one repair retry, then `AI_OUTPUT_INVALID`. Prompt templates are `resources/prompts/*.md` with a `prompt_version` header. `StubAiProvider` lives in `src/test` only and is active only with `ai.provider=stub` in the `test` profile | Spec D.9; the stub can never ship. |
| E-45 | Tutor replies may end with one `<actions>[…]</actions>` line. The server strips it (also while streaming), keeps at most 3 actions, and drops any whose page is not on an allow-list or whose concept the student cannot see. The UI shows them as buttons; the tutor never changes anything itself | M.15 "actions", prompt-injection safety. |
| E-46 | Graded-attempt integrity: the client sends `page.gradedAttemptActive`; the server (not the model) appends a "HINTS ONLY" block to the system prompt. Phase 4 practice screens set the flag in `companionStore` | M.15 AC. |
| E-47 | AI extraction is a draft only: the model result is parsed WITHOUT Bean Validation so the student can fix bad items on the review screen; confirm still validates everything. If AI fails (budget, provider, invalid output) the job falls back to the manual path with a note instead of failing | C-09, graceful degradation. |
| E-48 | AI roadmap for a custom goal: `POST …/roadmap/ai-proposal` returns a proposal (nothing saved); the student edits it; `…/ai-proposal/accept` re-validates strictly (3–25 topics, no duplicates, no unknown prerequisites, no loops), saves the topics as the goal's own topics and builds a roadmap with `generated_by = AI_ASSISTED`. The model's raw answer is *repaired* (duplicates dropped, bad or looping prerequisite links removed); the student's edited version is *rejected* if wrong. `concepts` has no `source` column, so "AI suggested" is recorded on the roadmap, not on each topic. Project ideas are shown but not saved | M.8 AC; simplest honest design. |
| E-49 | Connections (M.21): 11 curated subject-category → skill-track links are seeded (`skill-tracks.json › connections`); AI suggestions are stored per student and subject (V8 adds `academic_subject_id`) and can be dismissed; curated links cannot. Connections never write to `concept_mastery` (tested) | M.21 AC. |
| E-50 | Question topic suggestions: the model may only choose from the topics of the question's own subject (ids are checked in Java); suggestions are returned, not saved — the student ticks and saves | M.6 AC (confidence shown as a percentage). |
| E-51 | `POST /api/questions/generate-similar` stays "Coming later" (503 when AI is off, 501-style coming-later when on) until the Learning Studio phase | Honest "Coming later". |
| E-52 | **Lessons: curated ones are shared; AI lessons are private to the student who asked.** `lessons.origin` is CURATED / AI / AI_VARIANT; a DB check ties non-curated rows to an owner. AI check questions become that student's private `AI_GENERATED` questions. "Explain differently" results are cached as `AI_VARIANT` (stable key `v:<user>:<lesson>:<control>`), so repeating a control is free. | ✅ Phase 4 |
| E-53 | **Question JSON shapes** (columns `options`, `answer_key`, `rubric`, `hints`, `code_spec`): MCQ `{correct:[id]}`; TRUE_FALSE `{correct:bool}`; FILL_BLANK `{accepted:[[alt…]]}` (one list per blank); NUMERICAL `{value,absTol,relTol,unit,requireUnit}`; ORDERING `{order:[id]}`; JOURNAL_ENTRY `{entries:[{account,aliases,debit,credit}]}`; written `rubric {criteria:[{id,text,marks,keywords}]}`; CODE `code_spec {language,starter,tests:[{id,input,expected,hidden}],selfCheck:[{id,text}]}`. Answer keys, misconception tags, hidden tests and model answers are **never** in the question view sent to the browser; they appear only after a question is answered (or its solution is shown). | ✅ Phase 4 |
| E-54 | **Grading = Strategy + Factory** (`EvaluatorFactory` → one `QuestionEvaluator` per type), deterministic and unit-tested. **Written answers:** the AI only *proposes* per-criterion scores and comments; Java clamps every score to its criterion's marks and sums them, so a total can never exceed the question's marks. The result is always labelled "AI feedback estimate — not an official examination result." When AI is off, fails, or the question has no rubric, the student scores themselves against the model answer (`feedback_source = SELF`). | ✅ Phase 4 |
| E-55 | **Mistake analysis: rules first, AI only on request.** A misconception tag or ×10/unit slip detected by the evaluator wins (CONCEPTUAL / CARELESS); then FORGOTTEN (answered correctly ≥7 days ago); then CARELESS (a choice question answered in under 2.5 s); otherwise the evaluator's category. "Explain my mistake (AI)" is a button, never automatic, so it costs nothing by default. | ✅ Phase 4 |
| E-56 | **Code runner:** a `CodeRunner` interface with `DisabledCodeRunner` and `Judge0CodeRunner` (REST, CPU/wall/memory limits). Without a runner code is **not run**: the student self-checks, the screen and the stored feedback say "not executed", and `/api/practice/code/run` answers 503 `CODE_RUNNER_NOT_CONFIGURED`. With a runner, tests run on the server and hidden tests are reported only as pass/fail. The live Judge0 test is skipped (reported "not executed") unless `JUDGE0_URL` is set. | ✅ Phase 4 |
| E-57 | **Mock exams** are pattern-based practice sets (R-02): sections are filled by marks from the student's questions for the exam's subject, with a server-enforced timer (60 s grace). Hints, solutions and per-answer feedback are off until the exam is finished; unanswered questions score zero. | ✅ Phase 4 |
| E-58 | **Mastery is not updated in Phase 4.** Each graded answer publishes a synchronous `AttemptGradedEvent` (user, question, concepts, score, category, hints, solution viewed, AI estimate) for the Phase 5 mastery engine; attempts are stored with everything it needs. | ✅ Phase 4 |
| E-59 | **Curated content** lives in `seed/studio-content.json` and is loaded idempotently by `StudioSeedLoader` (stable keys). Python Fundamentals: 9 lessons (variables … functions), 7–8 questions each (MCQ, true/false, fill-blank, numerical, coding); Dictionaries, Error handling and File handling have 3–4 questions and no written lesson yet (they show "AI lessons need setup" without AI). Excel for Finance: 6 short lessons, 5 questions each (numerical, scenario, MCQ). Every coding solution was run against its own tests when the file was generated. The demo profile's Financial Accounting lessons were **not** written (no invented accounting content). | ✅ Phase 4 |
| E-60 | **Rendering:** KaTeX, Mermaid and CodeMirror 6 are separate lazy chunks (initial load stays ~180 KB gzipped). If any fails to load or render, the formula/diagram source is shown as text. Lesson Markdown gained tables and `$…$` formulas. Ordering questions use up/down buttons (R-03), not drag and drop. | ✅ Phase 4 |
| E-61 | **Mastery engine (M.13)** is rule-based Java in `mastery/` (`MasteryEngine` with an `EnumMap` transition table, `Outcomes`, `ErrorClassifier`, `SpacedReview`, `AdaptationRules`), fed synchronously by `AttemptGradedEvent`. A question linked to the same concept twice counts once. A retention-check answer is judged per answer (correct = passed). "≥ 1 correct answer on a never-attempted question" is tracked in a new `new_question_successes` column; `application_misses` drives the "APPLICATION pattern persists" rule (≥ 2 misses and more misses than successes). The M.13 classifier refines the attempt's stored `error_category` for the question's primary concept. Due reviews move to NEEDS_REVISION when maps, progress or concept pages load (no background job needed). | ✅ Phase 5 |
| E-62 | **Adaptations** write `adaptation_decisions` rows (deduplicated: the same decision on the same concept at most once per 12 h). Step up/down shift `pace_level` by one; the student's pace/difficulty choice overrides it (recorded with `student_overridden`, and an overridden system decision is stored with `applied=false`). "Diagnose prerequisite" is offered (the "I'm stuck" button is highlighted) rather than started automatically, so the student stays in control. Practice difficulty honours the student's easier/harder or slower/faster choice. | ✅ Phase 5 |
| E-63 | **Gap diagnosis (M.14):** suspects = direct prerequisites plus REQUIRED prerequisites one level further up, ranked REQUIRED first, then FORGOTTEN / no evidence / lowest score; up to 3 suspects with ≥ 2 auto-marked questions each, 2–3 questions each, ≤ 8 in all. Diagnostic and re-check are `DIAGNOSTIC` practice sessions; pass mark 60 %. `POST /api/gaps/{id}/answer` advances the current step once its work is done (it takes no body). A failed re-check returns to step 5. `remediation_session_id` stays empty: the student may practise in any session. | ✅ Phase 5 |
| E-64 | **Graph view without React Flow:** the knowledge map draws a small dependency-free layered SVG layout (prerequisites to the left), keeping the bundle small; the list view is the default under 768 px and shows the same information. Unconfirmed edges are dashed; HELPFUL edges are thinner and labelled "(helpful)" in the list. Student-added edges are private to their author and only they can remove/confirm them; curated edges cannot be removed (403). Academic↔skill links are titles only ("Related in your other journey"). | ✅ Phase 5 |
| E-65 | **Planner links:** exam-style performance (MOCK_EXAM / PYQ_PRACTICE answers in the last 60 days) now feeds topic readiness (E-33 penalty only when there are none); `pace` scales planned minutes (1.5 / 1.25 / 1 / 0.85 / 0.7); topics in an active plan become UPCOMING; reaching Understood early triggers LEARNED_FASTER, still needing practice after a past slot triggers TOOK_LONGER (exam plans keep the one-auto-replan-per-day and acceptance rules; skill roadmaps reschedule their projection). Readiness is stored once per exam per day in `exam_readiness_history` for the Progress page. `TopicReadiness.examStyleAttempts` became `examStylePercent` (null when none). | ✅ Phase 5 |
| E-66 | **Motivation is event-driven:** `LearningActionEvent` (plus graded-attempt and mastery events) is handled after commit in its own transaction; XP and streak credit only come from real learning actions. XP ledger is unique per (user, reason, source), so retries cannot double-award. |
| E-67 | **Streaks:** one freeze earned per 7 days (max 2); a missed day uses a freeze; a broken streak can be repaired within 2 days by 3 learning actions (30-day cooldown). Rest days never break it. Catch-up is lazy (on read/credit), not a cron job. |
| E-68 | **Daily practice XP cap 300;** no XP for a question answered in the last 24 h or when the solution was viewed first. |
| E-69 | **Dashboard ranking = urgency × importance × need × preference,** with a balance rule near exams (≥70% academic, ≥1 skill item unless skills are paused). Pin/snooze/skip only; manual re-prioritising is not built. A bare "explore" suggestion never replaces the first-step card for a brand-new student. |
| E-70 | **Resources:** user links or documents already uploaded in Documents (deleting a resource keeps the document). Curated seed entries are real sites but marked "needs review" until an admin reviews them. AI only proposes search links, never verified resources. |
| E-71 | **Account deletion** needs the password, refuses to delete the last admin, anonymises shared curricula (owner set to NULL), logs an audit row and removes files after commit. Export is an in-memory zip (JSON + files). |
| E-72 | **Admin password reset (R-05), Phase 7.** The app sends no e-mail, so an admin sets a temporary password by the student's e-mail (`POST /api/admin/users/password-reset`). It must pass the normal password policy, sets `must_change_password`, deletes the student's sessions, and is audited without the password. Admins cannot reset their own account here. The frontend shows a "Choose a new password" screen before anything else while `mustChangePassword` is true. |
| E-73 | **"Make a study plan" dashboard candidate, Phase 7.** An upcoming exam within 30 days without an active plan becomes a lane item (`examplan:<id>`; MUST at ≤ 14 days, else SHOULD) linking to the plan page. Before this, a student with an exam but no plan got no prompt to make one. |
| E-74 | **AI timeouts report `AI_TIMEOUT`, Phase 7.** `HttpTimeoutException` is caught before the generic `IOException`, so a slow provider no longer shows up as `AI_PROVIDER_ERROR`. |
| E-75 | **Production trusts proxy headers, Phase 7.** The `prod` profile sets `server.forward-headers-strategy=native` (override `FORWARD_HEADERS_STRATEGY`), because production must run behind an HTTPS reverse proxy and login rate limiting is per e-mail + client address. `/privacy` was added to the single-jar SPA fallback. |
| E-76 | **Seed content corrections, Phase 7.** A review of the Python and Excel seed content fixed 10 factual or wording errors, including a mixed-reference question that had two correct options and a wrong clock analogy. Every CODE model answer was run against its own tests. Fixes reach existing databases because the seed loader upserts by `stable_key`. |

---

## 3. Recommendations awaiting approval ❓

Full explanations (problem, why it matters, severity, what happens if ignored) are in `docs/PRD.md` §5.
**None of these are implemented until the person approves them.**

| ID | Recommendation | Status |
|---|---|---|
| R-01 | Build order safeguard: if the session budget runs short, finish phases in order and stop at a clean checkpoint rather than shipping every module half-done | ✅ approved 2026-12-05 |
| R-02 | Mock exams in release 1 are "pattern-based practice sets" (sections, marks, timer) without automatic choice-rule enforcement ("answer any 5 of 8") — choice rules shown as text only | ✅ approved 2026-12-05 |
| R-03 | Skill-roadmap "drag to order" uses up/down buttons (accessible, mobile-friendly) instead of drag-and-drop | ✅ approved 2026-12-05 |
| R-04 | Knowledge-map graph view on phones: list view is default below 768 px; graph view still available | ✅ approved 2026-12-05 |
| R-05 | Password recovery: the spec has no email sending, so self-service "Forgot password" is impossible. Add an admin-assisted reset (admin sets a one-time temporary password; the student must change it at next login) | ✅ approved 2026-12-05 |
| R-06 | Add an "Report a problem with this academic data" button on curriculum/exam data (feeds the existing content-report queue) | ✅ approved 2026-12-05 |
| R-07 | Curated seed content scope: Python track fully authored (as specified); Excel track 6 concepts; no other curated lessons | ✅ approved 2026-12-05 |
| R-08 | Language: English-only UI in release 1; AI answers may follow the student's preferred language | ✅ approved 2026-12-05 |

---

## 4. Answers from the person (Phase 0 open questions)

Answered 2026-12-05:

| Question | Answer |
|---|---|
| Recommendations R-01 … R-08 | **Approved, all of them.** They are now binding decisions. |
| AI provider | `none` during the build (environment note). The Anthropic and OpenAI-compatible providers are still built, and the README explains how to enable them. Live-AI tests are reported as "not executed". |
| Docker on the person's computer | **Will install Docker Desktop.** The README puts the Docker path first and still documents native PostgreSQL. |
| Demo / pilot institution | **Both**: keep the labelled sample "Demo University — B.Com Semester 1 (SAMPLE DATA)" (demo profile only), and the person adds their real college later through the in-app "Add a missing college" flow (M.2). No name was given, so no real institution is seeded. Rule: a real institution may get a catalogue entry, but its subjects and exams only come from documents the person uploads. Nothing is invented. |
| Admin | **The person themselves**, via `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` in their own `.env` (never in chat). |
| English-only UI | **Yes** (R-08 approved). |

---

## 5. Future enhancements 🔮

See `docs/FUTURE_ENHANCEMENTS.md` (written in Phase 1) and MASTER_PROMPT.md M.23.
