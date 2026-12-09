# Progress

> Next session: read `docs/MASTER_PROMPT.md`, this file, and `docs/DECISIONS.md` first, then continue.

## Current phase
**Phase 8 — Final packaging and verification: COMPLETE (2026-12-09).** Phase 7 also complete.
Next: run the pilot (`PILOT_VALIDATION_PLAN.md`).
Built and tested with `AI_PROVIDER=none` and the test-profile stub; live-AI tests and the live Judge0 test are reported as **not executed**.
Full numbers and the "not run" list: [`TEST_REPORT.md`](TEST_REPORT.md).

## Phase 8 summary (2026-12-09) — final packaging
- Mobile bottom bar now has Home, College, Skills, Progress, Companion + a "More" button (rest under More); Vitest `bottomNav.test.tsx` added.
- Privacy page has "Who runs this pilot" fields, marked "not filled in yet"; edit the two constants at the top of `frontend/src/features/public/PrivacyPage.tsx`.
- `scripts/package-release.sh` (run and verified) and `.ps1` (**not executed**: no PowerShell here) build `dist/smart-study-organizer-v1.0.0-source.zip`; the ZIP is committed to `release/`.
- Verification (run): key paths present; no `.env`, `node_modules`, `target`, `.git`; secret scan found no keys; from an extracted copy `./mvnw -DskipTests package` built the jar and `npm ci && npm run build` succeeded (181.6 KB gzipped initial load).
- Bug found while packaging: an exclusion rule for `storage/` also dropped the Java package `com/smartstudy/storage`; fixed (only the root `storage/` folder is excluded).
- Only the related frontend tests were run in this phase (7 passed); the full suites were last run at the Phase 6/7 checkpoints (see TEST_REPORT.md).

## Phase 7 summary (2026-12-09)
Tests added: "topic took longer" replan (`MasteryIntegrationTest`), cross-student isolation over ~40 endpoints
(`CrossUserIsolationIntegrationTest`), admin password reset, CORS, real AI provider classes against a local fake server
(`ProviderHttpTest`), `phase7.spec.ts` (XP only from learning, another student's document → "Page not found",
responsive pass at 5 widths × 11 pages with 33 screenshots and axe).
Bugs found and fixed: the `storage` Java package was hidden by `.gitignore` since Phase 2 (fresh clones did not compile);
AI timeouts were reported as `AI_PROVIDER_ERROR`; CORS lacked `If-Match`; production did not trust proxy headers
(login rate limit); `/privacy` 404 on reload in the single jar; another student's document review URL showed an error
instead of "Page not found"; `<div>` inside `<p>` in `Alert`; stale "Coming later" / "will be added" texts.
Built: admin password reset with forced password change (R-05, E-72); "Make a study plan" dashboard item for an exam
without a plan (E-73). Content: 10 fixes in Python/Excel seed content, all CODE model answers run (E-76).
Docs: README rewritten and followed from a clean clone; new CONNECTIONS, AI_INTEGRATION, JAVA_CONCEPTS_MAP,
SECURITY_PRIVACY, DEPLOYMENT, TROUBLESHOOTING, TESTING, TEST_REPORT, PILOT_VALIDATION_PLAN; API.md and `api/openapi.json` (135 paths) updated.

## Acceptance criteria (Phase 7)
| Criterion | Status | Evidence |
|---|---|---|
| Part T complete; every failure fixed | ✅ | All suites green as executed (below). Not executable here: live AI, live Judge0, PowerShell, other browsers — listed in TEST_REPORT §6 |
| Security review against D.8, findings in SECURITY_PRIVACY.md | ✅ | 14-row review table + 6 findings (5 fixed, 1 accepted) |
| One student can never see another's data | ✅ | `CrossUserIsolationIntegrationTest` + e2e "Page not found" test |
| "Topic took longer" replan trigger tested | ✅ | `MasteryIntegrationTest.stillNeedingPracticeAfterThePlannedSlotReplansWithTookLonger` |
| Accessibility + responsive passes with screenshots | ✅ | axe on all e2e pages, no violations; 0 sideways scrolling at 360–1440 px; 33 screenshots in `frontend/e2e/screenshots/` |
| Dashboard API < 300 ms on seeded data | ✅ | median 31 ms, p95 48 ms, max 51 ms (demo student, 25 calls) |
| Bundle budget | ✅ | 181.6 KB gzipped initial (budget 250 KB) |
| Seeded content reviewed | ✅ | 10 fixes (E-76); 15/15 CODE model answers pass their tests |
| No dead controls; unfinished features say "Coming later" | ✅ | Static scan of all handlers and links + fixes; registry has 18 "Coming later" entries |
| Docs G.1 (README 16 sections), G.2 (docs list), G.3 (DEPLOYMENT.md) | ✅ | All files present; DEPLOYMENT is documented, not executed on a server (jar build + local prod run were tested) |
| README walkthrough verified from a clean clone | ✅ | Fresh clone, `.env` from example, new volume: works after the fixes listed above |
| TEST_REPORT.md complete and honest | ✅ | `docs/TEST_REPORT.md` |
| PILOT_VALIDATION_PLAN.md | ✅ | Testing with real students must be done by the project owner; it was **not** done here |
| ≥ 80 % coverage on learning / planner / assessment / motivation / intelligence | ⚠️ partly | Lines: all ≥ 80 % (80.3–95.2 %). Branches: 49–81 %, below the aim |

