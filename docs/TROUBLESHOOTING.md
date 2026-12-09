# Troubleshooting

The README has the 15 most common problems. This page has more, grouped by where you see them.
Every error the API sends has a **`code`** (e.g. `CONFLICT_VERSION`) and a **`traceId`**. You can see both
in the browser's developer tools (F12 → Network → click the red request → Response). Search the
backend log for the `traceId` to find the matching line.

**First step for almost anything:** run the environment check.

```bash
bash scripts/check-env.sh
```

(Windows PowerShell: `scripts\check-env.ps1`.) It checks Java, Node, Docker, `.env`, the ports and the database.

---

## 1. Installing and starting

| Symptom | Cause and fix |
|---|---|
| `./mvnw: Permission denied` (macOS/Linux) | Run `chmod +x backend/mvnw` once. |
| `mvnw` downloads for a long time on first run | Normal: Maven and the libraries are downloaded once (a few hundred MB). Later starts are fast. Offline afterwards? Add `-o`. |
| `JAVA_HOME is not set` / wrong Java version | Install JDK 21, set `JAVA_HOME` to its folder, open a **new** terminal, check `java -version`. |
| `Unsupported engine` / `npm` warns about Node | The frontend needs Node.js **22.22 or newer** (react-router 8 needs it). `node --version` to check. |
| `npm install` fails with `EACCES` | Do not use `sudo npm`. Fix the folder owner, or use a Node version manager (nvm / fnm / nvm-windows). |
| `npm ci` complains the lock file is out of sync | Someone edited `package.json` without updating `package-lock.json`. Run `npm install` (not `ci`) and commit the new lock file. |
| `Port 8080 / 5173 / 5432 already in use` | Another program uses it. `lsof -i :8080` (macOS/Linux) or `netstat -ano \| findstr :8080` (Windows), then stop it. Or change `SERVER_PORT` (and the Vite proxy target in `frontend/vite.config.ts`). |
| Backend starts, then stops with `Failed to configure a DataSource` | `DB_URL` is missing or wrong. Check `.env` is in the project folder (next to `README.md`) and has `DB_URL=jdbc:postgresql://localhost:5432/smartstudy`. |
| Values in `.env` seem ignored | The file must be called exactly `.env` (Windows may hide a `.txt` ending — turn on "File name extensions"). No quotes around values. Restart the backend after changes. |

## 2. Database (PostgreSQL)

| Symptom | Cause and fix |
|---|---|
| `Connection refused` to `localhost:5432` | PostgreSQL is not running. `docker compose up -d postgres`, then `docker compose ps` should show it `healthy`. |
| `password authentication failed` | The password in `.env` (`DB_PASSWORD`) differs from the database. With Docker, the password is set **only when the volume is first created**. Use the original password, or (deletes all data) `docker compose down -v` and start again. |
| `database "smartstudy" does not exist` | Create it in pgAdmin or with `createdb`, or fix the name at the end of `DB_URL`. |
| `FlywayValidateException: … checksum mismatch` | A `V*.sql` migration file was changed after it ran. Restore the file from git (`git checkout -- backend/src/main/resources/db/migration`). Never edit applied migrations; add a new one. |
| `Found non-empty schema(s) "public" but no schema history table` | The database already has tables from something else. Use a new, empty database. |
| `relation "spring_session" does not exist` | Flyway did not run (e.g. `spring.flyway.enabled` was turned off). Turn it back on; V1 creates the session tables. |
| pgAdmin cannot connect to the Docker database | Host `localhost`, port `5432`, user and password from `.env`. If you also installed PostgreSQL locally, two servers fight over 5432 — stop one. |
| You want to start completely fresh (development only) | `docker compose down -v` (deletes the data volume), `docker compose up -d postgres`, start the backend. Flyway recreates everything. |

## 3. Signing in and sessions

| Symptom | Cause and fix |
|---|---|
| 403 with `CSRF_INVALID` | The page is older than the session, or you mixed `localhost:5173` and `localhost:8080`. Reload. In development always use <http://localhost:5173>. |
| `LOGIN_RATE_LIMITED` ("Too many sign-in attempts") | 5 wrong passwords for that e-mail from your address in 15 minutes. Wait 15 minutes. |
| Forgot the password | There is no e-mail reset (the app sends no e-mail). An admin can set a temporary password on **Admin → Reset a student's password**; you must choose a new one when you next sign in. |
| Forgot the **admin** password | If there is a second admin, they can reset it from the admin page. Otherwise: the start-up admin creation only runs when **no** admin exists. In pgAdmin (or `psql`) run `UPDATE users SET role = 'STUDENT' WHERE email = 'old-admin@example.org';`, set `APP_ADMIN_EMAIL` to a **new** address and `APP_ADMIN_PASSWORD` to a strong password, and restart. Sign in with the new admin; reset the old account's password from the admin page if you still need it. |
| Signed out unexpectedly | After 8 hours without activity (`SESSION_IDLE_TIMEOUT`), or 30 days with "Keep me signed in", or after an admin reset your password, or the database was reset. |
| Sign-in works on `localhost` but not on a phone on the same Wi-Fi | The dev server listens only on your computer. This is expected in development. |
| In production, sign-in seems to work but you are immediately signed out | The `prod` profile sets `Secure` cookies, which browsers only send over **HTTPS**. Use HTTPS (see `DEPLOYMENT.md`). |

