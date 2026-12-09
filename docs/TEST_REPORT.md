# Test report — Phase 7 checkpoint

**Date:** 2026-12-09 · **Where:** a Linux cloud container (no Windows, no macOS, no real server).
**Environment:** OpenJDK 21.0.13, Maven 3.9.11 (wrapper), Node.js 22.23.5 / npm 10.9.9, Docker 29.9.3,
PostgreSQL 16 (`postgres:16-alpine`), Playwright 1.63.0 with the pre-installed Chromium.
**Configuration during all runs:** `AI_PROVIDER=none`, `CODE_RUNNER=none` (no AI key and no Judge0 were available).

Every number below comes from a run that was **executed and seen** in this session. Nothing is estimated.
How to run the suites yourself: [`TESTING.md`](TESTING.md).

## 1. Summary

| Suite | Command | Result |
|---|---|---|
| Backend unit + integration (Testcontainers PostgreSQL 16) | `cd backend && ./mvnw -B -o verify` | **252 run, 0 failures, 0 errors, 1 skipped** — BUILD SUCCESS (1 min 40 s) |
| Frontend unit/component (Vitest + MSW) | `npm test -- --run` | **54 passed** (16 files) |
| Lint | `npm run lint` | 0 errors, 0 warnings |
| Type check | `npm run typecheck` | 0 errors |
| Production build + bundle budget | `npm run build && npm run size` | initial load **181.6 KB gzipped** (budget 250 KB); all chunks 2 005.9 KB gzipped (lazy, loaded only when a page needs them) |
| End-to-end + accessibility (Playwright + axe, real backend and DB, desktop 1280×800 + Pixel 7) | `npx playwright test --trace off` | **31 passed, 1 skipped**, 0 browser console errors |
| `npm audit` | `npm audit` | 0 vulnerabilities |
| Environment check | `bash scripts/check-env.sh` | 11 OK, 1 warning (AI off, expected), 0 problems |

**The skipped tests (both on purpose):**
- Backend: `Judge0CodeRunnerTest` (live Judge0) — runs only when `JUDGE0_URL` is set. None was available.
- Playwright: the responsive pass in the `mobile` project — it sets its own five viewport sizes, so it runs once (desktop project).

**First run vs. final run (nothing hidden):** the first full Playwright run had **1 failure**:
`phase7.spec.ts` "another student's document address…" on desktop. Cause: a test-side race — the URL changed before
the lazily loaded review page had rendered, and the assertion text matched three elements of the previous page.
The assertion now waits for the review page's heading. The same run printed 17 React warnings
"`<div>` cannot be a descendant of `<p>`" from the design system's `Alert` (a real markup bug, fixed: its body is now
a `<div>`). The whole Playwright suite was then run again: 31 passed, 0 console errors.
The backend and Vitest suites passed on their first full run at this checkpoint.

## 2. Backend detail

- **46 test classes:** 19 integration test classes (117 tests, real PostgreSQL via Testcontainers, all 11 Flyway migrations)
  and 27 unit test classes (135 tests).
- **New in Phase 7 (9 tests):**

| Test | What it proves |
|---|---|
| `MasteryIntegrationTest.stillNeedingPracticeAfterThePlannedSlotReplansWithTookLonger` | The "topic took longer" replan trigger: a concept still at NEEDS_PRACTICE after its planned date writes exactly one `TOOK_LONGER` plan change (and no `LEARNED_FASTER`); another student's answers add nothing to the first student's plan. |
| `CrossUserIsolationIntegrationTest` | A second student gets **404 on ~40 endpoints** that address the first student's documents, goals, roadmap, practice sessions, conversations, resources, gap checks and knowledge map, and sees none of that data in lists, dashboard, progress, recommendations or the data export. The first student's data is unchanged afterwards. |
| `PasswordResetIntegrationTest` | Admin password reset (R-05): students get 403; weak password, unknown e-mail and own account are refused; the old session and old password stop working; the student must choose a new password; the audit row has no password in it. |
| `CorsConfigTest` (2) | No CORS when no origins are set; with origins, only those are allowed, with credentials, and `If-Match` is an allowed header (it was missing — see `SECURITY_PRIVACY.md`). |
| `ProviderHttpTest` (4) | The two real AI provider classes against a **local fake HTTP server**: request path, headers and body; response parsing; HTTP 401 → `AI_PROVIDER_ERROR` without the key in the message; a timeout → `AI_TIMEOUT` (this was a bug, fixed). |