## Tests executed — Phase 7 checkpoint (2026-12-09)
| Suite | Result |
|---|---|
| Backend `./mvnw -B -o verify` | **252 run, 0 failures, 0 errors, 1 skipped** (live Judge0) — BUILD SUCCESS; JaCoCo total 86.3 % lines / 65.8 % branches |
| Frontend Vitest | **54 passed** (16 files) |
| Lint / typecheck | 0 errors / 0 errors |
| Build + budget | initial load **181.6 KB gzipped** (budget 250 KB) |
| Playwright + axe (desktop + Pixel 7) | **31 passed, 1 skipped** (responsive pass runs on desktop only). First run: 1 failure (test-side race) and a React nesting warning; both fixed, full suite re-run |
| Clean-clone README walkthrough, single-jar prod run | done — see TEST_REPORT §5 |
| Live AI, live Judge0, PowerShell scripts, real deployment | **not executed** |

## Known issues (Phase 7)
- Branch coverage is below 80 % in all packages.
- Mobile bottom navigation has 4 items (Home, College, Skills, More); the specification mentions 5.
- AI-dependent features were never run against a real model.
- `/privacy` does not name a pilot operator or contact; add before a pilot (DEPLOYMENT §10).
- `docker-compose.full.yml` is Phase 8.

## Phase 6 summary (2026-12-08)
Built: `V11__motivation_resources.sql`; streaks (freezes, comeback repair), XP ledger (idempotent, daily practice cap 300, no XP when a
solution was viewed), badges, missions, weekly goal, quiet-hours reminder; resources (own links/files, links to subjects/goals/topics,
helpful/clarity feedback, ranked "Why this?" recommendations, AI search suggestions only as search links); central next-activity ranker
and three-lane dashboard (pin/snooze/skip, balance rule); data export (zip) and account deletion with password; admin console
(overview and AI usage, catalogue queue, share requests, content reports, curated-resource review).
Pages: Dashboard (rewritten), Resources, Rewards, Admin (admin only), Settings › Data & privacy, topic page Resources panel.
Phase 6 tests (backend): StreakRulesTest 8, ResourceRankerTest 3, NextActivityRankerTest 6, MotivationIntegrationTest 13 (incl. "no XP/streak for non-learning actions").
Phase 6 tests (frontend): rewards 2, resources 2, dashboard updated; e2e `phase6.spec.ts` (rewards, resources, export link, account deletion, axe).
Not built / simplified: manual reorder or priority edit of dashboard items (pin, snooze and skip only); the demo-profile dashboard AC is covered by the
real-data dashboard integration tests, not a separate demo-only test; "Rewards and collectibles" beyond badges stays a future item.

## Toolchain (checked 2026-12-05, cloud session)
| Tool | Version | Notes |
|---|---|---|
| Java | OpenJDK 21.0.13.1 | ✅ |
| Maven | 3.9.11 via wrapper `backend/mvnw` | ✅ |
| Node.js / npm | 22.23.5 / 10.9.9 | ✅ |
| PostgreSQL | 16 (Docker `postgres:16-alpine`, container `smartstudy-postgres`) | ✅ |
| Docker / Compose | 29.9.3 / v5.7.1 | ✅ daemon must be started manually in this environment (`dockerd`) |
| Playwright Chromium | pre-installed (`/opt/pw-browsers`), `@playwright/test` pinned to 1.63.0 | ✅ no browser download needed |
| Network | Maven Central ✅, npm ✅, Docker Hub ✅ · `start.spring.io` ❌ blocked (HTTP 403 from the proxy) — not needed, the pom was written by hand | |

## Phase 5 deliverables
- `V10__adaptive.sql`: `adaptation_decisions`, `gap_diagnoses`, `exam_readiness_history`; new `concept_mastery` columns
  (`new_question_successes`, `retention_passed_at`, `application_misses`, `difficulty_preference`, `explanation_style`); FK on `mastery_events.attempt_id`.
