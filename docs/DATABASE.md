# Database Design (PostgreSQL 16)

Status: V1–V6 applied (Phases 1–2); tables for later phases are still the Phase 0 design. This file is
updated when migrations land. Columns marked † are additions to the spec's minimum schema (explained at the end).

## 1. Conventions
- Primary keys `uuid DEFAULT gen_random_uuid()` (composite PKs where noted).
- Every table has `created_at timestamptz NOT NULL DEFAULT now()`; mutable tables also `updated_at` (set by the
  repository on update — no triggers, so the logic is visible in Java).
- Enumerations: `text` + `CHECK (col IN (...))`.
- Foreign keys always state `ON DELETE` (`CASCADE` for student-owned children, `SET NULL` for optional references,
  `RESTRICT` for shared catalogue data).
- An index on every foreign key and on each `(user_id, …)` lookup path.
- Student-owned tables carry `user_id`/`owner_user_id`; repositories always filter by it.
- Optimistic locking: `version int NOT NULL DEFAULT 0` on roadmaps, curricula, exams, concept_mastery.
- Emails stored lower-cased with a unique index on `lower(email)` (no citext extension needed).

## 2. Migration plan

| Migration | Phase | Contents |
|---|---|---|
| `V1__baseline.sql` | 1 ✅ | users, user_preferences, login_attempts, Spring Session tables, institutions, programmes, curriculum_regulations, audit_log, learning_outcome_events, content_reports |
| `V2__learning_core.sql` | 1 ✅ | curricula, subjects, units, skill_tracks, **learning_goals**, concepts, concept_prerequisites, concept_connections, concept_mastery, mastery_events (tables used by later phases; the dashboard already reads concept_mastery and learning_goals) |
| `V3__companion_settings.sql` | 1 ✅ | companion_settings (needed in Phase 1 for onboarding step 3 and Settings › Companion) |
| `V4__academic.sql` | 2 ✅ | academic_profiles, academic_profile_curricula, documents, extraction_jobs, academic_events, exams, exam_portions, marks_components, curriculum_share_requests, curriculum_confirmations† |
| `V5__questions_roadmaps_projects.sql` | 2 ✅ | questions, question_concepts, project_templates†, projects, project_milestones, roadmaps, roadmap_items, plan_changes |
| `V6__skill_projects.sql` | 2 ✅ | `project_milestones.estimated_minutes` + status index (milestones are scheduled into skill roadmaps) |
| `V7__ai_companion.sql` | 3 | conversations, messages, ai_usage_log, ai_daily_usage |
| `V8__connection_subject.sql` | 3 | `concept_connections.academic_subject_id` + unique index for AI suggestions |
| `V9__studio_assessment.sql` | 4 ✅ | lessons (curated / AI / AI variant), lesson_jobs, lesson_progress, practice_sessions, attempts, answer_drafts |
| `V10__adaptive.sql` ✅ | 5 | adaptation_decisions, gap_diagnoses, exam_readiness_history†; concept_mastery adds new_question_successes†, retention_passed_at†, application_misses†, difficulty_preference†, explanation_style†; mastery_events.attempt_id FK |
| `V11__motivation_resources.sql` | 6 | xp_ledger, daily_activity, streaks, badges, user_badges, missions, weekly_goals, resources, resource_links, resource_feedback, dashboard_item_states† |

Renumbering note (Phase 1, 2026-12-05): `learning_goals` moved into V2 and `companion_settings` into its own V3
because Phase 1 already uses them. Later migrations shift by one number.
Phase 2 (2026-12-06): V5 also holds projects (so roadmaps can reference milestones) and V6 adds milestone minutes;
later migrations shift by one more. Exact file names of future migrations may
still change; the rule that matters is that an applied migration is never renamed or edited.

Applied migrations are never edited; fixes go in new migrations.

## 3. Tables

### 3.1 Identity & preferences
| Table | Columns |
|---|---|
| `users` | id, email (unique lower), password_hash, display_name, role CHECK(STUDENT,ADMIN), timezone default 'Asia/Kolkata', age_confirmed_18_plus bool NOT NULL, consent_version, consent_at, status CHECK(ACTIVE,LOCKED,DELETED), must_change_password† bool default false, onboarding_completed† bool, primary_intent† CHECK(COLLEGE,SKILLS,BOTH) null, last_login_at, created_at, updated_at |
| `user_preferences` | user_id PK→users CASCADE, daily_study_minutes int default 30, weekday_minutes jsonb (`{"MON":30,…}`), rest_days† text[] (max 2), preferred_explanation_style CHECK(SIMPLE,BALANCED,DETAILED), prefers_visuals bool, preferred_language default 'en', interests text[], reduced_motion bool, theme CHECK(LIGHT,DARK,SYSTEM), serif_lessons† bool, text_scale† CHECK(SM,MD,LG), section_balance int CHECK 0–100 default 60, skills_paused bool, reminders_enabled† bool, quiet_hours jsonb, updated_at |
| `login_attempts` | id, email, ip, attempted_at, success; index (email, ip, attempted_at) |
| `SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES` | standard Spring Session JDBC PostgreSQL schema, created by Flyway |

