# Smart Study Organizer

> **Status: Phase 2 of 8 complete.** Accounts, onboarding, the dashboard and settings work end to end, and so do
> College Learning (semester set-up, syllabus, documents with check-and-confirm, calendar, exams with a
> day-by-day plan, question bank) and My Skill Development (tracks, goals, weekly roadmaps, projects).
> Lessons, practice and the AI companion arrive in later phases —
> see [`docs/PROGRESS.md`](docs/PROGRESS.md). Everything that is not built yet is labelled "Coming later" in the app.

## 1. What this app is

An AI-powered study organiser for college students with **two learning journeys** in one place:
**College Learning** (syllabus, subjects, exams, exam plans) and **My Skill Development** (anything you want to
learn on your own), plus one personal AI companion. Progress only moves when you *show* understanding.

### How the pieces connect

```
Browser ──► React app (Vite dev server, http://localhost:5173)
               │  every request to /api/... is forwarded (proxy) ──►
               ▼
           Spring Boot backend (Java 21, http://localhost:8080)
               │  JDBC through the HikariCP connection pool ──►
               ▼
           PostgreSQL database (port 5432)

Optional side connections from the backend:  AI provider (Anthropic / OpenAI)  ·  Judge0 code runner
```

| Arrow | What travels along it | Configured in |
|---|---|---|
| Browser → React | The web page and its JavaScript. | `frontend/vite.config.ts` (port 5173) |
| React → Spring Boot | JSON requests to `/api/...` with your session cookie and a CSRF token. In development the Vite **proxy** forwards them, so the browser only ever talks to one address (no CORS problems). | `frontend/vite.config.ts` (`server.proxy`) |
| Spring Boot → PostgreSQL | SQL queries over **JDBC**; HikariCP keeps a few connections open and reuses them. Flyway creates/updates the tables at startup. | `.env` → `backend/src/main/resources/application.yml` |
| Spring Boot → AI provider | Your question plus relevant study material, only if an AI key is configured. | `.env` (`AI_*`) |
| Spring Boot → Judge0 | Code you ask to run, only if a code runner is configured. | `.env` (`CODE_RUNNER`, `JUDGE0_*`) |

Secrets (database password, AI key) live **only** in `.env` on the server side. The React app never sees them.

## 2. Required software

