# REST API

Status: Phase 0 design. The machine-readable contract (`docs/api/openapi.json`) is exported from springdoc at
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
| Catalog | `GET /api/catalog/institutions?q=&type=` · `POST /api/catalog/institutions` · `GET/POST /api/catalog/programmes` · `GET/POST /api/catalog/regulations` | 2 |
| Academic profile & curricula | `GET/POST/PUT /api/academic/profiles` · `GET /api/academic/curricula/matches` · `POST /api/academic/curricula` (own) · `POST /api/academic/curricula/{id}/adopt` · `GET /api/academic/curricula/{id}` · `POST /api/academic/curricula/{id}/share-requests` | 2 |
| Subjects/units/topics | `GET/POST/PUT/DELETE /api/academic/subjects`, `/units`, `/concepts` (manual entry) | 2 |
| Documents & extraction | `POST /api/academic/documents` (multipart) · `GET …/documents` · `GET …/{id}` · `GET …/{id}/download` · `DELETE …/{id}` · `POST …/{id}/extract` · `GET …/{id}/extraction` · `PUT …/{id}/extraction` · `POST …/{id}/extraction/confirm` · `POST …/{id}/extraction/reject` | 2 (AI path 3) |
| Calendar, exams, marks | `GET/POST/PUT/DELETE /api/academic/events` · `…/exams` (+ portions) · `…/marks` | 2 |
| Exam plan & readiness | `POST /api/academic/exams/{id}/plan` · `GET …/plan` · `POST …/plan/replan` · `GET …/plan/changes` · `POST …/plan/changes/{cid}/accept` · `…/reject` · `GET …/readiness` · `PATCH /api/roadmaps/items/{itemId}` | 2 / 5 |
| Questions | `GET /api/questions` (filters) · `POST` · `PUT/DELETE /{id}` · `POST /{id}/concepts` · `POST /{id}/concept-suggestions` (AI) · `GET /api/questions/patterns?subjectId=` · `POST /api/questions/generate-similar` (AI) | 2 / 3 |
| Skills | `GET /api/skills/tracks` · `GET …/tracks/{id}` · `GET/POST /api/skills/goals` · `GET/PUT/DELETE …/goals/{id}` · `POST …/goals/{id}/roadmap` (`mode`: TRACK, AI, MANUAL) · `POST …/goals/{id}/roadmap/confirm` (AI draft) · `GET/POST …/goals/{id}/placement` · `GET …/goals/{id}/roadmap` · `GET/POST /api/skills/projects` · `POST /api/skills/projects/{id}/milestones/{mid}/submit` | 2 / 3 |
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
| Admin | `GET /api/admin/verification-queue` · `POST /api/admin/catalog/{type}/{id}/verify` · `POST /api/admin/share-requests/{id}/decision` · `GET /api/admin/content-reports` · `POST …/{id}/resolve` · `GET/POST/PUT /api/admin/resources` · `GET /api/admin/ai-usage?from=&to=` · `GET /api/admin/stats` · `POST /api/admin/users/{id}/temporary-password` (R-05) | 6 |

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

### 3.4 Upload a document and confirm extraction
```http
POST /api/academic/documents   (multipart: file, docType=SYLLABUS, semesterNo=1, academicYear=2026-27, …)
→ 201 { "id": "d1", "docType": "SYLLABUS", "verificationStatus": "STUDENT_UPLOADED", "visibility": "PRIVATE", "version": 1 }

POST /api/academic/documents/d1/extract
→ 202 { "jobId": "j1", "status": "QUEUED" }

GET /api/academic/documents/d1/extraction
→ 200 { "status": "AWAITING_CONFIRMATION", "method": "AI",
        "draft": { "subjects": [ { "code": "BC101", "name": "Financial Accounting I", "confidence": "HIGH",
                                   "sourceExcerpt": "BC101 Financial Accounting I (4 credits)",
                                   "units": [ { "number": 1, "title": "Introduction", "topics": [ … ] } ] } ] },
        "needsCheck": [ "subjects[0].credits" ] }
   or   { "status": "FAILED", "errorCode": "SCANNED_DOCUMENT", "manualEntryAvailable": true }
   or   { "status": "AWAITING_CONFIRMATION", "method": "MANUAL", "textExcerpt": "…" }   (AI not configured)

POST /api/academic/documents/d1/extraction/confirm   { "draft": { …edited… } }
→ 200 { "curriculumId": "c1", "created": { "subjects": 2, "units": 9, "concepts": 41, "events": 0 } }
```

### 3.5 Generate an exam plan
```http
POST /api/academic/exams/e1/plan
{ "mode": "EXAM_PREPARATION", "weekdayMinutes": { "MON": 60, "TUE": 45, "SAT": 120 } }
→ 201 {
  "roadmapId": "r1", "mode": "EXAM_PREPARATION", "planVersion": 1,
  "suggestedMode": "EXAM_PREPARATION", "assumedEqualWeighting": false,
  "days": [ { "date": "2027-01-04", "items": [
      { "id": "i1", "title": "Learn: Journal entries", "activityType": "CONCEPT_LEARNING",
        "estimatedMinutes": 40, "priority": "MUST", "isFoundation": false, "status": "PENDING" } ] } ],
  "revisionDays": [ "2027-01-23" ],
  "triage": { "applied": true, "deprioritised": [ { "conceptId": "k9", "title": "Depreciation methods",
              "reason": "Low marks weight and not enough time before 24 Jan" } ],
              "options": [ "ADD_20_MIN_PER_DAY", "SWITCH_TO_SPRINT", "KEEP_AS_IS" ] },
  "why": [ "Unit 2 is worth 30% of the marks and you have not started it yet.", "…" ] }
```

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