- `PlanIntegrationTest` was extended: an exam within 30 days without a plan now shows a "Make a study plan" dashboard item, which disappears once a plan exists.

**Coverage (JaCoCo, lines / branches)** — total **86.3 % / 65.8 %**. For the packages MASTER_PROMPT asks to be ≥ 80 %:

| Area | Package(s) | Lines | Branches |
|---|---|---|---|
| Learning | `studio` / `mastery` | 80.3 % / 87.2 % | 48.9 % / 69.6 % |
| Planner | `planner` | 93.9 % | 72.8 % |
| Assessment | `practice` / `question` | 82.7 % / 95.2 % | 63.2 % / 81.4 % |
| Motivation | `motivation` | 93.0 % | 71.5 % |
| Intelligence | `intelligence` | 86.5 % | 68.6 % |

All five areas are at or above 80 % **line** coverage. **Branch** coverage is lower everywhere (49–81 %); the 80 % aim is
not met for branches. Packages below 80 % lines: `ai` 68.1 % (live-provider paths cannot run without a key), `catalog`
70.9 %, `resource` 74.5 %, `admin` 76.5 %, `academic` 79.5 %, `storage` 79.1 %.
Full report after `verify`: `backend/target/site/jacoco/index.html`.

## 3. Frontend detail

- Vitest: 16 files, 54 tests. New in Phase 7: `guards.test.tsx` "a student with a temporary password must choose a new one first".
- Playwright (16 tests × 2 projects = 32): `journey`, `phase2` … `phase7` specs (list in `TESTING.md`). New in Phase 7, `phase7.spec.ts`:
  - XP and streak appear **only** after a real answer (opening a lesson gives 0 XP), and survive a reload and signing in again.
  - Another student's document review address shows "Page not found" and none of the owner's text.
  - **Responsive pass:** 11 pages (dashboard, college, skills, learn, a lesson, skills map, progress, rewards, resources,
    settings, help) at 360×800, 390×844, 768×1024, 1280×800 and 1440×900: no page scrolls sideways at any width;
    33 screenshots (360, 768, 1440 px) saved in `frontend/e2e/screenshots/`; axe (WCAG 2.0/2.1 A + AA tags) on every page at 360 px: no violations.

## 4. Performance

| Measure | Target | Result |
|---|---|---|
| `GET /api/dashboard` for the demo student (demo profile, seeded data), 25 sequential calls on a warm backend | < 300 ms | min 25 ms · median 31 ms · p95 48 ms · max 51 ms |
| Initial JavaScript (gzipped) | ≤ 250 KB | 181.6 KB |

Measured with `curl` on the same machine as the backend and database (no network latency included).

## 5. Manual checks done in this phase

