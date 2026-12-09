# Deployment guide

> **Status:** this guide is written and the single-jar build was checked locally (see `TEST_REPORT.md`).
> It has **not** been run against any real server. Treat it as a careful starting point, not a proven recipe.

The production shape is simple: **one Java process** (the Spring Boot jar, which also serves the built
React app) **behind an HTTPS reverse proxy**, talking to **one PostgreSQL 16 database**, with **one folder
on disk** for uploaded files.

```
Browser ──HTTPS──▶ Caddy / Nginx ──HTTP (localhost:8080)──▶ java -jar app.jar ──JDBC──▶ PostgreSQL 16
                                                               │
                                                               └── STORAGE_DIR (uploaded files)
```

---

## 1. Build the single jar

You need JDK 21 and Node.js 22.22 or newer on the build machine.

```bash
cd backend
./mvnw -B -Pprod-bundle -DskipTests package
```

The `prod-bundle` profile runs `npm ci` and `npm run build` in `frontend/`, copies `frontend/dist/` into the
jar's `static/` folder, and produces:

```
backend/target/smart-study-organizer-1.0.0.jar
```

Run the full tests (`./mvnw verify`, `npm test -- --run`, `npm run e2e`) before you build a release.
`-DskipTests` above only skips them during packaging.

## 2. Production environment variables

Do **not** copy your development `.env` to the server. Set these as real environment variables (for
example in a systemd unit file, see §8) and keep that file readable only by the service user.

| Variable | Production value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` (secure cookies, Swagger UI and `/v3/api-docs` turned off, proxy headers trusted) |
| `DB_URL` | `jdbc:postgresql://<db-host>:5432/<db-name>?sslmode=require` (use SSL to a managed database) |
| `DB_USERNAME`, `DB_PASSWORD` | A database user that owns the schema. A long random password. |
| `APP_BASE_URL` | The public address, e.g. `https://study.example.org` |
| `APP_CORS_ORIGINS` | Leave **empty**. The React app is served from the same origin as the API. |
| `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD` | The first admin, created on first start. Change that password after signing in, then remove `APP_ADMIN_PASSWORD` from the environment. |
| `APP_DEMO_DATA` | `false`. Demo data is for local exploring only. |
| `STORAGE_DIR` | An absolute path on a persistent disk, e.g. `/var/lib/smartstudy/storage` |
| `MAX_UPLOAD_MB` | `20` (the reverse proxy limit must be at least this) |
| `SESSION_IDLE_TIMEOUT` | `8h` (or shorter) |
| `FORWARD_HEADERS_STRATEGY` | Leave unset (`native` in the prod profile). Only set `none` if there is no reverse proxy. |
| `AI_*` | See §7 and `AI_INTEGRATION.md`. `AI_PROVIDER=none` is a valid, safe choice. |
| `CODE_RUNNER`, `JUDGE0_*` | `none` unless you run your own Judge0 (never tested by us). |

The jar also reads a `.env` file from the working folder or its parent. On a server, prefer real
environment variables so that the secret is not in a file that might be copied around.

## 3. Managed PostgreSQL

Use any managed PostgreSQL **16** (or newer 16.x) service, or your own server.

1. Create a database (e.g. `smartstudy`) and a user that owns it.
2. Allow connections only from the app server (firewall / security group). Never expose port 5432 to the internet.
3. Turn on SSL and add `?sslmode=require` to `DB_URL`.
4. You do **not** create tables yourself. On start-up, Flyway applies every migration in
   `backend/src/main/resources/db/migration/` (V1 … V11 at the time of writing), including the
   Spring Session tables.
5. Turn on the provider's automatic daily backups **and** keep your own `pg_dump` (see §5).

## 4. HTTPS reverse proxy and secure cookies

The `prod` profile marks the session cookie `Secure`, so **the app only works over HTTPS**. Put a reverse
proxy in front that terminates TLS and forwards to `127.0.0.1:8080`. Do not open port 8080 publicly.

