# Connections — a step-by-step guide

The app is four programs talking to each other. This page shows every connection you have to set up, which file holds
it, what to put there, and a command that proves it works. Do them **in order**: each step needs the one before.

```
 ① PostgreSQL  ◄── ② JDBC ──  ③ Spring Boot (Java)  ◄── ④ proxy ──  React (Vite)  ◄──  your browser
                                   │
                                   ├── ⑤ AI provider (optional)
                                   └── ⑥ Judge0 code runner (optional)
```

Everything below is typed in a terminal **in the project folder** (the one with `README.md`), unless it says `cd backend`
or `cd frontend`. Windows users: use PowerShell; where a command differs, both versions are shown.

---

## 0. One file holds all the settings: `.env`

```bash
cp .env.example .env
```

```powershell
Copy-Item .env.example .env
```

- Location: the project folder, next to `docker-compose.yml`. (The backend also accepts `backend/.env`.)
- Format: `NAME=value`, one per line, **no quotes**, no spaces around `=`.
- Who reads it: Docker Compose (automatically) and Spring Boot (through `spring.config.import` at the top of
  `backend/src/main/resources/application.yml`).
- It is in `.gitignore`. Never commit it, never paste it into a chat.

---

## ① The database (PostgreSQL)

**What to set in `.env`:**

```
DB_PASSWORD=pick-your-own-password
POSTGRES_DB=smartstudy
POSTGRES_USER=smartstudy
POSTGRES_PASSWORD=pick-your-own-password      # the same as DB_PASSWORD
```

**Start it (Docker):**

```bash
docker compose up -d postgres
docker compose ps
```

`docker compose ps` should list `smartstudy-postgres` as `running (healthy)`.
The password is stored the **first** time the volume is created. If you change it later, either change it back or wipe
the database with `docker compose down -v` (this deletes all data).

**Or with PostgreSQL installed on your computer** (no Docker): as the `postgres` superuser in `psql` or pgAdmin:

```sql
CREATE USER smartstudy WITH PASSWORD 'pick-your-own-password';
CREATE DATABASE smartstudy OWNER smartstudy;
```

**Test:**

```bash
docker exec -it smartstudy-postgres psql -U smartstudy -d smartstudy -c "SELECT version();"
```

(Native PostgreSQL: `psql -h localhost -U smartstudy -d smartstudy -c "SELECT version();"` and type the password.)
You should see `PostgreSQL 16…`.

---

## ② Java ↔ database (JDBC)

**What to set in `.env`:**

```
DB_URL=jdbc:postgresql://localhost:5432/smartstudy
DB_USERNAME=smartstudy
DB_PASSWORD=pick-your-own-password
```

`DB_URL` reads as: driver `jdbc:postgresql`, computer `localhost`, port `5432`, database `smartstudy`.

**Where it is used:** `backend/src/main/resources/application.yml`

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/smartstudy}
    username: ${DB_USERNAME:smartstudy}
    password: ${DB_PASSWORD:}
    hikari:                    # the connection pool: keeps up to 10 connections open and reuses them
      maximum-pool-size: 10
  flyway:
    enabled: true              # creates and updates the tables from db/migration/V*.sql at start-up
```

`${DB_URL:…}` means "use the variable `DB_URL`; if it is missing, use the value after the colon". You normally do
not edit this file — you edit `.env`.

**Start the backend:**

```bash
cd backend
./mvnw spring-boot:run
```

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

**Test:** the start-up log shows

```
Database: connected (PostgreSQL 16.x, migration 11 - motivation resources) · AI: not configured …
```

and, in a second terminal:

```bash
curl http://localhost:8080/actuator/health
```

answers `{"status":"UP"}` (Windows PowerShell: `Invoke-RestMethod http://localhost:8080/actuator/health`).
The tables now exist: `docker exec -it smartstudy-postgres psql -U smartstudy -d smartstudy -c "\dt"` lists about 65.

If it fails: `password authentication failed` → the password in `DB_PASSWORD` is not the database's;
`Connection refused` → PostgreSQL is not running (step ①); `database "smartstudy" does not exist` → create it (step ①).

---

## ③ ④ React ↔ Java (the Vite proxy)

**Nothing to set.** In development the React dev server forwards every request that starts with `/api` or
`/actuator` to `http://localhost:8080`. The browser only ever talks to `http://localhost:5173`, so there are no CORS
problems and the sign-in cookie just works.

**Where it is configured:** `frontend/vite.config.ts`

```ts
server: {
  port: 5173,
  proxy: {
    '/api': { target: 'http://localhost:8080' },
    '/actuator': { target: 'http://localhost:8080' },
  },
},
```

`frontend/.env.example` has one variable, `VITE_API_BASE_URL`. **Leave it empty.** It is only for a split deployment
where the frontend is served from a different address than the backend (then also set `APP_CORS_ORIGINS` in `.env`).
Never put a secret in any frontend file: everything there is sent to every visitor's browser.