| Check | Result |
|---|---|
| **README walkthrough from a clean clone** (a fresh `git clone` into a new folder, `.env` copied from `.env.example`, a new empty Docker volume) | Followed README §3–§13 and CONNECTIONS ①–④ step by step: `docker compose up -d postgres` → healthy; `check-env.sh` → 0 problems; `./mvnw spring-boot:run` → 11 migrations applied, start-up line shown; `npm install` → 0 vulnerabilities; `npm run dev`; health `UP`; the Vite proxy answers `/api/...`. Then the §10 walkthrough in a real browser: register → skip setup → dashboard lanes → Python track → goal → learning path → lesson → check question answered (`attempts` count went up) → rewards → maps → semester setup → Help & status (*Working* / *Not connected*) → dark theme → sign out → sign in. After restarting the backend the browser was still signed in. |
| What the walkthrough found, and fixed | **(1) A fresh clone did not compile.** `.gitignore` had `storage/` (meant for uploads), which also hid the Java package `com/smartstudy/storage` — it had never been committed since Phase 2. Fixed (anchored ignore rules) and committed. **(2)** README §10 named three buttons wrongly (missing "Create goal"; "Learn" in the roadmap, not "Learn this"; "I'm stuck" is on a topic page). **(3)** The order of two start-up log lines. All corrected in the README. |
| **Single-jar production build** (README §14, DEPLOYMENT §1) | `./mvnw -Pprod-bundle -DskipTests package` built `smart-study-organizer-1.0.0.jar` (first ever run of this profile; it needs to download one Maven plugin online once). Run with `--spring.profiles.active=prod`: `/`, `/login`, `/app/college`, `/privacy` → 200; `/swagger-ui` and `/v3/api-docs` → 404 (off in prod); sign-in in Chromium works, the session cookie is `Secure; HttpOnly; SameSite=Lax`, and a deep-link reload works. `/privacy` returned 404 on reload before this phase's fix. |
| Seed content review | 10 factual or wording fixes in the Python and Excel lessons and questions (`DECISIONS.md` E-76). All 15 CODE model answers were run against their own tests: all pass. |
| Dead controls scan | Every `onClick` and link was traced to a real action or route. Stale "Coming later" texts and a missing feature that the UI promised (admin password reset) were fixed; details in `PROGRESS.md`. |
| Security review (D.8) | Results in `SECURITY_PRIVACY.md`. |

## 6. Not run, and why

| Not run | Why | What covers it instead |
|---|---|---|
| Any call to a **real AI provider** (Anthropic or OpenAI-compatible) | No API key in this environment, by agreement; keys are never requested in chat. | `ProviderHttpTest` checks both provider classes against a local fake HTTP server; gateway logic is tested with the test-profile fake. AI output quality is **unverified**. |
| **Live Judge0** (`Judge0CodeRunnerTest`) and the local Judge0 compose profile | No Judge0 server; the Judge0 image needs privileged containers. | The "no runner" path is tested (`Judge0CodeRunnerTest` disabled-runner case and the e2e practice flows). The Judge0 request/response code has **no** automated test. |
| `scripts/check-env.ps1`, `scripts/dev-start.ps1` | No PowerShell in this Linux environment. | The bash versions were run. |
| `scripts/dev-start.sh` as a whole | Each of its steps was run separately instead. | — |
| Windows and macOS setup steps in the README | Only Linux was available. | Commands were checked against each tool's documentation, not executed. |
| Firefox / Safari (WebKit) | Only Chromium is installed. | — |
| A real deployment (HTTPS proxy, managed PostgreSQL, backups, systemd) | No server. `DEPLOYMENT.md` is written but not executed; only the jar build and a local prod-profile run were tested. | — |
| `docker-compose.full.yml` | Does not exist yet (Phase 8, packaging). | — |
| Penetration test, backend dependency CVE scan (e.g. OWASP Dependency-Check) | Not available offline in this environment. | `npm audit` (0 vulnerabilities); the manual D.8 review. |
| Load test (many students at once) | Out of scope for this phase. | Single-user dashboard timing above. |
| Screen-reader testing with NVDA / VoiceOver / TalkBack | No screen reader available. | axe scans; all e2e and Vitest tests find elements by role and label, as a screen reader would; the Alt+K shortcut is tested. |
| **Testing with real students** | Cannot be done by the builder. | `PILOT_VALIDATION_PLAN.md` describes how the project owner can do it. |

## 7. Known issues

- Branch coverage is below 80 % in every package (see §2).
- The mobile bottom navigation has 4 items — Home, College, Skills, More (the specification mentions 5); the other destinations are under "More".
- The lesson "Explain simpler" and similar chips are disabled with an explanation when AI is off — they are visible but say why.
- The privacy page does not name who runs a pilot or how to contact them; whoever runs a pilot must add this (DEPLOYMENT §10).
- All AI-dependent features (AI lessons, document structuring, written-answer feedback, companion chat) were never run against a real model.