- Backend `mastery/`: `MasteryEngine` (EMA score, `EnumMap` transition table, spaced review 1/3/7/14/30/60 days), `Outcomes`, `ErrorClassifier`,
  `AdaptationRules`, `DependencyGraph` (DFS cycle check, Kahn order, BFS ancestors/descendants, frontier), `MasteryService` (listens to
  `AttemptGradedEvent`, lesson open → Learning, due reviews), `KnowledgeService` (maps, concept detail, prerequisite edits, pace),
  `GapService` (7-step resumable flow), `ProgressService` (M.20), `KnowledgeController`.
- Planner: pace-scaled minutes, exam-style readiness, readiness history, UPCOMING marking, `MasteryReplanListener` (LEARNED_FASTER / TOOK_LONGER);
  dashboard SHOULD DO lists due reviews and unfinished gap checks.
- Frontend: Knowledge Maps (`/app/maps/college`, `/app/maps/skills`; graph + list + coverage board), topic page `/app/concepts/:id`
  ("Why this status?", "Adapted for you · Why?", pace choices, prerequisites, "I'm stuck"), gap check `/app/gaps/:id`, Progress `/app/progress`
  (College / Skills tabs, every chart as a table). "Knowledge Maps" and "Progress" left the Coming-later list.

## Acceptance criteria (Phase 5)
| Criterion | Status | Evidence |
|---|---|---|
| One perfect quiz ≠ MASTERED; hint-weighted outcomes; forgetting path; careless misses barely move the score | ✅ | `MasteryEngineTest`, `MasteryIntegrationTest.answersBuildMastery…` |
| Step-up / step-down / diagnose triggers; overrides win; every state change has an explanation row | ✅ | `AdaptiveRulesTest`, `MasteryIntegrationTest.wrongAnswersStepDown…` |
| Transition table tested exhaustively | ✅ | `MasteryEngineTest.transitionTableIsExhaustive` (7 states) |
| Cycle rejection; topological order; diagnosis picks the weakest prerequisite | ✅ | `AdaptiveRulesTest.graph…`, `MasteryIntegrationTest.prerequisiteEdits…`, `…gapDiagnosisFinds…` |
| 7-step gap flow end to end (Nested loops → Loops) in Playwright | ✅ | `e2e/phase5.spec.ts` (desktop + Pixel 7) |
| Two maps never show each other's states | ✅ | separate endpoints/pages; `MasteryIntegrationTest.mapsAreSeparate…` (academic progress shows 0 after skill work) |
| Plan reacts to "learned faster" / "took longer" with recorded reasons | ✅ (learned faster tested) | `MasteryIntegrationTest.mapsAreSeparate…` asserts a LEARNED_FASTER `plan_changes` row; TOOK_LONGER uses the same listener path (not separately tested) |
| Progress numbers match records; charts have tables | ✅ | `MasteryIntegrationTest` compares counts with SQL; `maps.test.tsx` |

## Tests executed for Phase 5 (all run and seen to pass on 2026-12-08)
- Backend `./mvnw -o verify`: **213 run, 0 failures, 0 errors, 1 skipped** (live Judge0 test, no `JUDGE0_URL`).
- Vitest: **49 passed (14 files)**; `npm run lint` and `npm run typecheck` clean.
- Build + size: initial load **180.7 KB gzipped** (budget 250 KB).
- Playwright: **24 passed** (desktop + Pixel 7, with axe checks on the new pages).
- Not executed: live-AI tests (AI provider `none`), live Judge0.

## Known issues / notes (Phase 5)
- Retention checks are judged per answer, not per session (E-61).
- TOOK_LONGER from mastery is wired but only LEARNED_FASTER has an automated test.
- Curated resources on the topic page show "Coming later" (Phase 6).

## Phase 4 deliverables
| Item | Status | Where |
|---|---|---|
| Migration V9 (lessons, lesson_jobs, lesson_progress, practice_sessions, attempts, answer_drafts) | ✅ | `db/migration/V9__studio_assessment.sql` |
| Evaluators (MCQ with misconception tags, multi-select partial credit, true/false, fill-blank, numerical with tolerance/units/×10 slip, ordering, journal entry, rubric, code) | ✅ | `practice/eval/` (E-53, E-54) |
| Lessons: curated first, then your cached AI lesson, then a background AI job; "AI lessons need setup" with no AI; teaching strategy per subject category; validator; exam mode; variants; progress; reports | ✅ | `studio/` (E-52) |
| Practice engine: LESSON_CHECK, PRACTICE, QUIZ, DIAGNOSTIC, RETENTION_CHECK, MOCK_EXAM, PYQ_PRACTICE; adaptive difficulty, unseen first, no repeats within 24 h, application items; hints, solutions, resume, drafts, results with per-topic breakdown and next steps | ✅ | `practice/` (E-55, E-57, E-58) |
| Written-answer feedback: AI proposes per-criterion scores, Java clamps; labelled estimate; self-evaluation fallback | ✅ (stub) | `WrittenFeedbackService` |
| Code runner: Judge0 over REST + disabled runner; "not executed" is always visible | ✅ interface, ⏭️ live Judge0 not executed | `practice/code/` (E-56) |
| Curated content: Python 9 lessons / 65 questions + 3 more topics with questions; Excel 6 lessons / 30 questions | ✅ | `seed/studio-content.json`, `StudioSeedLoader` (E-59) |
| Studio UI: lesson page (KaTeX, Mermaid, tables, controls), every question type, hints/solution/feedback, session page with exam timer, results, Learn home, entry points (topics, roadmap items, tracks, exams) | ✅ | `frontend/src/features/studio` (E-60) |
| AI question generation (`generate-similar`, per-concept) | ⏭️ still "Coming later" (E-51) | — |
| Demo-profile Financial Accounting lessons | ⏭️ not written (would need invented accounting content) | E-59 |

