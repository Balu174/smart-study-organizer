# Testing guide

How the tests are organised, how to run them, and how to add new ones. The numbers from the latest
full run are in [`TEST_REPORT.md`](TEST_REPORT.md).

There are three layers:

| Layer | Tools | Where | Needs |
|---|---|---|---|
| Backend (unit + integration) | JUnit 5, AssertJ, Testcontainers (real PostgreSQL 16), JaCoCo | `backend/src/test/java/com/smartstudy/<feature>/` | JDK 21, **Docker running** |
| Frontend (component) | Vitest, Testing Library, MSW (fake API in the browser) | `frontend/src/**/*.test.ts(x)`, helpers in `frontend/src/test/` | Node 22.22+ |
| End-to-end | Playwright 1.63 (Chromium), axe-core accessibility scans | `frontend/e2e/*.spec.ts` | PostgreSQL running; backend + Vite (started for you) |

## 1. Running the tests

### Backend

```bash
cd backend
./mvnw verify            # all tests + coverage report; add -o when offline
./mvnw test -Dtest=MasteryIntegrationTest        # one class
./mvnw test -Dtest='Mastery*'                    # a group
```

- Integration tests start their own throw-away PostgreSQL container (Testcontainers), run every Flyway
  migration on it and use the `test` profile. They do **not** touch your development database.
- One container (`postgres:16-alpine`) is started once per test run in `IntegrationTestBase` and shared by
  all integration test classes. To use an existing database instead, set `TEST_DB_URL`,
  `TEST_DB_USERNAME` and `TEST_DB_PASSWORD` (use a throw-away database: tests write to it).
- Coverage report after `verify`: `backend/target/site/jacoco/index.html` (open it in a browser).
- Results per class: `backend/target/surefire-reports/`.

### Frontend

```bash
cd frontend
npm run lint             # ESLint
npm run typecheck        # TypeScript, no output files
npm test -- --run        # Vitest once (without --run it keeps watching)
npm test -- --run src/features/college           # one folder
npm run build && npm run size                    # production build + 250 KB gzip budget check
```

### End-to-end

```bash
docker compose up -d postgres      # the database must be running
cd frontend
npx playwright install chromium    # once
npm run e2e                        # = playwright test --trace off
npx playwright test e2e/phase7.spec.ts --project=desktop   # one file, one project
npx playwright show-report         # the HTML report of the last run
```

`npm run e2e` reuses a backend on :8080 and Vite on :5173 if they are already running; otherwise it starts
both. Each test registers its own new student (random e-mail), so tests do not depend on each other or on
demo data. Two projects run every test: **desktop** (1280×800 Chrome) and **mobile** (Pixel 7). Tests that
only make sense on one size are skipped on the other, and the report says so.

To debug a failing e2e test, run it again with tracing on: `npx playwright test e2e/x.spec.ts --trace on`.

## 2. What is covered where

### Backend (by package)

