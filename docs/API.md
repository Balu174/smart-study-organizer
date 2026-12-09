# REST API

Status: Phases 1–4 built (the generated `docs/api/openapi.json` is the contract; rows for later phases are still the Phase 0 design).
The machine-readable contract (`docs/api/openapi.json`) is exported from springdoc at
each checkpoint; Swagger UI runs at `http://localhost:8080/swagger-ui` in dev.

## 1. Conventions
- Base path `/api`, JSON, camelCase. Dates: `"2027-01-15"` (academic dates); instants: `"2027-01-15T09:30:00Z"`.
- Auth: session cookie `SESSION` (HttpOnly). State-changing requests need header `X-XSRF-TOKEN` (value from the
  `XSRF-TOKEN` cookie; `GET /api/auth/csrf` primes it).
- Unauthenticated → `401`; wrong role → `403`; someone else's record or missing → `404`.
- Paging: `?page=0&size=20&sort=createdAt,desc` → `{ "items": [...], "page": 0, "size": 20, "totalItems": 57, "totalPages": 3 }`.
- Long jobs: `202 Accepted` + `{ "jobId": "…", "status": "QUEUED" }`, then poll.
- Versioned updates send `version`; mismatch → `409 CONFLICT_VERSION`.
- Every response carries `X-Request-Id`.

### Error format (RFC 7807 ProblemDetail)
```json
{
  "type": "https://smartstudy.local/problems/validation-failed",
  "title": "Some fields need attention",
  "status": 400,
  "detail": "Please fix the highlighted fields.",
  "code": "VALIDATION_FAILED",
  "errors": [ { "field": "password", "message": "Password must be at least 8 characters." } ],
  "traceId": "9f2c…"
}
```
Stable codes: `VALIDATION_FAILED, UNAUTHENTICATED, FORBIDDEN, NOT_FOUND, CONFLICT, CONFLICT_VERSION,
EMAIL_TAKEN, LOGIN_FAILED, LOGIN_RATE_LIMITED, UPLOAD_TOO_LARGE, UPLOAD_TYPE_REJECTED, DUPLICATE_UPLOAD,
EXTRACTION_FAILED, SCANNED_DOCUMENT, CYCLE_DETECTED, AI_NOT_CONFIGURED, AI_BUDGET_EXCEEDED, AI_TIMEOUT,
AI_OUTPUT_INVALID, AI_PROVIDER_ERROR, CODE_RUNNER_NOT_CONFIGURED, JOB_QUEUE_FULL, INTERNAL_ERROR`.

## 2. Endpoint groups