### 3.2 Catalogue (shared reference data)
| Table | Columns |
|---|---|
| `institutions` | id, name, type CHECK(UNIVERSITY,AFFILIATED_COLLEGE,AUTONOMOUS_COLLEGE,BOARD), city, state, parent_university_id→institutions SET NULL, verified bool, added_by_user_id† SET NULL, is_sample† bool |
| `programmes` | id, institution_id→institutions RESTRICT, name, level CHECK(UG,PG,DIPLOMA), duration_semesters, verified†, added_by_user_id† |
| `curriculum_regulations` | id, programme_id, code, effective_from_academic_year, description, verified†, added_by_user_id† |
| `curricula` | id, institution_id, university_id, programme_id, regulation_id null, semester_no, academic_year, version, verification_status CHECK(OFFICIAL_VERIFIED,STUDENT_UPLOADED,AI_EXTRACTED_PENDING,OUTDATED), visibility CHECK(PRIVATE,SHARED,OFFICIAL), owner_user_id null CASCADE, source_document_id null, confirmations_count, supersedes_curriculum_id, version_lock (optimistic), is_sample†; index on the match key (university_id, programme_id, regulation_id, semester_no, academic_year) |
| `subjects` | id, curriculum_id CASCADE, code, name, credits, subject_category CHECK(PROGRAMMING,MATHEMATICS,PHYSICS,CHEMISTRY,ACCOUNTING,BUSINESS_THEORY,BIOLOGY,ECONOMICS,LANGUAGE,GENERAL), map_mode CHECK(PREREQUISITE_GRAPH,COVERAGE), order_index |
| `units` | id, subject_id CASCADE, number, title, order_index |
| `skill_tracks` | id, stable_key unique, title, category CHECK(PROGRAMMING,AI_ML,DATA_ANALYTICS,EXCEL,FINANCE,BUSINESS,COMMUNICATION,ENTREPRENEURSHIP,TECHNOLOGY,CREATIVE,OTHER), description, level, curated, owner_user_id null, verification_status |
| `concepts` | id, domain CHECK(ACADEMIC,SKILL), unit_id null CASCADE, skill_track_id null CASCADE, goal_id† null CASCADE (custom-goal concepts), owner_user_id null CASCADE, title, summary, kind CHECK(PROCEDURAL,CONCEPTUAL,THEORY), estimated_minutes, difficulty 1–5, order_index, stable_key unique null; CHECK exactly one parent for its domain |
| `concept_prerequisites` | concept_id, prerequisite_concept_id, strength CHECK(REQUIRED,HELPFUL), source CHECK(CURATED,AI_SUGGESTED,STUDENT_ADDED), confirmed, added_by_user_id†; PK(concept_id, prerequisite_concept_id); CHECK concept_id <> prerequisite_concept_id; cycles rejected in Java |
| `concept_connections` | id, academic_concept_id null, academic_subject_category† null, skill_concept_id null, skill_track_id null, relation CHECK(APPLIES,RELATED,BUILDS_ON), rationale, source, user_id† null (AI suggestions are per user) |