**Caddy** (gets and renews a certificate automatically) — `/etc/caddy/Caddyfile`:

```
study.example.org {
    request_body {
        max_size 25MB
    }
    reverse_proxy 127.0.0.1:8080
}
```

**Nginx** — inside the `server { listen 443 ssl; ... }` block that has your certificate:

```nginx
client_max_body_size 25m;

location / {
    proxy_pass         http://127.0.0.1:8080;
    proxy_set_header   Host              $host;
    proxy_set_header   X-Forwarded-For   $proxy_add_x_forwarded_for;
    proxy_set_header   X-Forwarded-Proto $scheme;
    proxy_http_version 1.1;
    proxy_buffering    off;          # the AI companion streams its answers
    proxy_read_timeout 120s;
}
```

Why the forwarded headers matter: login rate limiting (5 failures in 15 minutes) counts per e-mail
**and** client address. With `FORWARD_HEADERS_STRATEGY=native` the app reads the real address from
`X-Forwarded-For`. Without it, every request would seem to come from the proxy, so someone guessing a
student's password from anywhere would lock that student out everywhere for 15 minutes.

Also redirect plain HTTP to HTTPS (Caddy does this by default).

## 5. Persistent storage for uploads, and backups

Uploaded PDFs and images are stored under `STORAGE_DIR`, **not** in the database. The database only
keeps the metadata and the extracted text.

- Put `STORAGE_DIR` on a disk that survives restarts and redeploys (not inside the release folder).
- Owned by the service user only: `chmod 700`.

**Back up both the database and the storage folder, at the same time.** A simple nightly job
(`/etc/cron.d/smartstudy-backup`):

```bash
# 02:30 every night: database dump + uploaded files, kept for 14 days
30 2 * * * smartstudy pg_dump --format=custom --no-owner "$BACKUP_DB_URL" > /var/backups/smartstudy/db-$(date +\%F).dump && tar -czf /var/backups/smartstudy/files-$(date +\%F).tar.gz -C /var/lib/smartstudy storage && find /var/backups/smartstudy -mtime +14 -delete
```

(`BACKUP_DB_URL` is a `postgresql://user:password@host:5432/db?sslmode=require` URL, set in the cron
environment or a `~/.pgpass` file. `pg_dump` must be version 16 or newer.)

Copy the backups to a second place (another machine or object storage). **Test a restore** at least once
before the pilot:

```bash
createdb smartstudy_restore_test
pg_restore --no-owner -d smartstudy_restore_test /var/backups/smartstudy/db-YYYY-MM-DD.dump
```

## 6. Logs and their retention

- The app logs to standard output. Log lines written while handling a request carry its `traceId`. Every
  error response from the API also contains `traceId` (visible in the browser's developer tools, Network
  tab), so a student's screenshot of that response lets you find the matching log line.
- Under systemd, logs go to the journal. Limit their size in `/etc/systemd/journald.conf`, e.g.
  `SystemMaxUse=1G` and `MaxRetentionSec=30day`.
- What is **not** logged: passwords, AI API keys, document contents, AI prompts and answers. The AI usage
  table (`ai_usage_log`) stores only token counts, the feature, the model and the estimated cost.
- Admin actions (password resets, content reports, curated-resource and catalog changes) are kept in the `audit_log` table.

## 7. Setting AI budgets

If you turn AI on, set limits **before** inviting students (all values are per server start; change and
restart to adjust):

| Variable | Meaning | Default |
|---|---|---|
| `AI_DAILY_TOKEN_LIMIT_PER_USER` | Tokens one student may use per day | 60 000 |
| `AI_GLOBAL_DAILY_TOKEN_LIMIT` | Tokens for the whole server per day | 2 000 000 |
| `AI_REQUESTS_PER_MINUTE` | Requests per student per minute | 20 |
| `AI_COST_INPUT_PER_MILLION`, `AI_COST_OUTPUT_PER_MILLION` | Your provider's price in USD, used **only** for the estimate on the admin page | 3.0 / 15.0 |