| Group | Endpoints | Phase |
|---|---|---|
| Auth | `GET /api/auth/csrf` · `POST /api/auth/register` · `POST /api/auth/login` · `POST /api/auth/logout` · `GET /api/auth/me` | 1 |
| Me | `GET/PUT /api/me/profile` · `GET/PUT /api/me/preferences` · `POST /api/me/onboarding` · `POST /api/me/password` · `GET /api/me/export` · `DELETE /api/me` | 1 / 6 |
| System | `GET /api/system/status` · `GET /api/system/coming-later` | 1 |
| Catalog | `GET /api/catalog/institutions?q=` · `POST /api/catalog/institutions` · `GET /api/catalog/institutions/{id}/programmes` · `POST /api/catalog/programmes` · `GET /api/catalog/programmes/{id}/regulations` · `POST /api/catalog/regulations` | 2 |
| Academic profile & curricula | `GET/PUT /api/academic/profile` (PUT takes `If-Match`; GET is 204 before set-up) · `GET /api/academic/curricula/matches` · `GET …/curricula/mine` · `POST /api/academic/curricula` (own, private) · `POST/DELETE …/curricula/{id}/use` · `GET/POST …/curricula/{id}/share-requests` · `POST …/curricula/{id}/subjects` | 2 |
| Subjects/units/topics | `GET /api/academic/subjects` · `GET/PUT/DELETE …/subjects/{id}` · `POST …/subjects/{id}/units` · `PUT/DELETE /api/academic/units/{id}` · `POST …/units/{id}/topics` · `PUT/DELETE /api/academic/topics/{id}` · `POST …/topics/{id}/prerequisites` · `DELETE …/prerequisites/{pid}` | 2 |
| Documents & extraction | `POST /api/academic/documents` (multipart: `file`, `docType`, `sourceDescription`, `replacesDocumentId`) · `GET …/documents` · `GET/DELETE …/{id}` · `GET …/{id}/download` · `POST …/{id}/extract` · `GET/PUT …/{id}/extraction` (PUT takes `If-Match`) · `POST …/{id}/extraction/confirm` (`If-Match`) · `POST …/{id}/extraction/reject` | 2 (AI path 3) |
| Calendar, exams, marks | `GET /api/academic/calendar?from=&to=` · `POST /api/academic/events` · `PUT/DELETE …/events/{id}` (`If-Match`) · `GET/POST /api/academic/exams?includePast=` · `GET/PUT/DELETE …/exams/{id}` (`If-Match`) · `PATCH …/exams/{id}/status` · `GET/PUT /api/academic/subjects/{id}/marks` | 2 |
| Exam plan & readiness | `GET/POST /api/academic/exams/{id}/plan` · `POST …/plan/replan` · `GET …/plan/changes` · `POST …/plan/changes/{cid}/accept` · `…/reject` · `GET …/readiness` · `PATCH /api/roadmaps/items/{itemId}` (exam and skill sessions) | 2 / 5 |
| Questions | `GET /api/questions?subjectId=&unitId=&conceptId=&marks=&type=&year=&origin=&q=&page=&size=&sort=` · `POST` · `GET/PUT/DELETE /{id}` (PUT takes `If-Match`) · `GET /api/questions/patterns?subjectId=` · `POST /{id}/concept-suggestions` and `POST /generate-similar` (AI: 503 `AI_NOT_CONFIGURED` without a key, 501 `COMING_LATER` with one) | 2 / 3 |
| Skills | `GET /api/skills/tracks?category=&q=` · `GET …/tracks/{id}` · `GET/POST /api/skills/goals` · `GET/PUT/DELETE …/goals/{id}` · `GET/POST …/goals/{id}/concepts` · `PUT/DELETE …/concepts/{cid}` · `PUT …/concepts/order` · `GET/POST …/goals/{id}/roadmap` (`mode`: TRACK, MANUAL; AI → 503/501) · `POST …/roadmap/reschedule` · `POST …/goals/{id}/placement` (501 `COMING_LATER`) · `GET/POST /api/skills/projects?goalId=` · `GET/PATCH/DELETE …/projects/{id}` · `POST …/milestones/{mid}/submission` · `POST …/milestones/{mid}/self-check` | 2 / 3 |
| Companion | `GET/PUT /api/companion/settings` · `GET/POST /api/companion/conversations` · `GET …/{id}/messages` · `POST …/{id}/messages` (SSE; `?stream=false`) · `DELETE …/{id}` · `GET /api/companion/quick-links` | 3 |
| Studio | `GET /api/studio/concepts/{conceptId}/lesson?level=&style=` (200 lesson or 202 job) · `GET /api/studio/lesson-jobs/{id}` · `POST /api/studio/lessons/{id}/variant` · `PUT /api/studio/lessons/{id}/progress` | 4 |
| Practice | `POST /api/practice/sessions` · `GET …/sessions/{id}` · `POST …/sessions/{id}/attempts` · `POST /api/practice/attempts/{id}/hint` · `POST …/attempts/{id}/solution` · `POST …/sessions/{id}/complete` · `GET …/sessions/{id}/result` · `PUT /api/practice/drafts/{questionId}` | 4 |
| Written answers | `GET /api/written-answers/{questionId}/rubric` · `POST /api/written-answers` · `POST /api/written-answers/{attemptId}/self-evaluation` | 4 |
| Code | `POST /api/code/run` · `POST /api/code/submit` | 4 |
| Concepts, maps, gaps | `GET /api/knowledge-map?domain=&subjectId=&goalId=` · `GET /api/concepts/{id}` · `GET /api/concepts/{id}/why` · `POST /api/concepts/{id}/prerequisites` · `DELETE …/{pid}` · `POST …/{pid}/confirm` · `POST /api/concepts/{id}/pace` · `POST /api/gaps/diagnose` · `GET /api/gaps/{id}` · `POST /api/gaps/{id}/answer` · `POST /api/gaps/{id}/advance` | 5 |
| Progress | `GET /api/progress?domain=ACADEMIC|SKILL` | 5 |
| Resources | `GET/POST /api/resources` · `GET/PUT/DELETE /{id}` · `POST /{id}/links` · `DELETE /{id}/links/{linkId}` · `GET /api/resources/recommendations?conceptId=&goalId=` · `POST /{id}/feedback` · `GET /api/resources/search-suggestions?conceptId=` (AI) | 6 |
| Motivation | `GET /api/motivation/streak` · `GET …/xp` · `GET …/badges` · `GET …/missions` · `GET/PUT …/weekly-goal` · `GET/PUT …/rest-days` | 6 |
| Dashboard | `GET /api/dashboard` · `POST /api/dashboard/items/{ref}/pin` · `…/snooze` · `…/skip` | 1 / 6 |
| Content reports | `POST /api/content-reports` | 4 |
| Admin | `GET /api/admin/overview` (users, AI usage and estimated cost, open items) · `POST /api/admin/users/password-reset` `{email, temporaryPassword}` → 204 (R-05: sets a temporary password, signs the student out everywhere, forces a new password at next sign-in; audited without the password) · `GET /api/admin/catalog/pending` · `POST /api/admin/catalog/{kind}/{id}/decision` · `GET /api/admin/reports?status=OPEN` · `POST /api/admin/reports/{id}/resolve` · `GET/POST /api/admin/resources` · `POST /api/admin/resources/{id}/review` | 6–7 |

