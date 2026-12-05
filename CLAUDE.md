# CLAUDE.md — working rules for this repository

**First, read `docs/PROGRESS.md` (where the build stands) and `docs/DECISIONS.md` (what was agreed).**
The full specification is `docs/MASTER_PROMPT.md`; work phase by phase and update PROGRESS.md at each checkpoint.

## Stack
- Backend: Java 21, Spring Boot 4.2 (Spring Security 7, Jackson 3 — `tools.jackson.*`), **Spring JDBC only**
  (`NamedParameterJdbcTemplate`, no JPA/Hibernate), PostgreSQL 16, Flyway, Spring Session JDBC.
- Frontend: React 19 + TypeScript + Vite, react-router 8, TanStack Query, zustand, Radix primitives.
- Tests: JUnit 5 + Testcontainers (Docker needed), Vitest + Testing Library + MSW, Playwright 1.63 (+ axe).

## Commands
- Database: `docker compose up -d postgres` (values from `.env`, copied from `.env.example`).
- Backend: `cd backend && ./mvnw spring-boot:run` · tests: `./mvnw verify` (add `-o` when offline).
- Frontend: `cd frontend && npm run dev` (proxy `/api` → :8080) · `npm test -- --run` · `npm run lint` ·
  `npm run typecheck` · `npm run build && npm run size` (budget 250 KB gzipped) · `npm run e2e`.
- Environment check: `bash scripts/check-env.sh` (Windows: `scripts\check-env.ps1`).

## Where things live
- `backend/src/main/java/com/smartstudy/<feature>/` — package by feature (controller / service / repository / dto / model).
- `common/` — exceptions + `GlobalExceptionHandler` (RFC 7807 with `code`, `errors[]`, `traceId`), `jdbc/`
  (`BaseJdbcRepository`, `JsonbSupport`, `SqlBuilder`), `security/`, `time/`, `web/`.
- Migrations: `backend/src/main/resources/db/migration/V<n>__*.sql`. Never edit an applied migration; add a new one.
- Frontend: `src/design-system/` (tokens + components), `src/lib/api/` (client, endpoints, types),
  `src/app/` (router, shell, guards), `src/features/<area>/` (pages), `e2e/` (Playwright).

## Conventions
- Every query is parameterised; sorting goes through an allow-list (`SqlBuilder.orderBy`).
- Every owned row is checked against the current user in the repository query (`WHERE user_id = :userId`).
- Optimistic locking via a `version` column (`updateWithVersion` → 409 `CONFLICT_VERSION`).
- Times are stored in UTC; "today" is computed in the user's timezone (`UserTimeService`).
- UI: every data view has loading, empty (with a next action) and error (with retry) states; keyboard
  accessible; colour is never the only signal; 44 px touch targets.

## Honesty rules (non-negotiable)
- Never claim a test passed unless it was run and seen to pass. Record real counts in PROGRESS.md.
- Never fake AI output. Test doubles exist only in the `test` profile / Vitest MSW handlers.
- No button that looks functional but does nothing: unfinished features show "Coming later".
- Never invent URLs, academic data, exam dates or university rules. Sample data is labelled
  "SAMPLE DATA — not a real curriculum" and loads only with the `demo` profile.
- Secrets live only in `.env` (git-ignored) and server-side config — never in React, never committed,
  never requested in chat.

## Git
Commit and push at every checkpoint with a message starting `phase-N: ...`.
