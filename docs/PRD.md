# Product Requirements Document — Smart Study Organizer (Release 1)

> **One Student. Two Learning Journeys. One Personal AI Companion. One Adaptive Learning Ecosystem.**

Status: **Phase 0 draft — awaiting the person's approval.** Source of truth: `docs/MASTER_PROMPT.md`.
This PRD reorganises that specification; where they ever disagree, the master prompt wins.

Contents
1. Understanding of the vision and how features relate
2. Confirmed product decisions
3. Engineering defaults
4. Conflicts between features and how they are resolved
5. Recommendations awaiting approval (incl. missing capabilities & complexity review)
6. Risks
7. Phase dependencies
8. Open questions
9. Future enhancements

---

## 1. Understanding of the vision

### 1.1 In one paragraph
A college student in India (default timezone Asia/Kolkata, per-user setting) gets one account with two learning
journeys. **College Learning** turns their syllabus, calendar, marks scheme and past papers into an organised,
trustworthy map of what to learn and a realistic exam plan. **My Skill Development** lets them pursue their own
goals (Python, Excel for finance, …) with roadmaps, practice and projects. Both are served by one **shared
learning engine**: a Studio that actually teaches (lessons, worked examples, checks, coding), a practice engine
that grades, a rule-based adaptive engine that turns graded evidence into mastery states and teaching
adjustments, a dependency graph that finds missing prerequisites, a companion/tutor that knows the student's
context, a resource organiser, and gentle motivation that rewards only real learning. Success is measured by
learning outcomes (understanding, retention, exam preparation, gap detection), not screen time.

### 1.2 The core loop (how every feature connects)

```mermaid
flowchart LR
  subgraph Inputs
    A1[Academic docs<br/>syllabus, calendar,<br/>marks, PYQs] -->|extract / manual + confirm| A2[Curriculum:<br/>subjects→units→concepts]
    S1[Skill goal] -->|curated track / AI / manual| S2[Skill concept graph]
  end
  A2 --> G[Dependency graph]
  S2 --> G
  G --> P[Planner / Roadmaps<br/>exam plan · skill roadmap]
  P --> N[Central intelligence<br/>MUST · SHOULD · EXPLORE]
  N --> L[Studio lesson]
  L --> Q[Practice / quiz / written / code]
  Q -->|AttemptGradedEvent| M[Mastery engine<br/>evidence → state]
  M --> AD[Adaptation rules]
  AD -->|step up/down, style, pace| L
  AD -->|3 failures + weak prereq| GD[Gap diagnosis]
  GD --> L
  M --> R[Exam readiness]
  M -->|ConceptStateChanged| P
  M --> X[XP · streak · badges · missions]
  Q --> X
  M --> PR[Progress page]
  C[Companion / Tutor] -.context.-> M & P & L & Q
  RS[Resources + recommendations] -.supplement.-> L
```

Key relationships:
- **Concept** is the shared unit: an academic topic or a skill concept (separated by `domain`). Lessons,
  questions, mastery, prerequisites, resources and roadmap items all attach to concepts.
- **Evidence flows one way**: attempts → mastery → (adaptation, readiness, planner, motivation, progress).
  Nothing else (opening a lesson, watching a video, ticking a box) can raise mastery.
- **The planner and roadmaps consume mastery**; **NextActivityService consumes everything** to answer "what
  next?" across both sections.