## Acceptance criteria (Phase 4)
| Criterion | Result | Evidence |
|---|---|---|
| Curated lesson works with no AI; questions never carry their answers | ✅ | `StudioIntegrationTest.curatedLessonIsServed…`, e2e "curated lesson, inline check, practice session" |
| No AI → "AI lessons need setup", no fake lesson, practice still available | ✅ | `NoAiIntegrationTest.withoutAiThereIsNoPretendLesson…`, e2e, Vitest |
| AI lessons are background jobs, cached, private per student; variants cached | ✅ (stub) | `aiLessonIsAJobPrivateToTheStudentAndVariantsAreCached` |
| Grading, hints counted, misconception category, resume, one answer per question, other students get 404 | ✅ | `sessionGradesHintsRevealsAndResumes` |
| Written answers: AI scores clamped and labelled; self-evaluation fallback | ✅ (stub) | `aiMarkingIsClampedAndLabelledAnEstimate`, `whenAiCannotMarkTheStudentSelfEvaluates…`, Vitest |
| Code without a runner is self-checked and labelled "not executed"; hidden tests not exposed | ✅ | `codeWithoutARunnerIsSelfCheckedAndLabelledNotExecuted` |
| Mock exam: timer, no hints/solutions/feedback until finished | ✅ | `mockExamHidesFeedbackAndHintsUntilFinished`, Vitest |
| Evaluators correct on edge cases | ✅ | `EvaluatorsTest` |
| Keyboard accessible, fits 360 px, axe clean | ✅ | e2e 360 px test + axe on lesson, practice, results |
| Live AI marking / live Judge0 | ⏭️ **not executed** | no key / no Judge0 server during the build |

## Tests executed for Phase 4 (all run and seen to pass on 2026-12-06)
| Suite | Command | Result |
|---|---|---|
| Backend unit + integration | `cd backend && ./mvnw -q -o verify` | **183 run, 0 failures, 0 errors, 1 skipped** (the live Judge0 test) — exit 0 |
| Frontend unit/component | `npm test -- --run` | **44 passed** (13 files) |
| Lint / type check | `npm run lint`, `npm run typecheck` | 0 errors, 0 warnings |
| Build + budget | `npm run build && npm run size` | initial load **180.4 KB gzipped** (budget 250 KB); KaTeX, Mermaid and CodeMirror are separate lazy chunks |
| End-to-end (Playwright + axe, real backend + DB, `AI_PROVIDER=none`) | `npx playwright test --trace off` | **22 passed** (11 tests × desktop and Pixel 7) |
| OpenAPI export | `GET /v3/api-docs` → `docs/api/openapi.json` | 110 paths (Phase 5) |
| Live AI tests, live Judge0 test | — | **not executed** |

## Known issues / notes (Phase 4)
- The seeded lessons and questions were written for this build; a teacher should review them before real use. Coding solutions were run against their own tests when the content was generated.
- Without a code runner, a coding answer is scored by the student's own self-check (shown as "not executed").
- Mastery, spaced review and the dashboard "next step" do not use attempts yet — that is Phase 5.
- Mermaid is a large lazy chunk (loaded only on lessons that contain a diagram).