## 3. Main flows — example requests and responses

### 3.1 Register
```http
POST /api/auth/register
X-XSRF-TOKEN: …
{ "email": "asha@example.com", "password": "correct horse battery", "displayName": "Asha",
  "timezone": "Asia/Kolkata", "ageConfirmed18Plus": true, "acceptPrivacyNotice": true }
```
`201` → `{ "id": "…", "email": "asha@example.com", "displayName": "Asha", "role": "STUDENT",
"timezone": "Asia/Kolkata", "onboardingCompleted": false }` (session started). Duplicate email → `409 EMAIL_TAKEN`.

### 3.2 Login
```http
POST /api/auth/login
{ "email": "asha@example.com", "password": "…", "rememberMe": true }
```
`200` → same user body. Wrong password → `401 LOGIN_FAILED`; 6th failure in 15 min → `429 LOGIN_RATE_LIMITED`.

### 3.3 System status
`GET /api/system/status` →
```json
{ "database": { "status": "UP", "version": "PostgreSQL 16.15", "latestMigration": "2 - learning core" },
  "ai": { "status": "NOT_CONFIGURED" },
  "codeRunner": { "status": "NOT_CONFIGURED" },
  "storage": { "status": "WRITABLE" },
  "demoData": false }
```
(Admins additionally get pool stats, provider/model names and seeded-track counts.)

### 3.4 Upload a document and confirm extraction (as built in Phase 2, AI not configured)
```http
POST /api/academic/documents   (multipart: file=calendar.txt, docType=ACADEMIC_CALENDAR)
→ 201 { "id": "d1", "docType": "ACADEMIC_CALENDAR", "verificationStatus": "STUDENT_UPLOADED", "version": 1, … }

POST /api/academic/documents/d1/extract
→ 200 { "jobId": "j1", "status": "QUEUED", "method": "MANUAL", "version": 0, … }   (reading runs in the background)

GET /api/academic/documents/d1/extraction
→ 200 { "status": "AWAITING_CONFIRMATION", "method": "MANUAL", "sourceText": "Academic calendar …",
        "draft": { "subjects": [], "events": [], "marks": [], "exams": [], "questions": [] },
        "notes": [ "AI reading is not connected, so please enter the details yourself. …" ], "version": 0 }
   or   { "status": "FAILED", "errorCode": "PDF_PROTECTED", "errorMessage": "This PDF is password-protected, …" }

PUT /api/academic/documents/d1/extraction   If-Match: 0
{ "subjects": [], "events": [ { "eventType": "HOLIDAY", "title": "Foundation day", "startDate": "2027-01-20" } ], … }
→ 200 { …, "version": 1 }

POST /api/academic/documents/d1/extraction/confirm   If-Match: 1
→ 200 { "subjects": 0, "units": 0, "topics": 0, "events": 1, "marksSubjects": 0, "exams": 0, "examsUpdated": 0, "questions": 0 }
```

