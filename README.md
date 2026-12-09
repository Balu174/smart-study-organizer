# Smart Study Organizer

> **Status: Phases 1–7 of 8 complete (hardening and testing done).** Both learning journeys work end to end without any
> AI key: College Learning (semester set-up, syllabus, documents with check-and-confirm, calendar, exams with a
> day-by-day plan, past-paper question bank, mock exams) and My Skill Development (tracks, goals, weekly roadmaps,
> projects), plus the Learning Studio (lessons, practice, results), mastery tracking, knowledge maps, gap checks,
> progress, resources, streaks/XP/badges, data export and an admin console. Phase 8 (packaging the release ZIP) is next.
> Anything not built is labelled **"Coming later"** in the app (Help › "what is coming later").
> Test results: [`docs/TEST_REPORT.md`](docs/TEST_REPORT.md). Build log: [`docs/PROGRESS.md`](docs/PROGRESS.md).

This README takes you from an empty computer to a running app, step by step. If you only want the connection details
(database, Java ↔ database, React ↔ Java, AI key), [`docs/CONNECTIONS.md`](docs/CONNECTIONS.md) has them on one page.

## 1. What this app is

An AI-powered study organiser for college students with **two learning journeys** in one place:
**College Learning** (syllabus, subjects, exams, exam plans) and **My Skill Development** (anything you want to
learn on your own), plus one personal AI companion. Progress only moves when you *show* understanding — answering
questions, not opening pages. The app is fully usable **without** an AI key; AI adds a tutor and helpers on top.

### How the pieces connect

```
Browser ──► React app (Vite dev server, http://localhost:5173)
               │  every request to /api/... is forwarded (proxy) ──►
               ▼
           Spring Boot backend (Java 21, http://localhost:8080)
               │  JDBC through the HikariCP connection pool ──►
               ▼
           PostgreSQL database (port 5432)

Optional side connections from the backend:  AI provider (Anthropic / OpenAI-compatible)  ·  Judge0 code runner
```

| Arrow | What travels along it | Configured in |
|---|---|---|
| Browser → React | The web page and its JavaScript. | `frontend/vite.config.ts` (port 5173) |
| React → Spring Boot | JSON requests to `/api/...` with your session cookie and a CSRF token. In development the Vite **proxy** forwards them, so the browser only ever talks to one address (no CORS problems). | `frontend/vite.config.ts` (`server.proxy`) |
| Spring Boot → PostgreSQL | SQL queries over **JDBC**; HikariCP keeps a few connections open and reuses them. Flyway creates/updates the tables at start-up. | `.env` → `backend/src/main/resources/application.yml` |
| Spring Boot → AI provider | Your question plus the study context that feature needs — only if an AI key is configured. | `.env` (`AI_*`) |
| Spring Boot → Judge0 | Code you ask to run — only if a code runner is configured. Student code never runs inside the app itself. | `.env` (`CODE_RUNNER`, `JUDGE0_*`) |

Secrets (database password, AI key) live **only** in `.env` on the server side. The React app never sees them.

## 2. Required software