## Phase 3 deliverables
| Item | Status | Where |
|---|---|---|
| Migrations V7 (conversations, messages, ai_usage_log, ai_daily_usage), V8 (connection subject) | ✅ | `db/migration/` |
| AI layer: providers (Anthropic, OpenAI-compatible, Disabled), gateway (rate limit, budgets, retry, usage log, JSON repair), prompt templates | ✅ | `ai/`, `resources/prompts/` (E-44) |
| Companion: conversations, tutor policy, scoped context builder, SSE streaming + `?stream=false`, validated action buttons, graded-attempt hints-only flag | ✅ | `companion/` (E-45, E-46) |
| Companion UI: launcher, panel (side panel / bottom sheet), history, quick-action chips, safe Markdown, Alt+K, disabled-AI mode | ✅ | `frontend/src/features/companion` |
| AI extraction drafts with manual fallback | ✅ | `document/AiDraftStructurer` (E-47) |
| PYQ topic suggestions (student confirms) | ✅ | `QuestionService.suggestTopics` + "Suggest topics (AI)" (E-50) |
| Custom-goal AI roadmap: propose → review/edit → accept | ✅ | `RoadmapProposal`, `AiProposalDialog` (E-48) |
| College ↔ skill connections: 11 curated + AI suggestions, dismiss | ✅ | `connections/`, `ConnectionsCard` (E-49) |
| Live AI smoke test | ⏭️ not executed (no key during the build) | — |

## Acceptance criteria (Phase 3)
| Criterion | Result | Evidence |
|---|---|---|
| App fully usable with `AI_PROVIDER=none`; honest notices, no fake output | ✅ | `NoAiIntegrationTest` (2), Vitest + e2e "companion without AI" |
| Chat streams in the browser | ✅ client + server | `AiIntegrationTest.streamingSendsTextPiecesThenTheSavedMessage` (server SSE); e2e "streams an answer" uses a **mocked event stream** (no live model) |
| Context contains only the requesting user's data | ✅ | `contextHoldsOnlyTheRequestingStudentsData`, `documentExcerptsAreDelimitedAsUntrustedAndPrivate` |
| Budget exhaustion → friendly message, non-AI features keep working | ✅ | `theDailyBudgetStopsAiCallsWithAFriendlyMessageButNothingElse` |
| Hints-only flag set during a graded attempt | ✅ | `theServerTellsTheModelWhenAGradedAttemptIsRunning` |
| Extraction draft appears for review, nothing saved until confirm | ✅ (stub) | `aiExtractionProducesAReviewableDraft…`, `whenTheAiFailsExtractionFallsBackToTheManualPath` |
| Cycle in an AI graph rejected or repaired | ✅ | `AiUnitTest` (3), `aiRoadmapIsProposedRepairedReviewedAndOnlyThenSaved` |
| Connections for a B.Com-type subject; mastery tables untouched | ✅ | `connectionsAreCuratedPlusAiSuggestionsAndNeverTouchMastery` |
| Panel keyboard accessible and fits 360 px | ✅ | Vitest (Alt+K, Escape), e2e 360 px test, axe on the open panel |

## Tests executed for Phase 3 (all run and seen to pass on 2026-12-06)
| Suite | Command | Result |
|---|---|---|
| Backend unit + integration | `cd backend && ./mvnw -q -o verify` | **162 run, 0 failures, 0 errors, 0 skipped** — exit 0 |
| Frontend unit/component | `npm test -- --run` | **37 passed** (12 files) |
| Lint / type check | `npm run lint`, `npm run typecheck` | 0 errors, 0 warnings |
| Build + budget | `npm run build && npm run size` | initial load **179.7 KB gzipped** (budget 250 KB) |
| End-to-end (Playwright + axe, real backend + DB, `AI_PROVIDER=none`) | `npx playwright test --trace off` | **16 passed** (8 tests × desktop and Pixel 7) |
| Live AI tests | — | **not executed** |

## Phase 2 deliverables
| Item | Status | Where |
|---|---|---|
| Migrations V4 (academic), V5 (questions, roadmaps, projects), V6 (milestone minutes) | ✅ | `db/migration/` (`DATABASE.md` §2) |
| Catalogue: search, "add a missing college/programme/regulation" (shown as not verified) | ✅ | `catalog/` · `SetupPage` |
| Academic profile, syllabus matching (exact / needs regulation confirmation), use a shared syllabus, own private syllabus, share requests | ✅ | `academic/` · `SetupPage` |
| Subjects → units → topics editor, prerequisite links with loop check, marks distribution | ✅ | `academic/` · `SubjectPage` |
| Calendar events and exams (portions, status, If-Match versions, `ExamChangedEvent`) | ✅ | `academic/` · `CalendarPage`, `ExamsPage` |
| Storage service, upload validation (magic bytes), versions ("newer version of"), download, delete | ✅ | `storage/`, `document/` · `DocumentsPage` |
| Async extraction jobs: PDFBox text, scanned-PDF detection, manual draft beside the source text, save (If-Match), confirm in one transaction, reject | ✅ (manual path; AI path is Phase 3) | `document/` · `ReviewPage` |
| Exam planner: modes, slack, short sessions, revision days, mock exam, triage with options, replans with reasons, pending changes (accept / keep), missed-session job, readiness separate from mastery | ✅ | `planner/` · `ExamPlanPage` |
| Question bank: manual entry, origin labels, filters, paging, patterns with fixed caveat; AI helpers answer honestly | ✅ | `question/` · `QuestionsPage` |
| Skill tracks (Python, Excel seeded with concept graphs and a project each; 9 starter categories), goals, weekly roadmaps from a track or own topics, projection with reason, reschedule | ✅ | `skills/`, `planner/SkillPlanner` · Skills pages |
| Projects and milestones: templates, custom projects, submission, self-check (idempotent completion) | ✅ | `skills/ProjectService` · `ProjectPage` |
| Seed loader and demo profile ("SAMPLE DATA — not a real curriculum", `demo` profile only) | ✅ | `seed/`, `demo/` |
| OpenAPI export | ✅ | `docs/api/openapi.json` (75 paths) |