### 3.3 Student academic data
| Table | Columns |
|---|---|
| `academic_profiles` | id, user_id CASCADE, institution_id, university_id, programme_id, regulation_id null, regulation_confirmed†, current_year, current_semester, academic_year, exam_pattern_notes, active; **partial unique index (user_id) WHERE active** |
| `academic_profile_curricula` | academic_profile_id CASCADE, curriculum_id; PK both |
| `documents` | id, owner_user_id CASCADE, academic_profile_id null, doc_type CHECK(…7 types), original_filename, storage_key, mime_type, size_bytes, sha256, source_description, institution_id, university_id, programme_id, semester_no, regulation_id, academic_year, version, verification_status, visibility CHECK(PRIVATE) , supersedes_document_id, page_count, text_extractable, created_at, updated_at; index (owner_user_id, sha256) |
| `extraction_jobs` | id, document_id CASCADE, user_id, status CHECK(QUEUED,EXTRACTING_TEXT,AI_STRUCTURING,AWAITING_CONFIRMATION,CONFIRMED,FAILED,CANCELLED), method CHECK(AI,MANUAL), extracted_text_excerpt† (first N chars, for review), extracted_json jsonb, confidence_notes jsonb, error_code, error_message, ai_model, started_at, finished_at |
| `academic_events` | id, user_id, academic_profile_id, event_type CHECK(…8), title, start_date date, end_date date, subject_id null, source_document_id null, verification_status, notes |
| `exams` | id, user_id, academic_profile_id, name, exam_kind, subject_id, exam_date date, start_time time null, duration_minutes, total_marks, pattern jsonb, source_document_id, verification_status, status CHECK(UPCOMING,DONE,CANCELLED), version |
| `exam_portions` | id, exam_id CASCADE, unit_id null, concept_id null; CHECK (unit_id IS NOT NULL OR concept_id IS NOT NULL) |
| `marks_components` | id, user_id, subject_id CASCADE, component CHECK(…6), max_marks, weight_percent, source_document_id, verification_status |
| `curriculum_share_requests` | id, curriculum_id, requested_by, status CHECK(PENDING,APPROVED_SHARED,VERIFIED_OFFICIAL,REJECTED), reviewer_id, review_notes, reviewed_at |

### 3.4 Questions & assessment
| Table | Columns |
|---|---|
| `questions` | id, origin CHECK(PREVIOUS_YEAR,AI_GENERATED,CURATED,STUDENT_ADDED), owner_user_id null, visibility CHECK(PRIVATE,SHARED,PUBLIC_CURATED), domain, subject_id, unit_id, primary_concept_id, question_type CHECK(…10), cognitive_level CHECK(RECALL,UNDERSTAND,APPLY,ANALYSE), is_application, marks, difficulty null, exam_year, exam_session, source_document_id, stem_md, options jsonb, answer_key jsonb, rubric jsonb, model_answer_md, explanation_md, hints jsonb, code_spec† jsonb (language, starter, visible tests, hidden tests — hidden part never sent to client), language, verified, report_count, created_by_model, is_sample†, stable_key† unique null |
| `question_concepts` | question_id, concept_id, confidence† numeric null, confirmed† bool; PK both |
| `practice_sessions` | id, user_id, domain, session_type CHECK(…7), exam_id null, concept_id null, gap_diagnosis_id† null, question_ids† uuid[] (planned order), status CHECK(ACTIVE,COMPLETED,ABANDONED), started_at, completed_at, score, max_score |
| `attempts` | id, user_id, session_id, question_id, response jsonb, is_correct, score, max_score, hints_used, solution_viewed, time_spent_ms, error_category CHECK(…7), feedback jsonb, feedback_source CHECK(RULES,AI,SELF), ai_estimate, submitted† bool (false while hints are being taken), created_at; index (user_id, question_id, created_at) |
| `answer_drafts` | user_id, question_id, content, updated_at; PK both |

### 3.5 Studio
| Table | Columns |
|---|---|
| `lessons` | id, concept_id CASCADE, level, style, origin, content jsonb, language, version, ai_model, prompt_version, quality_status, report_count, owner_user_id† null (private AI lessons), stable_key† unique null; UNIQUE(concept_id, level, style, language, origin, version, owner_user_id) |
| `lesson_jobs`† | id, user_id, concept_id, level, style, status, lesson_id null, error_code, created_at, finished_at |
| `lesson_progress` | user_id, lesson_id, last_block_index, checkpoints_passed, started_at, completed_at; PK both |
| `content_reports` | id, user_id, target_type CHECK(LESSON,QUESTION,AI_MESSAGE,RESOURCE + CURRICULUM,EXAM,ACADEMIC_EVENT if R-06), target_id, reason, details, status, resolved_by, resolved_at |

