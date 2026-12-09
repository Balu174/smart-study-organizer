# Security and privacy

This page says how the app protects accounts and student data, and records the Phase 7 security review against the
specification's section D.8. Every "Evidence" entry names a test that was run (see `docs/TEST_REPORT.md` for the counts).

> **Not legal advice.** The privacy design follows the ideas of India's Digital Personal Data Protection Act, 2023
> (consent, purpose limitation, data minimisation, the right to access and erase data). It has **not** been reviewed by a
> lawyer. Before inviting real students, ask a qualified advisor to review it.

## 1. How it works (short version)

| Area | What the app does | Where |
|---|---|---|
| Sign-in | Server-side sessions stored in PostgreSQL (Spring Session JDBC). The browser only holds an `HttpOnly` cookie (`SameSite=Lax`; `Secure` in the `prod` profile). Idle timeout `SESSION_IDLE_TIMEOUT` (default 8 h); "Keep me signed in" = 30 days. The session id changes at login (session-fixation protection). | `common/security/SecurityConfig.java`, `application.yml`, `application-prod.yml` |
| API answers | No redirects for `/api/**`: a signed-out call gets `401` JSON, a student calling `/api/admin/**` gets `403` JSON. | `JsonSecurityHandlers` |
| CSRF | Spring Security's single-page-app mode: the token is in the readable `XSRF-TOKEN` cookie, the React client sends it back as `X-XSRF-TOKEN`. `GET /api/auth/csrf` hands out a token. | `SecurityConfig`, `frontend/src/lib/api/client.ts` |
| Passwords | BCrypt (strength 12) behind `DelegatingPasswordEncoder`. At least 8 characters, not in the bundled common-password list, not equal to the e-mail. | `PasswordPolicy` |
| Login abuse | 5 failed attempts per e-mail + IP in 15 minutes → a temporary block with a clear message. | `LoginRateLimiter` |
| Roles | `STUDENT` (default) and `ADMIN`. The first admin is created at start-up **only** when `APP_ADMIN_EMAIL` and `APP_ADMIN_PASSWORD` are set and no admin exists. | `auth/` |
| Ownership | Services take the user id from the security context, never from the request body. Every owned row is checked in the SQL (`WHERE user_id = :userId` / `owner_user_id`). Someone else's id answers **404** (not 403), so a student cannot even learn that the record exists. | every `*Repository` |
| Uploads | Max `MAX_UPLOAD_MB` (20). PDF, PNG, JPG, TXT, DOCX only, checked by **magic bytes**, not just the extension. Stored outside the web root as `STORAGE_DIR/{userId}/{uuid}`; the original name lives only in the database. Downloads stream through an authorised endpoint with `Content-Disposition: attachment`. SHA-256 is stored for duplicate detection. | `storage/`, `document/` |
| Headers | `Content-Security-Policy` (no inline scripts; `frame-ancestors 'none'`), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: strict-origin-when-cross-origin`, `X-Request-Id`. | `SecurityConfig` |
| CORS | Off by default (the Vite proxy and the single jar are same-origin). `APP_CORS_ORIGINS` turns it on for split deployments only. | `SecurityConfig.corsConfigurationSource` |
| Validation | Jakarta Bean Validation on request DTOs; errors come back as RFC 7807 Problem Details with `code`, field-level `errors[]` and `traceId`. | `GlobalExceptionHandler` |
| Rendering | Markdown from users or AI is rendered with `react-markdown` **without** raw HTML (no `rehype-raw`). Mermaid runs with `securityLevel: 'strict'`; KaTeX with `trust: false`. Links a student saves must start with `http://` or `https://` (`javascript:` is refused). | `frontend/src/features/studio` |
| Health endpoint | `/actuator/health` shows only `{"status":"UP"}` to anonymous visitors; details are for admins. | E-30 |
| Secrets | Only in `.env` (git-ignored) and server-side configuration. Never in React, never committed, never logged (the start-up summary line is secret-free). | `.gitignore`, `.env.example` |

## 2. Privacy

- **18+ only.** Registration asks the student to confirm they are 18 or older; `consent_version` and `consent_at` are stored.
  Under-18 support would need verifiable parental consent and is a future item (`FUTURE_ENHANCEMENTS.md`).
- **Plain-language notice** at `/privacy`, linked from registration.
- **Download my data:** Settings › Data & privacy › "Download my data" gives a zip (JSON for every table the student owns,
  plus their uploaded files). It never contains password hashes or other students' data.
- **Delete my account:** needs the password; hard-deletes the student's rows and files; shared curricula they created are
  kept but anonymised (owner removed); an audit row without personal content is written. The last admin cannot delete themselves.
- **Data minimisation:** name, e-mail, timezone and learning data only. No phone number, no address, no tracking scripts,
  no third-party fonts or CDNs (fonts are self-hosted).
- **Uploaded documents are always private.** Only structured facts (subjects, units, exam dates) can be shared, opt-in,
  and only after an admin verifies them.
- **AI data sharing:** when an AI provider is connected, the student's message and the context the feature needs are sent
  to that provider; the privacy page and Settings say so. With `AI_PROVIDER=none` nothing is sent anywhere.
  The context builder only ever reads the requesting student's own data.
- **Prompt-injection defence:** document text and student-written text go into prompts inside delimited blocks labelled as
  untrusted data, and the system prompt says to treat them as content. Anything the AI proposes that would change data
  (extraction drafts, roadmaps, topic links) is validated in Java and must be confirmed by the student.

## 3. Phase 7 security review (2026-12-09)

Method: re-read D.8 line by line, read `SecurityConfig`, the auth, document, storage, companion and account code, grep the
frontend for raw-HTML rendering, run `npm audit --omit=dev`, and add tests where a rule had none.