### 3.5 Generate an exam plan
```http
POST /api/academic/exams/e1/plan
{ "mode": "EXAM_PREPARATION" }
→ 200 { "examId": "e1", "mode": "EXAM_PREPARATION", "planVersion": 1,
        "days": [ { "date": "2027-01-04", "items": [ { "id": "i1", "title": "Journal entries — learn",
                    "activityType": "CONCEPT_LEARNING", "minutes": 40, "priority": "MUST", "status": "PENDING" } ] } ],
        "summary": { … triage options and reasons … }, "setAside": [ … ], "pendingChange": null,
        "doneSessions": 0, "totalSessions": 18, "version": 0, … }
```
The full field list is in `docs/api/openapi.json`.

### 3.6 Answer a practice question
```http
POST /api/practice/sessions   { "type": "PRACTICE", "conceptId": "py-loops" }
→ 201 { "sessionId": "s1", "questions": [ { "id": "q1", "type": "MCQ", "stemMd": "…", "options": [ … ],
                                             "hintCount": 2, "origin": "CURATED" } ] }

POST /api/practice/sessions/s1/attempts   { "questionId": "q1", "response": { "selected": ["b"] }, "timeSpentMs": 41000 }
→ 200 { "attemptId": "a1", "correct": false, "score": 0, "maxScore": 1,
        "errorCategory": "CONCEPTUAL", "errorExplanation": "This looks like the idea hasn't clicked yet — …",
        "feedbackMd": "…", "masteryState": "CURRENTLY_LEARNING", "xpAwarded": 0,
        "nextSuggestion": { "action": "TRY_SIMILAR", "questionId": "q7" } }
```

### 3.7 Dashboard
`GET /api/dashboard` →
```json
{ "nextUp": { "ref": "plan-item:i1", "title": "Learn: Journal entries", "reason": "Today's planned session for your Financial Accounting internal (in 12 days)", "estimatedMinutes": 40, "action": { "type": "OPEN_LESSON", "conceptId": "k2" } },
  "lanes": { "MUST": [ … ], "SHOULD": [ … ], "EXPLORE": [ … ] },
  "progress": { "college": { "nextExam": "Financial Accounting I — Internal 1", "readiness": 0.42, "conceptsDemonstrated": 5 },
                "skills": { "activeGoal": "Python Fundamentals", "percentComplete": 0.3, "projectedCompletion": "2027-03-10" } },
  "upcoming": [ { "date": "2027-01-24", "title": "Internal 1 — Financial Accounting I", "type": "INTERNAL_EXAM", "verificationStatus": "STUDENT_UPLOADED" } ],
  "streak": { "current": 4, "longest": 9 }, "xpToday": 35, "missions": [ … ] }
```
Lane candidates (by `ref` prefix): `plan:` exam-plan sessions, `skill:` roadmap items, `review:` due revisions, `practice:`, `gap:`, `event:` calendar items, `connect:` and `explore:` suggestions, and (Phase 7)
`examplan:<examId>` — an upcoming exam within 30 days that has no active plan ("Make a study plan for …",
MUST when 14 days or less, else SHOULD; opens `/app/college/exams/{id}/plan`).