- **The companion reads** (through Java's ContextBuilder) but **never writes**; it suggests actions the
  student clicks.
- **AI is an optional accelerator** at well-defined points (extraction, lesson generation, written feedback,
  roadmap proposals, mapping, tutoring). Every AI point has a non-AI path.

### 1.3 Users and roles
- **Student** (18+, default role) — owns all their data.
- **Admin** — verifies shared academic data and catalogue entries, reviews content reports, curates
  resources, sees AI cost. Cannot browse student content.

---

## 2. Confirmed product decisions

Everything in MASTER_PROMPT Parts B, C and M is confirmed. Summary by area (module numbers refer to Part M):

**Foundation** — register/login/logout/me, 18+ and privacy consent, ≤3 skippable onboarding screens, default
companion "Nova", dashboard with one clear next step; academic setup never forced (M.1).

**College Learning** — academic profile with catalogue type-ahead and student-added unverified entries; exact
curriculum matching rule; verification badges everywhere (M.2). Private document upload with magic-byte checks,
async extraction (PDFBox → optional AI → review → single-transaction confirm), scanned-PDF honesty, manual entry
always available, versioning, opt-in sharing of structured facts only with admin verification (M.3). Syllabus
explorer, calendar (month/agenda), exams with portions and patterns, marks distribution (M.4). Deterministic exam
planner with three modes, triage that tells the student what was deprioritised, stable replanning with written
reasons, readiness separate from mastery (M.5). PYQ bank with origin labels, concept tagging, frequency patterns
with "cannot be guaranteed" wording (M.6). Written-answer feedback with rubrics, AI estimate label, self-evaluation
fallback, server-autosaved drafts (M.7).

**My Skill Development** — explore categories and curated tracks, "add my own subject", guided goal form,
roadmaps from curated track (+ optional placement check) / AI proposal (validated DAG, student-edited) / manual
builder, projected completion date (M.8). Exercises and projects with milestone checklists (M.9).

**Shared ecosystem** — Studio with typed lesson blocks, curated + AI lessons with caching rules, teaching
strategies per subject category, seven lesson controls, completion ≠ mastery (M.10). Coding practice via
CodeMirror + Judge0 or honest "not executed" review/self-check (M.11). Practice engine with ten evaluators, hints,
solutions, rule-based mistake analysis, quizzes and mock exams (M.12). Rule-based adaptive engine: outcome table,
EMA score, error classifier, EnumMap state machine, spaced review, adaptation rules, student overrides,
"Why?" transparency (M.13). Dependency graph (cycle rejection, topo sort, frontier), two separate knowledge maps,
coverage board for theory subjects, 7-step gap diagnosis (M.14). Companion/tutor with customisation, 8 original
avatars, context builder, versioned tutor policy, hints-only during graded attempts, suggested actions, honest
no-AI mode (M.15). Mode-aware curiosity hooks and a non-interrupting EXPLORE lane (M.16). Resource organiser and
rule-ranked recommendations with "Why this?", no invented URLs, AI search suggestions labelled as searches
(M.17). Streaks with rest days/freezes/repair, idempotent capped XP, ~12 badges, 3 daily missions, weekly goal,
in-app reminders only (M.18). NextActivityService with lanes and balance rule; four-question dashboard (M.19).
Progress page per section (M.20). College↔skill connections that never merge mastery (M.21). Settings, data
export/delete, admin console (M.22).

**Non-functional** — Java/Spring Boot core, Spring JDBC only, PostgreSQL, React without business logic, secrets
server-side, mobile-first (360 px+), WCAG 2.2 AA, ≤250 KB initial JS gzipped, DPDP-aligned privacy design (not
legal advice), prompt-injection defences, honest tests and docs, verified ZIP.

---

## 3. Engineering defaults
See `docs/DECISIONS.md` §2 (E-01 … E-24). Highlights: Spring Boot **4.2.0**, Java 21, Flyway, Testcontainers
(Docker works here), cookie sessions in PostgreSQL, Vite + React + TS, CSS Modules + tokens, provider-agnostic AI
over `java.net.http`, `AI_PROVIDER=none` during the build, Judge0 behind an interface, single-jar prod build.

---

## 4. Conflicts between features and their resolution

| # | Conflict | Resolution |
|---|---|---|
| 1 | "The AI must actually teach" vs "useful without an AI key" | Teaching is done by the **platform**, not only by the LLM: curated seed lessons and questions (Python track fully authored, Excel starter), deterministic evaluators, rubric self-evaluation, manual data entry, planners, maps and resources all work without AI. Where only AI could help (lesson for an uncurated concept), the UI says so plainly ("AI lessons need setup") and offers practice/resources instead — never a fake lesson. |
| 2 | Exam readiness vs mastery | Two separate computations and displays. Mastery = long-term, evidence-based understanding per concept (M.13). Readiness = exam-specific estimate combining mastery with recent exam-style performance, weighted by marks (M.5), always labelled "a guide, not a prediction of your marks". Shown side by side, never merged. |
| 3 | Adaptive replanning vs plan stability | Stability rules: only future, non-completed items change; minimal diff; ≤1 automatic replan per day (except exam date/portion changes); >20% moved needs "Accept / Keep my plan"; every change writes a human-readable `plan_change`. |
| 4 | Curiosity vs exam focus | Mode-aware: in Exam Sprint/Preparation hooks shrink to one-liners on the exam topic and EXPLORE collapses; in Deep/Skill modes they are fuller. EXPLORE never interrupts (no pop-ups/modals; dismissible; "Not now"). |
| 5 | Shared academic data reuse vs privacy/copyright | Files are always private. Only structured facts (subjects/units/topics/exam pattern) can be shared, opt-in, and only after admin review; exact-match curriculum rule prevents cross-curriculum leakage; badges always show provenance. |
| 6 | Gamification vs genuine learning | XP and streaks only from graded/evidenced actions; idempotent ledger; 300 XP/day practice cap; no XP for repeats within 24 h; rest days, freezes and repair; encouraging tone; one reminder banner per day max. |
| 7 | Rich visuals vs low-end phones | Lazy-load Mermaid/KaTeX/React Flow/Recharts/CodeMirror; list views default on small screens; bundle budget measured at every checkpoint; SVG assets; gzip; TanStack Query caching. |
| 8 | Personalised AI lessons vs cost/caching | Cache and reuse only for curated/shared concepts; private concepts/documents are generated per student and never shared; per-user and global token budgets. |
| 9 | Student control vs adaptive engine | Overrides (pace, difficulty, style) always win and are recorded; adaptations are explained ("Adapted for you · Why?"). |
| 10 | Tutor helpfulness vs assessment integrity | Server tells the prompt whether a graded attempt is active; hints only until submission. |
| 11 | Section separation vs "one ecosystem" | One engine and one set of tables, partitioned by `domain`; maps, goals, roadmaps and progress are queried per domain; connections are shown as suggestions only and never update the other domain's mastery. |

---

## 5. Recommendations awaiting approval

Nothing below is implemented until approved. Format: **problem · why it matters · severity · if ignored ·
recommendation**.

### 5.1 Missing capabilities (beyond those the spec already added)

**R-05 Password recovery.** The spec has no email sending, so a student who forgets their password is locked
out. · Real students forget passwords in week one. · **Medium.** · Support burden; lost learning records. ·
**Add admin-assisted reset**: admin sets a one-time temporary password from the console; the student must change
it at next login. Self-service email reset is added to future enhancements alongside email notifications.

**R-06 "Report a problem with this academic data".** Content reports cover lessons/questions/resources, but not
curriculum/exam/calendar facts, which are the most trust-sensitive data. · Wrong exam dates harm students. ·
**Medium.** · Errors in shared curricula propagate silently. · **Extend content reports** to target types
`CURRICULUM`, `EXAM`, `ACADEMIC_EVENT` (small change: one CHECK constraint + one button).

Other small gaps I will handle as engineering details (no approval needed, they don't change scope): account
"change password" in Settings; session list "sign out everywhere" (reuses Spring Session); a request-ID header on
every response for support; an `/api/system/status` banner when the DB is down.

### 5.2 Complexity review (no cuts proposed — only simplifications of *how*)

The first-release scope is large but internally consistent; every module serves a B.4 outcome. I do **not**
recommend removing any feature. I recommend these implementation simplifications:

**R-02 Mock-exam choice rules.** Automatically enforcing "answer any 5 of 8, at least 2 from Section B" is fiddly
and error-prone. · Affects only mock-exam scoring. · **Low.** · Possible scoring bugs. · Release 1 shows choice
rules as text and scores all answered questions; enforced choice logic goes to "Advanced examination simulation"
(already a future item).

**R-03 Manual roadmap ordering** with accessible up/down buttons instead of drag-and-drop. · Drag-and-drop is
hard on phones and for keyboard users. · **Low.** · Accessibility failures. · Use buttons (drag optional later).

**R-04 Knowledge map on phones** defaults to list view below 768 px (graph view still one tap away). · React Flow
graphs are hard to use on 360 px screens. · **Low.** · Poor mobile UX. · As stated (the spec already hints at it).

**R-07 Curated content scope** exactly as specified (Python track full, Excel starter 6 concepts, demo B.Com
only under the demo profile). · Authoring accurate content is the largest manual effort. · **Medium.** · If more
is expected, the schedule slips. · Confirm this is enough.

**R-08 English-only UI** in release 1; AI answers can follow the preferred language. · Translation of UI and
curated content doubles authoring. · **Low.** · — · Confirm.

### 5.3 Delivery safeguard

**R-01 Phase-ordered delivery.** The spec is roughly the size of a multi-month team project. · A single build
session (or several) may run out of time/context. · **High.** · Risk of many half-finished modules, which would
violate "no fake functionality". · Build strictly phase by phase, each phase fully working and tested, and stop
at a clean checkpoint with PROGRESS.md updated if time runs out, rather than spreading effort thin. Phase-level
commits are pushed so nothing is lost.

---

## 6. Risks

| # | Risk | Why it matters | Sev. | If ignored | Recommendation |
|---|---|---|---|---|---|
| 1 | **Scope vs reliability** | ~25 modules, 60+ tables, 4 test layers | High | Fragile, half-working app | R-01 phase discipline; vertical slices; tests per slice; honest PROGRESS.md |
| 2 | **AI teaching accuracy** | LLMs can state wrong facts confidently | High | Students learn errors | Curated lessons first; AI lessons labelled "AI-generated · Report an issue"; report queue; cache only reviewed/shared; validated JSON |
| 3 | **AI extraction accuracy** | Wrong dates/marks/portions cause bad plans | High | Missed exams, mis-weighted plans | Confidence + source excerpt per item; dates/marks always "Please check"; mandatory confirmation; manual edit |
| 4 | **AI operating cost** | Per-student cost must stay sustainable (B.4 #9) | Medium | Unbounded bills | Two model tiers, per-user + global daily budgets, lesson/question caching, context trimming, usage log and admin cost view |
| 5 | **Academic data trust & copyright** | Sharing papers/syllabi may breach copyright; wrong shared data spreads | High | Legal exposure, loss of trust | Files never shared; facts only, opt-in, admin-verified; provenance badges; R-06 reporting |
| 6 | **Executing student code** | Arbitrary code execution on the server = compromise | High | Server takeover | Judge0 only (separate sandbox), never ProcessBuilder/JVM; disabled by default; size limits |
| 7 | **Mastery inflation & XP gaming** | Inflated states make the whole product dishonest | High | Meaningless progress, bad plans | Evidence-only rules, retention check ≥7 days for MASTERED, novel-question requirement, XP idempotency/cap/24h rule, unit tests |
| 8 | **Plan churn** | Plans that change daily feel unreliable | Medium | Students abandon plans | M.5 stability rules; plan_change explanations; accept/keep |
| 9 | **Privacy (DPDP) & minors** | Educational data is personal data; some college students are 17 | High | Regulatory and ethical exposure | 18+ gate, consent record, data minimisation, export/delete, AI data notice, audit log; docs state "not legal advice"; under-18 is future work |
| 10 | **Scanned PDFs** | Many Indian college syllabi are scans | Medium | Feature looks broken | Detect (text/page ratio), say so honestly, open manual entry; OCR is future |
| 11 | **Mobile performance** | Target users have budget Android phones and slow data | Medium | Unusable on target devices | Bundle budget, lazy loading, list views, self-hosted fonts, retries + offline banner |
| 12 | **Prompt injection via uploads** | A document could contain "ignore instructions…" | Medium | Bad extraction or tutor behaviour | Delimited untrusted blocks, system instructions, schema validation, student confirmation before any write |
| 13 | **Curated content authoring effort** | Accurate lessons/questions take time; errors erode trust | Medium | Thin or wrong content | Scope fixed by R-07; careful self-review; content reports |
| 14 | **Single-developer maintainability** | The person is learning; the codebase is large | Medium | Hard to change later | Package-by-feature, small services, JAVA_CONCEPTS_MAP, ARCHITECTURE, CLAUDE.md, tests as documentation |
| 15 | **Timezone bugs** | Streaks, missed sessions and "today" depend on local day | Medium | Broken streaks at 11:30 pm IST | `UserTimeService` + fixed `Clock` tests across midnight |
| 16 | **Framework version freshness** | Spring Boot 4.2 is recent; some libraries may lag | Low | Build breakage | Verify in Phase 1; fall back to newest compatible 4.x and record |

---

## 7. Phase dependencies

```mermaid
flowchart TD
  P0[Phase 0<br/>analysis & design] --> P1[Phase 1<br/>foundation: auth, shell,<br/>design system, base schema]
  P1 --> P2[Phase 2<br/>academic + skill foundations,<br/>planner, PYQ bank, seed loader]
  P2 --> P3[Phase 3<br/>AI layer + companion]
  P2 --> P4[Phase 4<br/>Studio, practice engine,<br/>evaluators, written, coding]
  P3 -.AI lesson gen,<br/>AI written feedback.-> P4
  P4 --> P5[Phase 5<br/>adaptive engine, maps,<br/>gap diagnosis, progress]
  P5 --> P6[Phase 6<br/>motivation, resources,<br/>dashboard intelligence, admin]
  P6 --> P7[Phase 7 hardening] --> P8[Phase 8 ZIP]
```

Notes:
- Phase 2's planner uses mastery states that are mostly NOT_STARTED until Phase 5 adds the full engine. To avoid
  rework, Phase 2 creates the `concept_mastery` table and a minimal `MasteryReadService`; Phase 5 adds the engine
  behind the same interface.
- Phase 4 emits `AttemptGradedEvent`; Phase 5 adds the mastery listener; Phase 6 adds XP/streak listeners
  (Observer pattern keeps them decoupled).
- The dashboard exists from Phase 1 (honest empty states) and gains lanes in Phase 6.
- Playwright e2e flows are added incrementally from Phase 2.

---

## 8. Open questions (also asked in chat, with recommended answers)

1. Which AI provider first? *(Recommended: Anthropic later; `none` during the build, as you said.)*
2. Docker available on your own computer? *(Recommended: install Docker Desktop — it makes PostgreSQL a one-line
   start. Not required; native PostgreSQL is documented.)*
3. Which university/college/programme for the demo and pilot? *(Recommended: keep the clearly-labelled sample
   "Demo University B.Com Sem 1" for now; for a real pilot, upload that college's real syllabus later.)*
4. Who is admin? *(Recommended: you, via `APP_ADMIN_EMAIL`/`APP_ADMIN_PASSWORD` in `.env`.)*
5. English-only UI OK? *(Recommended: yes — R-08.)*
6. Approve recommendations R-01 … R-08? *(Recommended: approve all.)*

---

## 9. Future enhancements
Exactly the M.23 list (Advanced AI Companion, Advanced Studio, Advanced Adaptive Intelligence, Advanced
Assessment incl. handwriting and scanned-PDF OCR, Advanced Resource Intelligence, Advanced Motivation, Advanced
Ecosystem) plus engineering-identified items: push/email notifications (and email-based password reset), full
offline mode, under-18 support with verifiable parental consent, separate Curiosity Engine, automatic enforcement
of exam choice rules (if R-02 approved), PWA app-shell caching if not stable in release 1. Each will be written up
in `docs/FUTURE_ENHANCEMENTS.md` and shown only on the in-app "Coming later" page.