**Start the frontend** (the backend from step ② keeps running in its own terminal):

```bash
cd frontend
npm install
npm run dev
```

**Test:**

1. Open <http://localhost:5173> → the landing page appears (the browser reached React).
2. Open <http://localhost:5173/actuator/health> → `{"status":"UP"}` (React's server forwarded the request to Java).
3. Click **Create a free account** and register → you land on onboarding (React → Java → PostgreSQL all work).
4. Prove the row is in the database:
   ```bash
   docker exec -it smartstudy-postgres psql -U smartstudy -d smartstudy -c "SELECT email, created_at FROM users;"
   ```
5. In the app, open **Help & status**: *Database: Working*.

**How sign-in and CSRF travel along this connection:** after you sign in, Spring Boot sets an `HttpOnly` session cookie
(the session itself is stored in PostgreSQL, so it survives a backend restart) and a readable `XSRF-TOKEN` cookie. The
React client (`frontend/src/lib/api/client.ts`) copies that token into an `X-XSRF-TOKEN` header on every change it sends.
If you see `403 CSRF_INVALID`, reload the page and make sure you use `localhost:5173`, not a mix with `:8080`.

---

## ⑤ AI provider (optional)

Without this, the app works fully and says honestly where AI would help. To connect one:

**What to set in `.env`** (Anthropic example):

```
AI_PROVIDER=anthropic
AI_API_KEY=your-key-from-the-provider-console
AI_MODEL_PRIMARY=a-current-model-id-from-the-provider-docs
AI_MODEL_FAST=a-current-smaller-model-id-from-the-provider-docs
```

For an OpenAI-compatible service: `AI_PROVIDER=openai`, its key and model names, and — if it is not OpenAI itself —
`AI_BASE_URL` (the address that ends just before `/chat/completions`, e.g. `https://your-server.example/v1`).
Get keys only from the provider's own console (for Anthropic: <https://console.anthropic.com/>). Model IDs change over
time; copy them from the provider's documentation rather than from a blog post.

**Where it is used:** `application.yml` (section `ai:`) → `backend/src/main/java/com/smartstudy/ai/AiConfig.java` picks
`AnthropicProvider`, `OpenAiCompatibleProvider` or `DisabledAiProvider`.

**Restart the backend** (Ctrl+C, then `./mvnw spring-boot:run` again). The key is read only at start-up.

**Test:**

1. The start-up log no longer says `AI: not configured`.
2. **Help & status** and Settings › Connections show AI as configured and the provider (admins also see the model names; the key is never shown).
3. Press **Alt + K**, type "Explain a for loop in one sentence", send → an answer streams in.

If it fails: `401` → wrong or revoked key; `404`/"model not found" → wrong model ID; `429` → the provider is rate-limiting
you or your account has no credit; timeouts → raise `AI_TIMEOUT_SECONDS`. Your own limits: `AI_DAILY_TOKEN_LIMIT_PER_USER`,
`AI_GLOBAL_DAILY_TOKEN_LIMIT`, `AI_REQUESTS_PER_MINUTE`. More in [`AI_INTEGRATION.md`](AI_INTEGRATION.md).

> Note: this build was made and tested with `AI_PROVIDER=none`. The provider code is covered by tests with a stub,
> but no live AI call was made during the build (see `TEST_REPORT.md`).

---

## ⑥ Judge0 code runner (optional)

Without it, coding answers are self-checked and clearly marked **not executed**. To run code for real:

```bash
docker compose --profile judge0 up -d
```

**`.env`:**

```
CODE_RUNNER=judge0
JUDGE0_URL=http://localhost:2358
JUDGE0_API_KEY=
```

Restart the backend. **Test:** `curl http://localhost:2358/languages` lists languages, and **Help & status** shows the
code runner as connected. This path was **not** tested during the build (no Judge0 server was available).

---

## Running everything, every day

| Order | Terminal | Command | Ready when |
|---|---|---|---|
| 1 | any | `docker compose up -d postgres` (or start your native PostgreSQL) | `docker compose ps` says healthy |
| 2 | Terminal 1 | `cd backend` then `./mvnw spring-boot:run` (`.\mvnw.cmd spring-boot:run`) | log shows `Database: connected` |
| 3 | Terminal 2 | `cd frontend` then `npm run dev` | prints `Local: http://localhost:5173/` |
| 4 | browser | <http://localhost:5173> | landing page or your dashboard |

Or all at once: `bash scripts/dev-start.sh` (Windows: `powershell -ExecutionPolicy Bypass -File scripts\dev-start.ps1`).
To check your set-up at any time: `bash scripts/check-env.sh` (Windows: `scripts\check-env.ps1`).

Stopping: Ctrl+C in both terminals, then `docker compose stop`. Your data stays.