| Software | Version | Check with | Get it |
|---|---|---|---|
| JDK (Java) | **21** or newer | `java -version` | [Eclipse Temurin](https://adoptium.net/) (recommended) |
| Maven | not needed — use the bundled `backend/mvnw` (`mvnw.cmd` on Windows) | `./mvnw -v` | — |
| Node.js + npm | **22.22 or newer** (22 LTS). Older versions fail on `npm install`/`npm run dev`. | `node --version`, `npm --version` | [nodejs.org](https://nodejs.org/) |
| PostgreSQL | 16 or newer **or** Docker Desktop | `psql --version` / `docker --version` | [postgresql.org](https://www.postgresql.org/download/) · [Docker Desktop](https://www.docker.com/products/docker-desktop/) |
| Git | any | `git --version` | [git-scm.com](https://git-scm.com/) |
| Docker | optional for running the app, **needed** for the backend's automated tests | `docker info` | Docker Desktop (Windows/macOS) or Docker Engine (Linux) |

How to install, per system:

- **Windows:** install Temurin 21 (the `.msi`; tick "Set JAVA_HOME"), Node.js 22 LTS (`.msi`), Git for Windows, and Docker Desktop
  (it asks to enable WSL 2 — say yes and restart). Use **PowerShell** for all commands below.
- **macOS:** with [Homebrew](https://brew.sh/): `brew install --cask temurin@21`, `brew install node@22 git`, then install Docker Desktop.
  Without Homebrew, use the installers from the links above.
- **Linux (Ubuntu/Debian):** `sudo apt install openjdk-21-jdk git`; Node.js 22 from [nodejs.org](https://nodejs.org/) (the distribution's
  own `nodejs` package is usually too old); Docker Engine from the Docker documentation, then add yourself to the `docker` group.

Check each one in a **new** terminal (`java -version`, `node --version`, `git --version`, `docker info`).
Common pitfalls: `java -version` shows an old version → set `JAVA_HOME` to the JDK 21 folder and put
`%JAVA_HOME%\bin` (Windows) or `$JAVA_HOME/bin` (macOS/Linux) first on your `PATH`, then open a new terminal.
`docker info` says it cannot connect → start Docker Desktop and wait until it says "running".

Shortcut: once you have the code (step 3), `bash scripts/check-env.sh` (Windows: `powershell -ExecutionPolicy Bypass -File scripts\check-env.ps1`)
checks all of this for you, plus `.env`, the ports and the database login.

## 3. Get the code

Unzip the project (or `git clone` it) and open a terminal **in the project folder** — the one containing this README,
`backend/`, `frontend/` and `docker-compose.yml`. Commands that differ between Windows and macOS/Linux are shown for both.

## 4. Create the database

**Option A — Docker (easiest).** First create `.env` (step 5), then:

```bash
docker compose up -d postgres
```

This starts PostgreSQL 16 in a container named `smartstudy-postgres`, creates the database and user from your
`.env` (`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`), and keeps the data in a Docker volume so it survives
restarts. Check it with `docker compose ps` — the `postgres` service should say `healthy` after a few seconds.

**Option B — PostgreSQL installed on your computer.** Open `psql` as the `postgres` superuser
(Windows: *SQL Shell (psql)* from the Start menu; macOS/Linux: `sudo -u postgres psql` or `psql -U postgres`) and run,
using your own password:

```sql
CREATE USER smartstudy WITH PASSWORD 'choose_a_password';
CREATE DATABASE smartstudy OWNER smartstudy;
```

With **pgAdmin** (Windows): right-click *Login/Group Roles* → *Create* → name `smartstudy`, *Definition* tab → password,
*Privileges* tab → "Can login?" on → Save. Then right-click *Databases* → *Create* → name `smartstudy`, owner `smartstudy` → Save.

You do **not** create any tables yourself — the backend does that on its first start (Flyway).

## 5. Configure environment variables

Copy the example file:

```bash
cp .env.example .env
```

```powershell
Copy-Item .env.example .env
```

Open `.env` in a text editor. Write values **without quotes**. `.env` is listed in `.gitignore`: never commit it and never
paste it into a chat or an e-mail. The backend reads it at start-up (`spring.config.import` in `application.yml`) and
Docker Compose reads it too.

| Variable | Required? | What it means |
|---|---|---|
| `DB_URL` | yes | Where Java finds the database: `jdbc:postgresql://localhost:5432/smartstudy` (host, port, database name). |
| `DB_USERNAME`, `DB_PASSWORD` | yes | The database login from step 4. **Change `DB_PASSWORD`** from the example. |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Docker only | Used by `docker compose` to create the database the first time. Keep them equal to the three above. |
| `SPRING_PROFILES_ACTIVE` | no | `dev` for your computer; `prod` behind HTTPS (makes the session cookie `Secure`). |
| `APP_BASE_URL` | no | The address people open (`http://localhost:5173` in development). |
| `APP_CORS_ORIGINS` | no | Leave empty. Only for a split deployment where the frontend is on a different address. |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | no | Creates the first **admin** account at start-up (only if no admin exists yet). |
| `APP_DEMO_DATA`, `APP_DEMO_PASSWORD` | no | `true` + a password of your own loads clearly labelled **SAMPLE DATA** and a demo student (`demo@smartstudy.local`). |
| `STORAGE_DIR` | no | Folder for uploaded files (default `./storage`, i.e. `backend/storage`). |
| `MAX_UPLOAD_MB` | no | Largest upload allowed (default 20). |
| `SESSION_IDLE_TIMEOUT` | no | Signed out after this much inactivity (default `8h`; "Keep me signed in" = 30 days). |
| `AI_PROVIDER` | no | `none` (default), `anthropic` or `openai`. See step 7. |
| `AI_API_KEY`, `AI_BASE_URL`, `AI_MODEL_PRIMARY`, `AI_MODEL_FAST` | with AI | Key, server address (only for non-OpenAI OpenAI-compatible servers) and model names. |
| `AI_TIMEOUT_SECONDS`, `AI_DAILY_TOKEN_LIMIT_PER_USER`, `AI_GLOBAL_DAILY_TOKEN_LIMIT`, `AI_REQUESTS_PER_MINUTE` | no | Limits that protect your AI bill. |
| `AI_COST_INPUT_PER_MILLION`, `AI_COST_OUTPUT_PER_MILLION` | no | Prices used only for the cost estimate on the admin page. |
| `CODE_RUNNER`, `JUDGE0_URL`, `JUDGE0_API_KEY` | no | `none` (default) or `judge0`. See step 8. |

The frontend has its own `frontend/.env.example` with one variable, `VITE_API_BASE_URL` — leave it empty. Anything in
the frontend is visible to every visitor, so **no secrets ever go there**.

## 6. Connect Java to the database (JDBC)

The chain is: `.env` → `application.yml` (`spring.datasource.*` reads `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) →
HikariCP connection pool → PostgreSQL JDBC driver → PostgreSQL. On start-up Flyway runs the SQL files in
`backend/src/main/resources/db/migration/` in order (V1 … V11) and records them in the `flyway_schema_history` table.

When the backend starts (step 9) you will see a line like:

```
Database: connected (PostgreSQL 16.x, migration 11 - motivation resources) · AI: not configured - AI features disabled, everything else works · Code runner: not configured · Storage: writable · Demo data: off
```

Verify:
- <http://localhost:8080/actuator/health> shows `{"status":"UP"}` (more details only for admins).
- Signed in, the app's **Help & status** page (or `GET /api/system/status`) shows *Database: Working*.
- `psql -U smartstudy -d smartstudy -c '\dt'` (Docker: `docker exec -it smartstudy-postgres psql -U smartstudy -d smartstudy -c '\dt'`) lists the tables.

## 7. Configure AI (optional)

The app is fully usable without AI (`AI_PROVIDER=none`, the default). The companion panel then shows a template
greeting (clearly labelled as not AI), quick links and a notice; every AI button explains that AI is not set up.
Curated Python and Excel lessons, practice, plans, maps and everything else work the same.

To switch the AI tutor on:

1. Create an API key in your provider's console — [Anthropic Console](https://console.anthropic.com/) or the console of
   an OpenAI-compatible service. Put the key **only** in your own `.env` file — never in code, git, or a chat.
2. In `.env` set `AI_PROVIDER=anthropic` (or `openai`), `AI_API_KEY=…`, and the two model names
   `AI_MODEL_PRIMARY` (tutoring, lessons, feedback) and `AI_MODEL_FAST` (reading documents, tagging, suggestions).
   Model names change over time — copy current ones from your provider's model documentation.
   For an OpenAI-compatible server other than OpenAI, also set `AI_BASE_URL`.
3. Restart the backend. The start-up line, **Help & status** and Settings › Connections should now say AI is configured.
4. Test: open the companion (**Alt + K**) and send "Explain a for loop in one sentence". An answer should stream in.

What AI does: chat with your companion, AI-written lessons for topics without a curated lesson, "explain differently",
reading uploaded syllabus/calendar/paper text into a draft you review, written-answer feedback (labelled as an estimate),
suggesting topics for past-paper questions, proposing topics for a custom skill goal, and "Connect your learning" links.
Nothing AI produces is saved until you confirm it. Details: [`docs/AI_INTEGRATION.md`](docs/AI_INTEGRATION.md).

Cost control: `AI_DAILY_TOKEN_LIMIT_PER_USER` (default 60,000 tokens), `AI_GLOBAL_DAILY_TOKEN_LIMIT` (2,000,000),
`AI_REQUESTS_PER_MINUTE` (20 per student). When a limit is reached the app says so kindly; everything that is not AI keeps
working. Usage and an estimated cost are on the admin page (from the `ai_usage_log` table).

## 8. Configure the code runner (optional)

Coding exercises work **without** a runner: you write your code, tick a self-check list, and the app says plainly that the code
was **not run**. To run code and test it for real, connect a [Judge0](https://github.com/judge0/judge0) server:

```bash
docker compose --profile judge0 up -d     # a local Judge0 (needs about 2 GB of RAM)
```

then set these in `.env` and restart the backend:

```
CODE_RUNNER=judge0
JUDGE0_URL=http://localhost:2358
JUDGE0_API_KEY=
```

(`JUDGE0_API_KEY` stays empty for the local one; it is only for a hosted Judge0 that needs a key.)
**Help & status** shows whether the runner is connected. The local Judge0 setup has **not** been tested by this build
(see `docs/TEST_REPORT.md`).

## 9. Install and run

Terminal 1 — backend (the first start downloads dependencies and takes a few minutes):

```bash
cd backend
./mvnw spring-boot:run
```

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Wait for `Started SmartStudyApplication` and, just after it, the `Database: connected …` line.

Terminal 2 — frontend:

```bash
cd frontend
npm install
npm run dev
```

Open <http://localhost:5173>. The React app sends `/api/...` requests to the Vite dev server, which forwards them to
Spring Boot on port 8080 (see `server.proxy` in `frontend/vite.config.ts`). That is how React reaches Java.

Shortcut: `bash scripts/dev-start.sh` (Windows: `powershell -ExecutionPolicy Bypass -File scripts\dev-start.ps1`)
starts PostgreSQL (Docker), the backend and the frontend together.

## 10. First-run walkthrough

1. Click **Create a free account**, fill in the form (your timezone is detected automatically), confirm you are 18+ and accept the privacy notice.
2. Answer the three onboarding questions — or press **Skip setup**. Everything can be changed later in Settings.
3. The dashboard shows one clear **Next up** step and three lanes (Must do · Should do · Explore), each with a reason.
4. **My Skills → Explore skills → Python Fundamentals → Start this skill → Create goal**, then **Use the learning path** for a
   week-by-week roadmap with a project.
5. In the roadmap press **Learn** next to *Variables & data types — learn*: read the lesson, answer the check questions
   (**Submit answer**), then **Practise this topic**. Open **Rewards** — XP and the day's streak only appear after real answers.
6. **Knowledge Maps** shows what you have shown you understand. Open a topic from the map and press **I'm stuck** for a
   short gap check.
7. **College Learning → Set up my semester**: search for your college (or add it), choose or add your programme,
   then use a syllabus another student shared, upload yours, or press **Enter it myself** and add subjects, units and topics.
8. **Exams and plans → Add exam**, then **Open plan → Make my plan**. Tick sessions as you finish them; the plan adjusts and says why.
9. **Documents**: upload a syllabus or calendar (PDF or TXT). Without AI, the text from your file appears beside an
   empty form; type the details in and press **Confirm**. Nothing is saved until you confirm.
10. Try **Settings → Appearance → Dark**, then sign out from the account menu and sign in again — everything is still there.

### Optional: sample data to look around
Set `APP_DEMO_DATA=true` and choose a password of your own for `APP_DEMO_PASSWORD` in `.env` (at least 8 characters, not a
common password), then restart the backend. Sign in as `demo@smartstudy.local` with that password. Everything it loads is
marked **SAMPLE DATA — not a real curriculum** (a made-up "Demo University"); it is not real academic information.

### Forgot a password?
There is no e-mail sending, so an **admin** resets it: Admin console › "Reset a student's password" sets a one-time
temporary password; the student must choose a new one right after signing in with it. The admin account itself comes
from `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` (step 5).

## 11. Check that everything is talking to everything

- [ ] <http://localhost:5173> shows the landing page (React works).
- [ ] <http://localhost:8080/actuator/health> shows `{"status":"UP"}` (Spring Boot works and reached the database).
- [ ] Registering works (React → Spring Boot → PostgreSQL).
- [ ] The new account is in the database: `SELECT email, created_at FROM users;` (in `psql`, see step 6).
- [ ] **Help & status** shows Database *Working*, AI *Not connected* (until you configure it).
- [ ] A Python lesson opens and an answered check question is stored: `SELECT count(*) FROM attempts;` goes up.
- [ ] Restart the backend: you are still signed in (sessions are stored in PostgreSQL).

## 12. Run the tests

| What | Command | Needs |
|---|---|---|
| Backend unit + integration tests | `cd backend && ./mvnw verify` | Docker running (Testcontainers starts a throw-away PostgreSQL) |
| Frontend unit tests | `cd frontend && npm test -- --run` | — |
| Lint / type check / bundle size | `npm run lint` · `npm run typecheck` · `npm run build && npm run size` | — |
| End-to-end (real browser, real backend) | `cd frontend && npm run e2e` | PostgreSQL running (step 4); once: `npx playwright install chromium` |

How to read the results: Maven ends with `Tests run: N, Failures: 0, Errors: 0, Skipped: 1` and `BUILD SUCCESS`
(the one skip is the live Judge0 test, which needs `JUDGE0_URL`). Vitest and Playwright end with `N passed`. A failure
names the test and shows "expected … but was …". Backend reports are in `backend/target/surefire-reports/`,
coverage in `backend/target/site/jacoco/index.html`. More: [`docs/TESTING.md`](docs/TESTING.md).

## 13. Stop and restart

Stop the backend and frontend with **Ctrl+C**. `docker compose stop` stops PostgreSQL; `docker compose start`
starts it again — your data stays in the Docker volume. To wipe the database and start fresh
(**deletes all accounts!**): `docker compose down -v`, then `docker compose up -d postgres`.
With a native PostgreSQL: `DROP DATABASE smartstudy;` and `CREATE DATABASE smartstudy OWNER smartstudy;` as the `postgres` user.

## 14. Production-style run

`cd backend && ./mvnw -Pprod-bundle package` builds the React app and puts it inside one jar; run it with
`java -jar target/smart-study-organizer-1.0.0.jar --spring.profiles.active=prod` and open <http://localhost:8080>.
The `prod` profile marks the session cookie `Secure`; browsers still accept it on `http://localhost`, which is why this
local test works, but on any real address the app **must** be served over HTTPS — see [`docs/DEPLOYMENT.md`](docs/DEPLOYMENT.md).
(The first `-Pprod-bundle` build downloads one extra Maven plugin, so run it online once.)
A `docker-compose.full.yml` (database + app in containers) is part of Phase 8 (packaging) and does not exist yet.

## 15. Troubleshooting (top 15)

| Problem | Fix |
|---|---|
| `Port 8080 was already in use` (or 5173 / 5432) | Another program uses the port. Stop it, or find it with `netstat -ano \| findstr :8080` (Windows) / `lsof -i :8080` (macOS/Linux). A local PostgreSQL and the Docker one both want 5432 — run only one. |
| `JAVA_HOME is not set` / `mvnw` cannot find Java | Install JDK 21 and set `JAVA_HOME` (step 2); open a new terminal. |
| `Unsupported class file major version` / `release version 21 not supported` | `java -version` must show 21+. Fix `JAVA_HOME` and `PATH`. |
| `password authentication failed for user "smartstudy"` | `DB_PASSWORD` in `.env` differs from the database. With Docker the password is fixed when the volume is first created: use that password, or reset with `docker compose down -v` (deletes data). |
| `database "smartstudy" does not exist` | Create it (step 4) or fix the name at the end of `DB_URL`. |
| `FlywayValidateException … checksum mismatch` | A migration file was edited after it ran. Never edit `V*.sql` files; restore the original file. On a throw-away database you can reset it (step 13). |
| `.env` values seem ignored | `.env` must be in the project folder (next to this README), values without quotes, and the backend restarted. |
| 403 with code `CSRF_INVALID` | Reload the page. Always open the app via <http://localhost:5173> in development (not a mix of 5173 and 8080). |
| 401 / signed out after a restart | Sessions survive restarts; you are signed out only after 8 hours of inactivity (30 days with "Keep me signed in"), or if the database was reset. Sign in again. |
| `npm install` fails | Check `node --version` (22.22+). Delete `frontend/node_modules` and run `npm install` again. |
| `npm run dev` errors about the Node version / `Unsupported engine` | Install Node.js 22 LTS and open a new terminal. |
| A PDF says "looks scanned" | Scanned PDFs are pictures of text; the app cannot read them yet (OCR is "Coming later"). Enter the details yourself beside the file. |
| AI says "not set up" / 401 from the AI provider | Check `AI_PROVIDER`, `AI_API_KEY` and the model names in `.env`, then restart. A 401 means the key is wrong or revoked. |
| AI "busy" / 429 / timeouts | The provider is rate-limiting or slow. Wait a minute; raise `AI_TIMEOUT_SECONDS` if answers are long. Your daily limit may also be reached (the message says so). |
| Backend tests fail with "Could not find a valid Docker environment" | Start Docker Desktop (Testcontainers needs it), then run `./mvnw verify` again. |

More problems and fixes: [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md).

## 16. Project tour

```
backend/    Spring Boot app (package by feature under com.smartstudy), Flyway migrations, seed content, tests
frontend/   React + TypeScript app (src/design-system, src/app, src/features, src/lib), Vitest tests, Playwright e2e tests
docs/       Product, architecture, database, API, security, testing and decision documents
scripts/    check-env and dev-start helpers (bash and PowerShell)
```

Documentation:
[Connections](docs/CONNECTIONS.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [Architecture](docs/ARCHITECTURE.md) ·
[Database](docs/DATABASE.md) · [API](docs/API.md) (+ [OpenAPI file](docs/api/openapi.json)) · [AI integration](docs/AI_INTEGRATION.md) ·
[Security & privacy](docs/SECURITY_PRIVACY.md) · [Testing](docs/TESTING.md) · [Test report](docs/TEST_REPORT.md) ·
[Deployment](docs/DEPLOYMENT.md) · [Java concepts map](docs/JAVA_CONCEPTS_MAP.md) · [UI design system](docs/UI_DESIGN_SYSTEM.md) ·
[Product requirements](docs/PRD.md) · [Decisions](docs/DECISIONS.md) · [Progress](docs/PROGRESS.md) ·
[Future enhancements](docs/FUTURE_ENHANCEMENTS.md) · [Pilot validation plan](docs/PILOT_VALIDATION_PLAN.md) ·
Working rules for AI assistants: [CLAUDE.md](CLAUDE.md)