## Learning Studio and practice (Phase 4)
| Method | Path | Notes |
|---|---|---|
| GET | `/api/studio/concepts/{id}/lesson?level=&style=&mode=` | 200 `READY` (curated or your cached AI lesson), 202 `GENERATING` + `jobId`, or 200 `AI_SETUP_NEEDED` (no AI, no lesson — nothing is invented). `mode=EXAM` trims the hook and collapses "explore more". |
| GET | `/api/studio/lesson-jobs/{jobId}` | `GENERATING` → `READY` (with the lesson) or `FAILED` |
| POST | `/api/studio/lessons/{id}/variant` `{control}` | SIMPLER, MORE_DETAIL, REAL_WORLD, VISUAL, STEP_BY_STEP, ADVANCED, MORE_PRACTICE (needs AI; cached) |
| PUT | `/api/studio/lessons/{id}/progress` | reading progress and control counts |
| POST | `/api/content-reports` | `{targetType: LESSON\|QUESTION, targetId}` |
| POST | `/api/practice/sessions` | `{type, conceptId \| subjectId \| examId \| questionIds, count?}` → questions **without answers** |
| GET | `/api/practice/sessions/{id}` | resume after re-login |
| POST | `/api/practice/sessions/{id}/answers` | `{questionId, response, timeSpentMs}` → graded result, `SAVED` (mock exam) or `SELF_EVALUATION_NEEDED` |
| POST | `…/questions/{qid}/hint`, `…/solution`, `…/explain-mistake` | hint (counted), solution (marks assisted), AI explanation (on request) |
| POST | `/api/practice/sessions/{id}/complete` · GET `…/results` | score, per-topic breakdown, mistake categories, next steps |
| PUT/GET | `/api/practice/drafts/{questionId}` | written-answer autosave |
| POST | `/api/practice/code/run` | 503 `CODE_RUNNER_NOT_CONFIGURED` unless a runner is connected |

Answer shapes by question type: MCQ / MULTI_SELECT `{selected:[id]}`; TRUE_FALSE `{selected:true\|false}`; FILL_BLANK `{blanks:[…]}`;
NUMERICAL `{value, unit?}`; ORDERING `{order:[id]}`; JOURNAL_ENTRY `{rows:[{account,debit,credit}]}`; SHORT/LONG_ANSWER `{text}` (then
`{text, criterionScores}` or `{text, selfScore}` when scoring yourself); CODE `{source, selfChecked:[id]}`.

## Mastery, knowledge maps, gaps and progress (Phase 5)
| Method | Path | Notes |
|---|---|---|
| GET | `/api/knowledge-map/scopes?domain=ACADEMIC\|SKILL` | subjects, or skill tracks/goals the student can map |
| GET | `/api/knowledge-map?domain=ACADEMIC&subjectId=` / `?domain=SKILL&trackId=` / `&goalId=` | nodes (state, label, score, frontier, topological `order`; `coverage` for COVERAGE subjects), edges (`from` prerequisite → `to`), counts, "related in your other journey" (titles only) |
| GET | `/api/concepts/{id}` | mastery, "why this status" evidence (last 8 events), adaptations, prerequisites with state, dependants, open gap check |
| POST | `/api/concepts/{id}/prerequisites` `{prerequisiteId, strength}` | 201; 409 `PREREQUISITE_CYCLE` / `PREREQUISITE_EXISTS`; 400 across domains |
| DELETE | `/api/concepts/{id}/prerequisites/{pid}` | 204 for your own links; 403 for curated ones |
| POST | `/api/concepts/{id}/prerequisites/{pid}/confirm` | confirm a suggested link made for you |
| POST | `/api/concepts/{id}/pace` `{pace: SLOWER\|FASTER\|SYSTEM, difficultyPreference?, explanationStyle?}` | recorded as a student override |
| POST | `/api/gaps/diagnose` `{conceptId}` | 201; starts (or resumes) the 7-step check and its diagnostic session |
| GET | `/api/gaps/{id}` | current step, suspects, gap, findings |
| POST | `/api/gaps/{id}/answer` | advances once the step's work is done (400 if the diagnostic/re-check is unanswered) |
| GET | `/api/progress?domain=ACADEMIC\|SKILL` | states, weekly mastery trend, retention checks, gaps, readiness history (college), accuracy by type, written criteria, plan adherence, insights |