## Acceptance criteria (Phase 2)
| Criterion | Result | Evidence |
|---|---|---|
| M.2 profile saved and retrieved after re-login; matching rules (different regulation → no match); verification badge on curriculum data | ✅ | `AcademicIntegrationTest.profileIsSavedAndSurvivesSigningInAgain`, `CurriculumMatcherTest` (4), `onlyAnExactMatchIsOfferedAndADifferentRegulationIsNot`; `SourceBadge` on syllabus, subjects and documents |
| M.3 upload/list/download/delete with ownership; fake PDF rejected; scanned PDF → manual path; one-transaction confirm (forced failure → rollback); manual path completes the journey; status labels; private documents invisible to others | ✅ | `DocumentIntegrationTest` (7), `ConfirmRollbackIntegrationTest`; e2e college journey (upload → check → confirm) |
| M.3 with AI configured, extraction produces a reviewable draft | ⏭️ Phase 3 | AI layer not built yet; the `DraftStructurer` hook and review screen exist (E-35) |
| M.4 CRUD through the full stack; exam date/portion changes emit `ExamChangedEvent`; dates in the user's timezone across midnight | ✅ | `AcademicIntegrationTest` (9), `PlanIntegrationTest`, `UserCalendarTest`, `UserTimeServiceTest`; e2e |
| M.5 plan fits minutes; revision days; prerequisites first; triage reported; replans never touch finished items; reasons recorded; mode switch; readiness and mastery separate | ✅ | `ExamPlannerTest` (9, fixed `Clock`), `PlanIntegrationTest` (6), `PlanDiffTest` (2); e2e plan + tick + reload |
| M.6 origin labels always visible; filters; pattern counts correct; no guarantee language anywhere | ✅ | `PatternCounterTest` (3), `QuestionIntegrationTest` (2), `NoGuaranteeLanguageTest` (scans backend + frontend sources); Vitest and e2e show the label and the caveat |
| M.8 goal from a curated track and roadmap saved without AI; progress persists | ✅ | `SkillIntegrationTest`, `SkillPlannerTest` (6); e2e skills journey (tick survives refetch) |
| M.8 AI custom-goal roadmap; AI graph cycle repair | ⏭️ Phase 3 | API answers 503 `AI_NOT_CONFIGURED` / 501 `COMING_LATER`; UI shows "Coming later"; manual-builder loop check tested (`PrerequisiteCheckTest`) |
| M.9 at least one project template per curated track; milestone completion updates progress, idempotent | ✅ (XP part ⏭️ Phase 6) | `SkillIntegrationTest.milestoneSubmissionAndSelfCheckAreIdempotentAndCompleteTheProject`; e2e self-check completes a milestone. XP is awarded from that single transition once M.18 exists (E-39) |
| Manual and upload paths work | ✅ | e2e college journey (typed syllabus + uploaded calendar) on desktop and Pixel 7 |
| Exam plan generates, triages and replans with reasons | ✅ | see M.5 |
| Skill goal + roadmap from a curated track works | ✅ | e2e skills journey |
| Cross-user isolation for all new resources | ✅ | `anotherStudentCannotSeeOrChangeMyData` (subjects, units, topics, exams, events, marks, calendar), `privateDocumentsAreNeverVisibleToAnotherStudent`, `anotherStudentCannotSeeOrChangeMyPlan` (incl. roadmap items), `editingIsOwnOnlyAndVersioned` (questions, patterns), `anotherStudentCannotSeeOrChangeGoalsConceptsRoadmapsOrProjects` |
| Demo data clearly labelled, demo profile only | ✅ | `DemoDataIntegrationTest` (2); `SampleBadge` |
| Accessibility: no serious/critical axe violations on setup, exam plan, question bank, track and roadmap pages | ✅ | axe checks inside `e2e/phase2.spec.ts` |