| Package | What the tests prove |
|---|---|
| `auth`, `user`, `common.security` | Register, login, logout, session fixation, CSRF, password policy, BCrypt, rate limiting, CORS, `mustChangePassword` |
| `common` | RFC 7807 error format, `SqlBuilder` allow-list, version conflicts, **cross-student isolation** (`CrossUserIsolationIntegrationTest`: a second student gets 404 on ~40 endpoints that address the first student's rows, and sees none of their data in lists, dashboard, progress or export) |
| `academic`, `document`, `question`, `storage` | Subjects/exams, upload validation by real file contents, extraction jobs, the student-confirm step, question bank |
| `planner` | Exam plans, sprint mode, missed-session sweep, reschedule, plan-change explanations |
| `mastery`, `intelligence`, `skills`, `practice`, `studio` | Mastery states and events, replanning (**learned faster** and **took longer**), knowledge map, gap diagnosis, next-activity ranking, practice sessions, hints, code questions, lessons |
| `motivation`, `resource`, `companion`, `support` | XP only for learning, streaks, rewards, curated resources and feedback, companion conversations |
| `ai` | The gateway's budgets, rate limits, retry and JSON repair (with a fake provider), and the two real HTTP providers against a **local fake HTTP server** (`ProviderHttpTest`: request shape, parsing, 401, timeout) |
| `admin`, `system`, `demo`, `seed` | Admin-only endpoints, password reset by an admin, system status, demo data only with the `demo` profile, seed content loads and is valid |

AI test doubles live only in the `test` profile. No test calls a real AI provider or a real Judge0.

### Frontend (Vitest)

One test file per feature area under `src/features/*/`, plus `src/app/guards.test.tsx` (sign-in,
onboarding and forced-password-change redirects) and `src/lib/api/*.test.ts` (API client, CSRF header,
error parsing). MSW handlers in `src/test/server.ts` stand in for the backend; `src/test/render.tsx`
wraps a component with the router and query client.

### End-to-end (Playwright)

| File | Journey |
|---|---|
| `journey.spec.ts` | Register → onboarding → dashboard → sign out → sign in; bottom navigation on mobile vs sidebar on desktop; dark theme survives a reload |
| `phase2.spec.ts` | College: semester, syllabus, exam plan, checking a document, past-paper question. Skills: curated track, roadmap, ticking a session, starting a project |
| `phase3.spec.ts` | Companion with AI off (honest greeting, working links, Alt+K, no dead chat box); streaming client with a mocked event stream; fits 360 px |
| `phase4.spec.ts` | Curated lesson, inline check, practice session and results with no AI; a topic without a written lesson offers practice, never a fake lesson; 360 px fit |
| `phase5.spec.ts` | Gap check: Nested loops → finds Loops → teaches it → re-checks → returns |
| `phase6.spec.ts` | Resources, rewards, data export and account deletion |
| `phase7.spec.ts` | XP/streak only from real learning (survives reload and signing in again); another student's document URL shows "Page not found"; **responsive pass** at 360, 390, 768, 1280 and 1440 px over 11 pages (no sideways scrolling, screenshots saved to `e2e/screenshots/`, axe scan at 360 px) |

Accessibility: several specs scan pages with axe-core using the WCAG 2.0/2.1 A and AA rule tags; a test fails on any violation.

## 3. Writing a new test

**Backend integration test**

```java
// IntegrationTestBase already carries @SpringBootTest, @AutoConfigureMockMvc and @ActiveProfiles("test").
class MyFeatureIntegrationTest extends IntegrationTestBase {
    @Autowired MockMvc mvc;

    @Test
    void studentSeesOnlyTheirOwnThing() throws Exception {
        ApiClient a = new ApiClient(mvc);
        a.registerNewStudent("Student A");       // signed in, with a CSRF token
        ApiClient b = new ApiClient(mvc);
        b.registerNewStudent("Student B");

        String id = read(expect(a.postJson("/api/things", "{\"name\":\"x\"}"), 201), "$.id");
        expect(b.get("/api/things/" + id), 404);
    }
}
```

(`/api/things` is a made-up example. The helpers are in `backend/src/test/java/com/smartstudy/support/`:
`ApiClient`, `TestData.expect/read/body`, and `IntegrationTestBase`.)

Rules:
- Every new endpoint that reads or changes an owned row gets a **second-student 404** check.
- Test behaviour through the HTTP API where you can; unit-test pure logic (rankers, calculators) directly.
- Never call a real AI provider; use the test profile's fake.

**Frontend test:** render the app at a path with `renderApp('/app/...')` from `src/test/render.tsx`, override MSW
handlers with `server.use(...)` for the case you need, and find elements by role and label (as a screen
reader would), not by CSS class.

**E2E test:** register a fresh student with the helpers at the top of an existing spec. Do not depend on
demo data or on another test's leftovers.

## 4. Honesty rules for test results

- A test result counts only if it was **run and seen**. Record real counts in `TEST_REPORT.md` and `PROGRESS.md`.
- Never skip, disable or loosen a test to make a run green. If a test is wrong, fix the test and say why in
  the commit message.
- If something could not be run (no Docker, no network, no real AI key), say so in `TEST_REPORT.md`.