## 4. Documents and uploads

| Symptom | Cause and fix |
|---|---|
| "This file type isn't supported" | Only PDF, PNG, JPG, TXT and DOCX are accepted. The app checks the file's real contents, so a renamed file is refused. |
| `UPLOAD_TOO_LARGE` / "larger than 20 MB" | Over `MAX_UPLOAD_MB`. Compress the PDF, or raise the limit (and the reverse proxy limit in production). |
| `DUPLICATE_DOCUMENT` | You already uploaded the exact same file; the message names it. |
| `PDF_PROTECTED` | The PDF has a password. Save an unprotected copy first. |
| "Looks scanned" / no text found | The PDF is a picture of text. Reading pictures (OCR) is **Coming later**. Type the key details into the review form yourself. |
| `JOB_QUEUE_FULL` | Many documents are being read at once. Try again in a minute. |
| Upload works, but files disappear after a restart (production) | `STORAGE_DIR` is not on a persistent disk. See `DEPLOYMENT.md` §5. |
| `STORAGE_ERROR` | The backend cannot write to `STORAGE_DIR`. Check the folder exists and the backend's user may write there. |

## 5. AI features

| Symptom | Cause and fix |
|---|---|
| AI buttons say AI is not configured (`AI_NOT_CONFIGURED`) | Expected when `AI_PROVIDER=none`. Everything else works. To turn it on, follow `CONNECTIONS.md` step ⑤. |
| `AI_PROVIDER_ERROR` mentioning `HTTP 401` | The API key is wrong, expired or revoked. Create a new key in the provider's console, update `AI_API_KEY`, restart. |
| `AI_PROVIDER_ERROR` mentioning `HTTP 404` | Usually a wrong model name in `AI_MODEL_PRIMARY` / `AI_MODEL_FAST`, or a wrong `AI_BASE_URL`. Copy model names exactly from the provider's documentation. |
| `AI_RATE_LIMITED` | The provider is limiting you (HTTP 429). Wait a minute. |
| `AI_TIMEOUT` | The provider took longer than `AI_TIMEOUT_SECONDS` (default 45). Try again, or raise the value. |
| `AI_BUDGET_EXCEEDED` | Your daily AI allowance (or the server's) is used up. It resets the next day. Admins can change the limits (`AI_DAILY_TOKEN_LIMIT_PER_USER`, `AI_GLOBAL_DAILY_TOKEN_LIMIT`). |
| `AI_OUTPUT_INVALID` | The AI answered in a shape the app could not use, even after one retry. Nothing was saved. Try again; if it repeats, try the other model. |
| Companion answers stop half-way in production | The reverse proxy buffers or times out the stream. Set `proxy_buffering off` and a longer read timeout (see `DEPLOYMENT.md` §4). |

## 6. Practice, plans and progress

| Symptom | Cause and fix |
|---|---|
| "Run code" says the code runner is not set up (`CODE_RUNNER_NOT_CONFIGURED`) | Expected when `CODE_RUNNER=none`. Write your answer and compare it with the model answer. A Judge0 runner can be configured (README §8), but that path has not been tested against a real Judge0. |
| `CONFLICT_VERSION` ("changed in another tab") | You edited something that was changed elsewhere in the meantime. Reload and make the change again. |
| `COMING_LATER` | You reached a feature that is not built yet. The message says what. The full list is on the "Coming later" page in the app. |
| "Today" or streaks look a day off | The app uses the time zone in **Settings › Profile**. Set it to your own. |
| XP or streak did not increase | XP is only given for learning (correct answers, finished practice, completed sessions) — not for opening pages. That is on purpose. |
| The plan changed by itself | The planner replans when you miss a session, learn faster than planned, or a topic takes longer. The dashboard and the plan page explain each change. |

## 7. Tests

| Symptom | Cause and fix |
|---|---|
| `Could not find a valid Docker environment` | Backend tests use Testcontainers. Start Docker (Desktop) and run `./mvnw verify` again. |
| Backend tests hang at "Pulling image postgres:16" | The first run downloads the PostgreSQL image. Wait, or run `docker pull postgres:16-alpine` once. |
| Vitest fails with `MSW: unhandled request` | A test called an endpoint that has no handler in `frontend/src/test/`. Add one. |
| Playwright: `Executable doesn't exist` | Run `npx playwright install chromium` once. |
| Playwright tests fail at sign-in or time out starting | They need the **database** running. `npm run e2e` reuses a backend on 8080 and Vite on 5173 if they are running, otherwise it starts them (the backend can take up to 3 minutes the first time). |
| Playwright fails only in CI / slow machines | Re-run once; then look at the HTML report (`npx playwright show-report`). Do not raise timeouts to hide a real failure. |

## 8. Still stuck?

1. Run `bash scripts/check-env.sh` and read every `[FAIL]` line.
2. Look at the **first** `ERROR` line in the backend log (later lines are usually consequences).
3. Check the `code` and `traceId` of the failing request (see the top of this page).
4. Search this page and the README for that code.