## Tests executed for Phase 2 (all run and seen to pass on 2026-12-06)
| Suite | Command | Result |
|---|---|---|
| Backend unit + integration (Testcontainers PostgreSQL 16) | `cd backend && ./mvnw -q -o verify` | **138 run, 0 failures, 0 errors, 0 skipped** — exit 0 |
| Frontend unit/component (Vitest + MSW) | `cd frontend && npm test -- --run` | **32 passed** (11 files) |
| Frontend lint | `npm run lint` | 0 errors, 0 warnings |
| Frontend type check | `npm run typecheck` | 0 errors |
| Production build + bundle budget | `npm run build && npm run size` | initial load **175.6 KB gzipped** (budget 250 KB); all chunks 241.8 KB |
| End-to-end (Playwright + axe, real backend + DB, `AI_PROVIDER=none`) | `npx playwright test --trace off` | **10 passed** (5 tests × desktop 1280×800 and Pixel 7) |
| Manual smoke (curl through the Vite proxy, signed in) | — | register 201; status DB UP / AI NOT_CONFIGURED; 11 tracks listed; profile 204 before set-up; AI question helper 503 `AI_NOT_CONFIGURED` with a plain message |
| Live AI tests | — | **not executed** (no AI key during the build, by agreement) |
| Demo profile in a running app (`APP_DEMO_DATA=true`) | — | **not executed by hand**; covered by `DemoDataIntegrationTest` |

## Known issues / notes (Phase 2)
- Nine skill categories are starters without topics (E-42); curated content for more tracks is Phase 4 (M.24).
- Images and Word files can be uploaded and downloaded but not read; scanned-PDF reading (OCR) is "Coming later".
- Readiness uses 0.75 × mastery until exam-style practice exists (E-33); mastery is mostly NOT_STARTED until Phase 5.
- XP for milestones and plan sessions arrives with M.18 (Phase 6).

## Next steps (Phase 3)
1. AI layer (D.9): provider interface, gateway with budgets and logging, structured outputs, prompt templates, test-profile stub.
2. Companion (M.15): settings already exist; panel, context builder, tutor policy, streaming, disabled-AI mode.
3. AI paths: extraction drafts (M.3, via `DraftStructurer`), PYQ concept suggestions (M.6), custom-goal roadmaps (M.8), connections (M.21).

---

# Phase 1 record

## Phase 1 deliverables
| Item | Status | Where |
|---|---|---|
| Repository scaffold, `.gitignore`, `.env.example`, `docker-compose.yml` (PostgreSQL + optional Judge0 profile) | ✅ | root |
| Maven backend with wrapper, profiles dev/test/demo/prod, `-Pprod-bundle` | ✅ | `backend/` |
| Flyway V1 baseline, V2 learning core, V3 companion settings | ✅ | `db/migration/` (renumbering → `DATABASE.md` §2) |
| JDBC base classes (`BaseJdbcRepository`, `JsonbSupport`, `SqlBuilder`) | ✅ | `common/jdbc` |
| Global exception handling (RFC 7807 + `code`, `errors[]`, `traceId`) | ✅ | `common/exception` |
| Security: register/login/logout/me, CSRF (SPA cookie), JDBC sessions, roles, login rate limit, admin bootstrap | ✅ | `auth/`, `common/security` |
| Profile, preferences, onboarding, password change, companion settings APIs | ✅ | `user/`, `companion/` |
| `/api/system/status`, `/api/system/coming-later`, startup summary line | ✅ | `system/` |
| Dashboard API with real (empty) aggregates and a next step based on onboarding intent | ✅ | `intelligence/` |
| Design system (tokens light/dark, AA colours, components, 8 original avatar SVGs) | ✅ | `frontend/src/design-system`, `public/avatars` |
| App shell: sidebar (desktop), icon sidebar (tablet), bottom nav + "More" sheet (mobile), section switcher, account menu, skip link | ✅ | `frontend/src/app` |
| Pages: landing, privacy notice, login, register (timezone detected + editable, 18+, privacy), 3-step skippable onboarding, dashboard, College & Skills entry pages, Settings (profile, learning, appearance, companion, password, data & privacy, connections), Help & status, Coming later, 404, error page | ✅ | `frontend/src/features` |
| `CLAUDE.md`, README first draft, `scripts/check-env.sh/.ps1`, `scripts/dev-start.sh/.ps1`, `docs/FUTURE_ENHANCEMENTS.md` | ✅ | |