Check your provider's current prices and put them in the two cost variables. Also set a **spending limit
in the provider's own console** — the app's limits are a second line of defence, not the only one.
When a limit is hit, students see a clear "daily AI limit reached" message and everything that does not
need AI keeps working. The admin page (`/app/admin`) shows today's usage and estimated cost.

## 8. Running it as a service, and health checks

Example systemd unit, `/etc/systemd/system/smartstudy.service`:

```ini
[Unit]
Description=Smart Study Organizer
After=network-online.target

[Service]
User=smartstudy
WorkingDirectory=/opt/smartstudy
EnvironmentFile=/etc/smartstudy/env        # chmod 600, owned by root
ExecStart=/usr/bin/java -Xmx1g -jar /opt/smartstudy/app.jar
Restart=on-failure
SuccessExitStatus=143

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now smartstudy
sudo journalctl -u smartstudy -f          # watch the start-up
```

**Health check:** `GET /actuator/health` answers `{"status":"UP"}` when the app and its database are
working. Point your uptime monitor (or the load balancer) at `https://study.example.org/actuator/health`.
Details (database, disk) are only shown to a signed-in admin.

## 9. Upgrade procedure

Flyway applies new migrations **automatically** when the new version starts. Migrations only move forward,
so **always back up first**.

1. Read `PROGRESS.md` / the release notes for anything special.
2. Build the new jar (§1) and copy it to the server as `app.jar.new`.
3. Run the backup job by hand (§5) and check the files are not empty.
4. `sudo systemctl stop smartstudy`
5. `mv app.jar app.jar.previous && mv app.jar.new app.jar`
6. `sudo systemctl start smartstudy` and watch the log until you see `Started SmartStudyApplication`.
   A Flyway line such as `Successfully applied 1 migration` is normal.
7. Open `/actuator/health`, sign in, and open the dashboard.

**Rolling back:** if the new version applied a migration, the old jar may not work with the new schema.
Restore the database backup from step 3, then start `app.jar.previous`. That is why step 3 is not optional.

## 10. Checklist before inviting pilot students

Tick every line before you send the first invitation.

- [ ] The site opens over **HTTPS** with a valid certificate; `http://` redirects to `https://`.
- [ ] `SPRING_PROFILES_ACTIVE=prod`; `https://<your-site>/swagger-ui` does **not** show the API docs.
- [ ] Port 8080 and PostgreSQL's port are **not** reachable from the internet.
- [ ] `APP_DEMO_DATA=false`. No demo accounts exist.
- [ ] You signed in as the admin, **changed the admin password**, and removed `APP_ADMIN_PASSWORD` from the environment.
- [ ] You can reset a test student's password from `/app/admin` (the student must then choose a new one).
- [ ] Upload a small PDF, restart the app, and the PDF can still be downloaded (storage is persistent).
- [ ] The nightly backup ran, the files are not empty, and **a test restore worked**.
- [ ] Uptime monitoring calls `/actuator/health`.
- [ ] If AI is on: budgets are set (§7), the provider's own spending limit is set, and the companion answers a question.
  If AI is off: the AI buttons say AI is not configured — that is expected.
- [ ] Five wrong passwords for a test account from one network lock that account **only from that network**;
      from another network (e.g. phone data) it still signs in. This proves the proxy headers work.
- [ ] The privacy page (`/privacy`) does not yet name who runs the pilot or how to contact them. Add that
      (`frontend/src/features/public/PrivacyPage.tsx`) and rebuild, or tell students in the invitation.
- [ ] Students can download and delete their data from **Settings › Data & privacy** (try it with a test account).
- [ ] You have read `PILOT_VALIDATION_PLAN.md` and know which numbers you will collect each week.
- [ ] Students know this is a pilot, that course content they upload stays theirs, and that sample
      learning content is not an official curriculum.