| Software | Version | Check with | Get it |
|---|---|---|---|
| JDK (Java) | 21 or newer | `java -version` | [Eclipse Temurin](https://adoptium.net/) |
| Maven | not needed — use the bundled `backend/mvnw` | `./mvnw -v` | — |
| Node.js + npm | 20 LTS or newer | `node --version`, `npm --version` | [nodejs.org](https://nodejs.org/) |
| PostgreSQL | 16 or newer **or** Docker | `psql --version` / `docker --version` | [postgresql.org](https://www.postgresql.org/download/) · [Docker Desktop](https://www.docker.com/products/docker-desktop/) |
| Git | any | `git --version` | [git-scm.com](https://git-scm.com/) |

Common pitfalls: `java -version` shows an old version → set `JAVA_HOME` to the JDK 21 folder and put
`%JAVA_HOME%\bin` (Windows) or `$JAVA_HOME/bin` (macOS/Linux) first on your `PATH`, then open a **new** terminal.
Docker is also needed to run the backend's automated tests (they start a temporary PostgreSQL with Testcontainers).

## 3. Get the code

Unzip the project (or `git clone` it) and open a terminal **in the project folder** (the one containing this README).
On Windows use PowerShell; commands that differ are shown for both.

## 4. Create the database

**Option A — Docker (easiest).** First create `.env` (step 5), then:

```bash
docker compose up -d postgres
```

This starts PostgreSQL 16 in a container named `smartstudy-postgres`, creates the database and user from your
`.env`, and keeps the data in a Docker volume so it survives restarts.

**Option B — PostgreSQL installed on your computer.** Open `psql` as the `postgres` superuser
(Windows: *SQL Shell (psql)* from the Start menu, or pgAdmin → right-click the server → *PSQL Tool*) and run,
using your own password:

```sql
CREATE USER smartstudy WITH PASSWORD 'choose_a_password';
CREATE DATABASE smartstudy OWNER smartstudy;
```

You do **not** create any tables yourself — the backend does that on its first start (Flyway).

## 5. Configure environment variables

Copy the example file and edit it:

```bash
cp .env.example .env
```

```powershell
Copy-Item .env.example .env
```

Open `.env` in a text editor. Required: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (and, for Docker, the same values in
`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`). Write values without quotes. Every variable is explained by a
comment in the file. `.env` is listed in `.gitignore`: never commit it and never paste it into a chat.

Optional: set `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` to create an administrator account at the first start.

## 6. Connect Java to the database (JDBC)

The chain is: `.env` → `application.yml` (`spring.datasource.*` reads `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) →
HikariCP connection pool → PostgreSQL JDBC driver → PostgreSQL. On startup Flyway runs the SQL files in
`backend/src/main/resources/db/migration/` in order and records them in the `flyway_schema_history` table.

When the backend starts you will see a line like:

```
Database: connected (PostgreSQL 16.x, migration 6 - skill projects) · AI: not configured - AI features disabled, everything else works · Code runner: not configured · Storage: writable · Demo data: off
```

Verify:
- <http://localhost:8080/actuator/health> shows `{"status":"UP"}`.
- Signed in, the app's **Help & status** page (or `GET /api/system/status`) shows *Database: Working*.
- `psql -U smartstudy -d smartstudy -c '\dt'` (Docker: `docker exec -it smartstudy-postgres psql -U smartstudy -d smartstudy -c '\dt'`) lists the tables.

## 7. Configure AI (optional)

The app is fully usable without AI (`AI_PROVIDER=none`, the default). The companion panel then shows a template
greeting (clearly labelled as not AI), quick links and a notice; every AI button explains that AI is not set up.

To switch the AI tutor on:

1. Create an API key in your provider's console (Anthropic, or any OpenAI-compatible service). Never paste the key
   anywhere except your own `.env` file, and never commit it.
2. In `.env` set `AI_PROVIDER=anthropic` (or `openai`), `AI_API_KEY=…`, and the two model names
   `AI_MODEL_PRIMARY` (tutoring, lessons, feedback) and `AI_MODEL_FAST` (reading documents, tagging, suggestions).
   Model names change over time — copy the current ones from your provider's documentation.
   For an OpenAI-compatible server other than OpenAI also set `AI_BASE_URL`.
3. Restart the backend. **Help & status** (and Settings › Connections) should now say "AI: CONFIGURED".

What AI does: chat with your companion (streaming), reading uploaded syllabus/calendar/paper text into a draft you
review, suggesting topics for past-paper questions, proposing topics for a custom skill goal (you review them), and
suggesting "Connect your learning" links. Nothing AI produces is saved until you confirm it.

Cost control: `AI_DAILY_TOKEN_LIMIT_PER_USER` (default 60,000), `AI_GLOBAL_DAILY_TOKEN_LIMIT`, `AI_REQUESTS_PER_MINUTE`
(default 20). When a limit is reached the app says so kindly; everything that is not AI keeps working. Usage is
recorded in the `ai_usage_log` table (feature, tokens, estimated cost). `AI_COST_INPUT_PER_MILLION` and
`AI_COST_OUTPUT_PER_MILLION` are only used for those estimates.

Keyboard: **Alt + K** opens and closes the companion.

## 8. Configure the code runner (optional)

Coding exercises work **without** a runner: you write your code, tick a self-check list, and the app says plainly that the code
was **not run**. To run code and test it for real, connect a [Judge0](https://github.com/judge0/judge0) server:

```bash
docker compose --profile judge0 up -d     # a local Judge0 (about 2 GB of RAM)
```

then set these in `.env` and restart the backend:

```
CODE_RUNNER=judge0
JUDGE0_URL=http://localhost:2358
JUDGE0_API_KEY=            # only for a hosted Judge0 that needs a key
```

`GET /api/system/status` (and Help & status) shows whether the runner is connected. The live runner test
(`Judge0CodeRunnerTest`) runs only when `JUDGE0_URL` is set; otherwise it is reported as skipped.

### Learning Studio (lessons and practice)

Open **Learn** in the sidebar, or choose "Learn this" on a topic. Python Fundamentals and Excel for Finance come with written
lessons and practice questions that work with no AI at all. Other topics can be practised if they have questions; an
AI-written lesson appears when AI is connected (section 7). Mock exams start from **College → Exams → Mock exam**.

### Knowledge Maps, gap checks and Progress

Every answer updates the topic's mastery state, and the topic page ("Your progress on this topic") explains why. **Knowledge
Maps** shows the College and Skill maps separately (graph or list). On a topic you find hard, press **I'm stuck** for a short
gap check that finds the earlier topic causing trouble. **Progress** summarises each journey from your own answers.

## 9. Install and run

Terminal 1 — backend:

```bash
cd backend
./mvnw spring-boot:run
```

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Terminal 2 — frontend:

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The React app sends `/api/...` requests to the Vite dev server, which forwards them to
Spring Boot on port 8080 (see `server.proxy` in `frontend/vite.config.ts`).

Optional helpers: `bash scripts/check-env.sh` (Windows: `powershell -ExecutionPolicy Bypass -File scripts\check-env.ps1`)
checks your tools, `.env`, ports and database login. `scripts/dev-start.sh` / `.ps1` starts everything at once.

## 10. First-run walkthrough

1. Click **Create a free account**, fill in the form (your timezone is detected automatically), confirm you are 18+ and accept the privacy notice.
2. Answer the three onboarding questions — or press **Skip setup**. Everything can be changed later in Settings.
3. The dashboard shows one clear **Next up** step chosen from your answers.
4. Try **Settings → Appearance → Dark**, then sign out from the account menu and sign in again.
5. **College Learning → Set up my semester**: search for your college (or add it), choose or add your programme,
   then use a syllabus another student shared, upload yours, or press **Enter it myself** and add subjects, units and topics.
6. **Exams and plans → Add exam**, then **Open plan → Make my plan**. Tick sessions as you finish them; the plan adjusts
   and always says why.
7. **Documents**: upload a syllabus or calendar (PDF or TXT). Without AI, the text from your file appears beside an
   empty form; type the details in and press **Confirm**. Nothing is saved until you confirm.
8. **My Skills → Explore skills → Python Fundamentals → Start this skill**, then **Use the learning path** to get a
   week-by-week roadmap with a project.

### Optional: sample data to look around
Set `APP_DEMO_DATA=true` and choose a password of your own for `APP_DEMO_PASSWORD` in `.env` (at least 8 characters and not a common password),
then restart the backend. You can sign in as `demo@smartstudy.local` with that password. Everything it loads is
marked **SAMPLE DATA — not a real curriculum** (a made-up "Demo University"); it is not real academic information.

## 11. Check that everything is talking to everything

- [ ] <http://localhost:5173> shows the landing page (React works).
- [ ] Registering works (React → Spring Boot → PostgreSQL).
- [ ] The new account is in the database: `SELECT email, created_at FROM users;`
- [ ] **Help & status** shows Database *Working*, AI *Not connected* (until you configure it).
- [ ] Restart the backend: you are still signed in (sessions are stored in PostgreSQL).

## 12. Run the tests

| What | Command | Needs |
|---|---|---|
| Backend unit + integration tests | `cd backend && ./mvnw verify` | Docker (Testcontainers) |
| Frontend unit tests | `cd frontend && npm test -- --run` | — |
| Lint / type check / bundle size | `npm run lint` · `npm run typecheck` · `npm run build && npm run size` | — |
| End-to-end (real browser, real backend) | `cd frontend && npm run e2e` | PostgreSQL running; Playwright's Chromium (`npx playwright install chromium` once) |

A green run ends with `BUILD SUCCESS` (Maven) or `Tests N passed` (Vitest/Playwright). Backend reports are in
`backend/target/surefire-reports/`, coverage in `backend/target/site/jacoco/index.html`.

## 13. Stop and restart

Stop the backend and frontend with **Ctrl+C**. `docker compose stop` stops PostgreSQL; `docker compose start`
starts it again — your data stays in the `smartstudy-pgdata` volume. To wipe the database and start fresh
(deletes all accounts!): `docker compose down -v`, then `docker compose up -d postgres`.

## 14. Production-style run

`cd backend && ./mvnw -Pprod-bundle package` builds the React app and puts it inside one jar:
`java -jar target/smart-study-organizer-1.0.0.jar --spring.profiles.active=prod`. A `docker-compose.full.yml`
(database + app) follows in the release phase.

## 15. Troubleshooting (first entries — expanded in the release phase)

| Problem | Fix |
|---|---|
| `Port 8080 was already in use` / 5173 / 5432 | Another program uses the port. Stop it, or find it with `netstat -ano` (Windows) / `lsof -i :8080` (macOS/Linux). |
| `password authentication failed for user "smartstudy"` | `DB_PASSWORD` in `.env` differs from the database. With Docker, the password is fixed when the volume is first created: either use that password or reset with `docker compose down -v`. |
| `database "smartstudy" does not exist` | Create it (step 4) or fix the name at the end of `DB_URL`. |
| `.env` values seem ignored | `.env` must be in the project folder (next to this README), without quotes, and the backend restarted. |
| `Unsupported class file major version` / wrong Java | `java -version` must show 21+. Fix `JAVA_HOME` and `PATH`, open a new terminal. |
| 403 with code `CSRF_INVALID` | Reload the page. Always open the app via <http://localhost:5173> (not a mix of 5173 and 8080). |
| Signed out after a restart | Sessions survive restarts; you are only signed out after 8 hours of inactivity (30 days with "Keep me signed in"). |
| `npm install` fails | Check `node --version` (20+). Delete `frontend/node_modules` and run `npm install` again. |
| Backend tests fail with "Could not find a valid Docker environment" | Start Docker Desktop (Testcontainers needs it). |

## 16. Project tour

```
backend/    Spring Boot app (package by feature under com.smartstudy), Flyway migrations, tests
frontend/   React + TypeScript app (src/design-system, src/app, src/features, src/lib), Playwright e2e tests
docs/       Product, architecture, database, API, design system, decisions and progress documents
scripts/    check-env and dev-start helpers
```

Docs: [PRD](docs/PRD.md) · [Architecture](docs/ARCHITECTURE.md) · [Database](docs/DATABASE.md) · [API](docs/API.md) ·
[UI design system](docs/UI_DESIGN_SYSTEM.md) · [Decisions](docs/DECISIONS.md) · [Progress](docs/PROGRESS.md) ·
[Future enhancements](docs/FUTURE_ENHANCEMENTS.md) · Working rules for AI assistants: [CLAUDE.md](CLAUDE.md)