## Acceptance criteria (Phase 1)
| Criterion | Result | Evidence |
|---|---|---|
| Register → onboarding → dashboard → logout → login works through React → Java → JDBC → PostgreSQL | ✅ | Playwright `journey.spec.ts` (desktop + mobile) against the real backend and database |
| Session survives a backend restart | ✅ | Manual check with curl: signed in, restarted the backend, `GET /api/auth/me` still 200 (sessions in `spring_session`) |
| Protected routes and APIs are guarded | ✅ | `SecurityIntegrationTest` (401 JSON on every protected API, 403 for students on admin APIs); Vitest `guards.test.tsx`; e2e checks `/app` → `/login` after sign-out |
| System status shows DB UP and AI NOT_CONFIGURED honestly | ✅ | `SystemStatusIntegrationTest`; startup log line; Help page / Settings › Connections |
| Light/dark themes and mobile layout work | ✅ | e2e dark-theme test (persists after reload) and layout test (bottom nav on Pixel 7, sidebar on desktop, no horizontal scroll) |
| No dead buttons | ✅ | Unbuilt areas are non-link "Later"/"Coming later" items (E-31); reviewed every page; Vitest checks the Coming-later page has no buttons or links |
| Tests for auth, security, exception mapping and repositories pass | ✅ | see below |
| Onboarding can be skipped entirely and the dashboard still works | ✅ | Vitest `OnboardingPage.test.tsx` (sends `{}`), e2e layout/theme tests use "Skip setup" |
| Accessibility: no serious/critical axe violations on landing, register, dashboard, settings (dark) | ✅ | axe checks inside the e2e tests |

## Tests executed — Phase 6 checkpoint (run once, 2026-12-08)
| Suite | Result |
|---|---|
| Backend `./mvnw -B -o verify` | **243 run, 0 failures, 0 errors, 1 skipped** — BUILD SUCCESS (first full run had 1 failure, `MeIntegrationTest.onboardingAnswersAreSaved`; fixed in `DashboardService`, then verify re-run in full) |
| Frontend Vitest | **53 passed** (16 files) |
| Lint / typecheck | 0 errors / 0 errors |
| Build + budget | initial load **180.9 KB gzipped** (budget 250 KB) |
| Playwright + axe (desktop + Pixel 7) | **26 passed** (first run had 6 failures: an axe label-mismatch on the dashboard streak chip and a changed empty-state string; fixed, full suite re-run) |
| Live AI, Judge0 | **not executed** |

## Earlier checkpoint — Phase 1 tests (run and seen to pass on 2026-12-05)
| Suite | Command | Result |
|---|---|---|
| Backend unit + integration (Testcontainers PostgreSQL 16) | `cd backend && ./mvnw -B -o verify` | **65 run, 0 failures, 0 errors, 0 skipped** — BUILD SUCCESS |
| Frontend unit/component (Vitest + MSW) | `cd frontend && npx vitest run` | **27 passed** (9 files) |
| Frontend lint | `npx eslint .` | 0 errors, 0 warnings |
| Frontend type check | `npx tsc -b --noEmit` | 0 errors |
| Production build + bundle budget | `npm run build && npm run size` | initial load **173.6 KB gzipped** (budget 250 KB); all chunks 195.2 KB |
| End-to-end (Playwright + axe, real backend + DB) | `npx playwright test --trace off` | **6 passed** (3 tests × desktop 1280×800 and Pixel 7) |
| Environment check script | `bash scripts/check-env.sh` | runs; correctly reports tools, `.env`, ports, DB login |
| Live AI tests | — | **not executed** (no AI key during the build, by agreement; AI arrives in Phase 3) |
| `scripts/check-env.ps1`, `scripts/dev-start.ps1` | — | **not executed** (no PowerShell in this Linux environment) |
| `scripts/dev-start.sh` | — | **not executed as a whole** (its steps — compose, `mvnw spring-boot:run`, `npm run dev` — were each run separately) |

## Known issues / notes
- The main JS chunk is 541 KB uncompressed (175 KB gzipped): within budget; split vendor chunks later if it grows.
- `docker-compose.full.yml` (app + DB) is planned for the release phase (README §14 says so).
- The "Pause skill suggestions" switch is saved now; the dashboard balance rule that uses it arrives with the
  lane logic (M.19, Phase 6/7). Today there are no skill suggestions to hide.
- `README.md` sections 7 (AI), 8 (code runner) and 15 (troubleshooting) are first drafts and will be completed
  in the phases that build those features and in the release phase.

## Next steps that were planned for Phase 2 (done)
1. V4 academic migration (academic profiles, documents, extraction jobs, academic events, exams, portions, marks).
2. Catalogue APIs (institutions/programmes/regulations, "add a missing college").
3. Document upload (PDF/text) → extraction (PDFBox; AI extraction when configured, manual entry otherwise) → review screen → confirm.
4. Syllabus pages (subjects, units, topics), academic calendar, exams with verification badges.
5. Demo profile with clearly labelled SAMPLE DATA; replace the "Coming later" semester-setup card with the real flow.