### 3.6 Learning intelligence
| Table | Columns |
|---|---|
| `concept_mastery` | user_id, concept_id, domain† (denormalised for fast per-section queries), state CHECK(…7), mastery_score numeric(4,3), graded_attempts, distinct_question_types, question_types_seen† text[], application_successes, sessions_with_evidence, evidence_days† int, last_evidence_at, demonstrated_at, mastered_at, next_review_at, review_interval_days, consecutive_correct, consecutive_incorrect, last_error_category, pace_level −2..2, student_pace_override null, version; PK(user_id, concept_id); index (user_id, domain, state) |
| `mastery_events` | id, user_id, concept_id, event_type, attempt_id null, outcome, score_before, score_after, state_before, state_after, explanation, created_at |
| `adaptation_decisions` | id, user_id, concept_id, decision CHECK(…8), reason_code, reason_text, applied, student_overridden, created_at |
| `gap_diagnoses` | id, user_id, target_concept_id, status CHECK(IN_PROGRESS,GAP_FOUND,NO_GAP,RESOLVED), step† int (1–7), trigger_source† CHECK(STUDENT,ADAPTIVE_RULE), suspected_prerequisite_ids uuid[], confirmed_gap_concept_id, diagnostic_session_id†, remediation_session_id, reassessment_session_id†, findings† jsonb, created_at, updated_at |
| `exam_readiness_history`† | user_id, exam_id, day, readiness, mastery — PK (user_id, exam_id, day); one value per exam per day for the Progress page |

### 3.7 Goals, roadmaps, projects
| Table | Columns |
|---|---|
| `learning_goals` | id, user_id, domain CHECK(SKILL), title, motivation, desired_outcome, current_level, weekly_minutes, target_date, skill_track_id null, status CHECK(ACTIVE,PAUSED,COMPLETED,ARCHIVED), projected_completion_date†, projection_reason† |
| `roadmaps` | id, user_id, domain, goal_id null, exam_id null, mode CHECK(DEEP_LEARNING,EXAM_PREPARATION,EXAM_SPRINT,SKILL), status CHECK(ACTIVE,SUPERSEDED,COMPLETED), generated_by CHECK(RULES,AI_ASSISTED,MANUAL), plan_version, last_auto_replan_on† date, triage_summary† jsonb, version |
| `roadmap_items` | id, roadmap_id CASCADE, concept_id null, project_milestone_id null, activity_type CHECK(…9), title, scheduled_date, estimated_minutes, order_index, priority CHECK(MUST,SHOULD,OPTIONAL), status CHECK(PENDING,IN_PROGRESS,DONE,SKIPPED,MISSED,DEPRIORITISED), is_foundation† bool, completed_at, evidence_required, actual_minutes |
| `plan_changes` | id, roadmap_id CASCADE, trigger CHECK(…7), summary, details jsonb, requires_acceptance, accepted null, created_at |
| `projects` | id, user_id, goal_id, template_key† null, title, description, status |
| `project_milestones` | id, project_id CASCADE, title, description, acceptance_checklist jsonb, linked_concept_ids† uuid[], status CHECK(PENDING,SUBMITTED,COMPLETED), submission† jsonb, submitted_at, feedback jsonb |

### 3.8 Resources
`resources` (id, owner_user_id null, resource_type, title, url, document_id, provider_name, description, language,
level, teaching_style text[], curated, review_status, reviewer_notes, verified_by_author_note†),
`resource_links` (id, resource_id CASCADE, target_type, target_id, domain, user_id†),
`resource_feedback` (user_id, resource_id, helpful, clarity, comment, created_at; PK user_id+resource_id).

### 3.9 Companion & AI
`companion_settings` (user_id PK, assistant_name default 'Nova', avatar_preset, color_theme, personality,
communication_style jsonb, position, visible), `conversations` (id, user_id, domain, context_type, context_id,
title, archived, updated_at), `messages` (id, conversation_id CASCADE, role, content, actions† jsonb,
input_tokens, output_tokens, model, created_at), `ai_usage_log` (as spec), `ai_daily_usage` (user_id null =
global row via sentinel, usage_date, tokens_used, requests; PK user_id+usage_date).

### 3.10 Motivation
`xp_ledger` (UNIQUE(user_id, reason_code, source_type, source_id)), `daily_activity` (PK user_id+activity_date),
`streaks`, `badges`, `user_badges` (PK user_id+badge_id), `missions`, `weekly_goals` (PK user_id+week_start),
`dashboard_item_states`† (user_id, item_ref, state CHECK(PINNED,SNOOZED,SKIPPED), until timestamptz; PK
user_id+item_ref) — stores pin/snooze/skip from the dashboard.

### 3.11 Analytics & admin
`learning_outcome_events` (id, user_id, event_type, payload jsonb, created_at), `audit_log` (id, actor_user_id,
action, target_type, target_id, details jsonb without personal content, created_at).

## 4. ER diagram (core relationships)

