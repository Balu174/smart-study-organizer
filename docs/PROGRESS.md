# Progress

> Next session: read `docs/MASTER_PROMPT.md`, this file, and `docs/DECISIONS.md` first, then continue.

## Current phase
**Phase 1 — Product foundation: COMPLETE (2026-12-05).** Next: **Phase 2 — College Learning core**
(academic profile, document upload + review, syllabus, calendar, exams, demo data).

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

## Tests executed (all run and seen to pass on 2026-12-05)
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

## Next steps (Phase 2)
1. V4 academic migration (academic profiles, documents, extraction jobs, academic events, exams, portions, marks).
2. Catalogue APIs (institutions/programmes/regulations, "add a missing college").
3. Document upload (PDF/text) → extraction (PDFBox; AI extraction when configured, manual entry otherwise) → review screen → confirm.
4. Syllabus pages (subjects, units, topics), academic calendar, exams with verification badges.
5. Demo profile with clearly labelled SAMPLE DATA; replace the "Coming later" semester-setup card with the real flow.