| # | D.8 item | Result | Evidence |
|---|---|---|---|
| 1 | 401 JSON for signed-out API calls; 403 for students on admin APIs | ✅ | `SecurityIntegrationTest` |
| 2 | Session stored in PostgreSQL; session id changes at login; logout invalidates | ✅ | `AuthIntegrationTest.sessionIsStoredInPostgres…`, `loginChangesTheSessionId`, `registerThenMeThenLogoutThenLoginAgain` |
| 3 | CSRF required on state-changing requests | ✅ | `AuthIntegrationTest.stateChangingRequestWithoutCsrfTokenIsRejected` |
| 4 | Password policy (length, common list, not the e-mail) | ✅ | `PasswordPolicyTest`, `AuthIntegrationTest.commonPasswordAndEmailAsPasswordAreRejected` |
| 5 | Login rate limit (6th attempt blocked) | ✅ | `AuthIntegrationTest.wrongPasswordGives401AndSixthAttemptIsRateLimited` |
| 6 | **Cross-user isolation** for documents, goals, roadmaps, attempts, conversations, resources, gap checks and mastery | ✅ | **New:** `CrossUserIsolationIntegrationTest` (student B tries about 40 reads/writes on student A's records: all 404; B's lists, recommendations, dashboard, progress and data export contain nothing of A's; A's data is unchanged afterwards). Per-feature tests cover more endpoints: `AcademicIntegrationTest.anotherStudentCannotSeeOrChangeMyData`, `DocumentIntegrationTest.privateDocumentsAreNeverVisibleToAnotherStudent`, `PlanIntegrationTest.anotherStudentCannotSeeOrChangeMyPlan`, `SkillIntegrationTest.anotherStudentCannot…`, `QuestionIntegrationTest`, `StudioIntegrationTest` (sessions, drafts, AI lessons), `AiIntegrationTest.contextHoldsOnlyTheRequestingStudentsData`, `MotivationIntegrationTest` (resources, reports, export) |
| 7 | Upload checks by magic bytes; fake PDF rejected | ✅ | `UploadValidatorTest`, `DocumentIntegrationTest` |
| 8 | Downloads are `attachment` and owner-only | ✅ | `DocumentController`; `CrossUserIsolationIntegrationTest` (`/download` → 404 for B) |
| 9 | Security headers | ✅ | `SecurityIntegrationTest.securityHeadersArePresent` |
| 10 | Admin bootstrap only from env | ✅ | `auth/service/AdminBootstrap.java` (reviewed) |
| 11 | Markdown without raw HTML; Mermaid strict; KaTeX `trust:false` | ✅ | grep of `frontend/src`: the only `dangerouslySetInnerHTML` uses are the Mermaid SVG (strict mode, sanitised by Mermaid) and KaTeX output (generated, `trust:false`) |
| 12 | Export holds only the student's own data; deletion needs the password and removes rows and files | ✅ | `MotivationIntegrationTest.exportContainsOnlyMyDataAndDeletionRemovesRowsAndFiles` |
| 13 | Prompt-injection blocks and confirm-before-save | ✅ | `AiIntegrationTest.documentExcerptsAreDelimitedAsUntrustedAndPrivate`, extraction/roadmap confirm tests |
| 14 | Frontend dependencies | ✅ | `npm audit --omit=dev` → **0 vulnerabilities** (2026-12-09). Backend dependencies were not scanned (no OWASP Dependency-Check database download in this environment); they all come from the Spring Boot 4.2.0 BOM. |

### Findings and fixes

| Finding | Severity | Fix |
|---|---|---|
| **CORS did not allow the `If-Match` header.** In a split deployment (`APP_CORS_ORIGINS` set), every edit that uses optimistic locking (exams, documents, questions, …) would have been blocked by the browser's preflight check. Same-origin setups (the default) were not affected. | Medium (breaks a documented deployment option; not a data leak) | Added `If-Match` to the allowed headers. New `CorsConfigTest` (2 tests): no CORS without origins; with origins, only the listed origins and the client's headers are allowed. |
| No single test walked D.8's full list ("documents, goals, attempts, conversations, roadmaps, resources or mastery") for one pair of students. | Low (coverage gap; per-feature tests existed) | New `CrossUserIsolationIntegrationTest`. |
| **Login rate limiting behind a reverse proxy.** The limiter counts failures per e-mail + client address, but the app did not trust `X-Forwarded-For`, so behind the HTTPS proxy that production needs every request would carry the proxy's address — anyone could lock a student out from everywhere for 15 minutes. | Medium (production only) | The `prod` profile now sets `server.forward-headers-strategy=native` (`FORWARD_HEADERS_STRATEGY` to override). `DEPLOYMENT.md` §4 explains it and its pilot checklist includes a test. |
| **The source package `com/smartstudy/storage` was not in git** (a `.gitignore` rule for uploads matched it), so a fresh clone did not compile. | Medium (build, not data) | Ignore rules anchored to the project root; the package committed. Found by the clean-clone walkthrough. |
| A student who forgot their password had no way back (the login page said "ask the admin", but there was no admin tool). | Medium (availability) | Admin password reset with a forced change at next sign-in and session revocation (`DECISIONS.md` E-72, `PasswordResetIntegrationTest`). |
| `style-src 'unsafe-inline'` in the CSP. | Low, accepted | KaTeX and Mermaid set inline styles on the elements they generate. Scripts stay `'self'` only, which is what blocks script injection. |

### Not done (and why)

- No penetration test or external scanner was run (no target server; the review is code reading plus automated tests).
- No backend CVE scan (see row 14).
- HTTPS is not configured by the app itself: put it behind a reverse proxy (see `DEPLOYMENT.md`) and use the `prod` profile
  so the session cookie is `Secure`.