```mermaid
erDiagram
  users ||--|| user_preferences : has
  users ||--o{ academic_profiles : has
  academic_profiles }o--o{ curricula : follows
  institutions ||--o{ programmes : offers
  programmes ||--o{ curriculum_regulations : has
  curricula ||--o{ subjects : contains
  subjects ||--o{ units : contains
  units ||--o{ concepts : "academic topics"
  skill_tracks ||--o{ concepts : "skill concepts"
  learning_goals ||--o{ concepts : "custom concepts"
  concepts ||--o{ concept_prerequisites : requires
  users ||--o{ documents : owns
  documents ||--o{ extraction_jobs : processed_by
  users ||--o{ exams : has
  exams ||--o{ exam_portions : covers
  subjects ||--o{ marks_components : weighted_by
  questions }o--o{ concepts : tagged
  users ||--o{ practice_sessions : runs
  practice_sessions ||--o{ attempts : contains
  questions ||--o{ attempts : answered_in
  concepts ||--o{ lessons : taught_by
  users ||--o{ concept_mastery : tracks
  concepts ||--o{ concept_mastery : measured
  concept_mastery ||--o{ mastery_events : audited_by
  users ||--o{ learning_goals : sets
  users ||--o{ roadmaps : follows
  roadmaps ||--o{ roadmap_items : schedules
  roadmaps ||--o{ plan_changes : explains
  learning_goals ||--o{ projects : has
  projects ||--o{ project_milestones : has
  users ||--o{ resources : organises
  resources ||--o{ resource_links : linked_to
  users ||--|| companion_settings : customises
  users ||--o{ conversations : has
  conversations ||--o{ messages : contains
  users ||--o{ xp_ledger : earns
  users ||--|| streaks : keeps
  users ||--o{ gap_diagnoses : diagnoses
```

## 5. Ownership rules (who can see what)
- **Private (owner only)**: documents, extraction_jobs, academic_profiles, academic_events, exams, marks_components,
  practice_sessions, attempts, answer_drafts, concept_mastery, mastery_events, adaptation_decisions,
  gap_diagnoses, learning_goals, roadmaps(+items, changes), projects(+milestones), resources with owner, resource
  links, conversations, messages, companion_settings, xp/streak/missions/badges rows, lesson_progress.
- **Curricula**: PRIVATE → owner only; SHARED/OFFICIAL → any student whose profile exactly matches the curriculum
  key (C-08). Subjects/units/concepts inherit visibility from their curriculum.
- **Questions**: PRIVATE → owner; SHARED → same-curriculum students; PUBLIC_CURATED → everyone.
- **Lessons**: curated/shared-concept lessons → everyone who can see the concept; `owner_user_id` set → owner only.
- **Catalogue entries**: verified → everyone; unverified → only the student who added them (and admins).
- Repositories expose `findByIdForUser(id, userId)`; foreign or missing → `NotFoundException` → 404.

## 6. Additions to the spec schema (†) and why
- `users.must_change_password` — needed by R-05 (admin-assisted reset) if approved; harmless otherwise.
- `users.onboarding_completed`, `primary_intent` — drive the dashboard's first next step (M.1).
- `user_preferences.rest_days`, `serif_lessons`, `text_scale`, `reminders_enabled` — settings required by M.18/M.22/E.3.
- `concepts.goal_id` — custom AI/manual skill goals own their concepts (M.8).
- `concept_mastery.domain`, `question_types_seen`, `evidence_days` — needed to evaluate M.13 rules efficiently.
- `lesson_jobs`, `lessons.owner_user_id` — async generation + private-lesson caching rule (D.9).
- `practice_sessions.question_ids`, `attempts.submitted` — planned question order; graded-attempt state for the
  tutor's hints-only policy (M.15).
- `gap_diagnoses.step` and session links — resumable 7-step flow (M.14).
- `roadmaps.last_auto_replan_on`, `triage_summary`; `roadmap_items.is_foundation` — M.5 stability and triage.
- `dashboard_item_states` — persisted pin/snooze/skip (M.19).
- `is_sample`, `stable_key` — label demo data and make seeds idempotent.
- `questions.code_spec` — coding exercises with hidden tests kept server-side (M.11).
- `curriculum_confirmations` (V4) — one row per student who adopted a shared syllabus, so "confirmed by N students"
  counts people, not clicks (M.2).
- `project_templates` (V5) — seeded project blueprints per skill track; starting one copies its milestones into the
  student's own `projects`/`project_milestones` (M.9).
- `project_milestones.estimated_minutes` (V6) — lets the skill planner schedule project work into weekly roadmaps.
