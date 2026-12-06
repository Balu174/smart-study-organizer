-- =====================================================================
-- V9: Learning Studio (lessons) and the practice / assessment engine.
-- =====================================================================
CREATE TABLE lessons (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    concept_id     uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    level          text NOT NULL DEFAULT 'BEGINNER' CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    style          text NOT NULL DEFAULT 'BALANCED' CHECK (style IN ('SIMPLE', 'BALANCED', 'DETAILED')),
    origin         text NOT NULL CHECK (origin IN ('CURATED', 'AI', 'AI_VARIANT')),
    content        jsonb NOT NULL,
    language       text NOT NULL DEFAULT 'en',
    version        int NOT NULL DEFAULT 1,
    ai_model       text,
    prompt_version text,
    quality_status text NOT NULL DEFAULT 'OK' CHECK (quality_status IN ('OK', 'REPORTED', 'HIDDEN')),
    report_count   int NOT NULL DEFAULT 0,
    owner_user_id  uuid REFERENCES users (id) ON DELETE CASCADE,
    stable_key     text UNIQUE,
    created_at     timestamptz NOT NULL DEFAULT now(),
    -- AI lessons are private to the student who asked for them; curated lessons have no owner.
    CONSTRAINT lesson_owner_matches_origin CHECK ((origin = 'CURATED' AND owner_user_id IS NULL) OR (origin <> 'CURATED' AND owner_user_id IS NOT NULL))
);
CREATE INDEX lessons_concept_idx ON lessons (concept_id, origin);
CREATE INDEX lessons_owner_idx ON lessons (owner_user_id, concept_id);

CREATE TABLE lesson_jobs (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    concept_id  uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    level       text NOT NULL,
    style       text NOT NULL,
    status      text NOT NULL DEFAULT 'QUEUED' CHECK (status IN ('QUEUED', 'GENERATING', 'READY', 'FAILED')),
    lesson_id   uuid REFERENCES lessons (id) ON DELETE SET NULL,
    error_code  text,
    error_message text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz
);
CREATE INDEX lesson_jobs_user_idx ON lesson_jobs (user_id, created_at DESC);
CREATE INDEX lesson_jobs_concept_idx ON lesson_jobs (concept_id);
CREATE INDEX lesson_jobs_lesson_idx ON lesson_jobs (lesson_id);

CREATE TABLE lesson_progress (
    user_id           uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    lesson_id         uuid NOT NULL REFERENCES lessons (id) ON DELETE CASCADE,
    last_block_index  int NOT NULL DEFAULT 0 CHECK (last_block_index >= 0),
    checkpoints_passed int NOT NULL DEFAULT 0,
    control_counts    jsonb NOT NULL DEFAULT '{}'::jsonb,
    started_at        timestamptz NOT NULL DEFAULT now(),
    completed_at      timestamptz,
    updated_at        timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, lesson_id)
);
CREATE INDEX lesson_progress_lesson_idx ON lesson_progress (lesson_id);

CREATE TABLE practice_sessions (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    domain        text NOT NULL CHECK (domain IN ('ACADEMIC', 'SKILL')),
    session_type  text NOT NULL CHECK (session_type IN ('LESSON_CHECK', 'PRACTICE', 'QUIZ', 'DIAGNOSTIC', 'RETENTION_CHECK',
                                                       'MOCK_EXAM', 'PYQ_PRACTICE')),
    exam_id       uuid REFERENCES exams (id) ON DELETE SET NULL,
    concept_id    uuid REFERENCES concepts (id) ON DELETE SET NULL,
    subject_id    uuid REFERENCES subjects (id) ON DELETE SET NULL,
    question_ids  uuid[] NOT NULL DEFAULT '{}',
    time_limit_minutes int,
    status        text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'COMPLETED', 'ABANDONED')),
    started_at    timestamptz NOT NULL DEFAULT now(),
    completed_at  timestamptz,
    score         numeric(8, 2),
    max_score     numeric(8, 2)
);
CREATE INDEX practice_sessions_user_idx ON practice_sessions (user_id, status, started_at DESC);
CREATE INDEX practice_sessions_concept_idx ON practice_sessions (concept_id);
CREATE INDEX practice_sessions_exam_idx ON practice_sessions (exam_id);
CREATE INDEX practice_sessions_subject_idx ON practice_sessions (subject_id);

CREATE TABLE attempts (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    session_id      uuid NOT NULL REFERENCES practice_sessions (id) ON DELETE CASCADE,
    question_id     uuid NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    response        jsonb,
    is_correct      boolean,
    score           numeric(8, 2) NOT NULL DEFAULT 0,
    max_score       numeric(8, 2) NOT NULL DEFAULT 1,
    hints_used      int NOT NULL DEFAULT 0,
    solution_viewed boolean NOT NULL DEFAULT false,
    time_spent_ms   int,
    error_category  text NOT NULL DEFAULT 'NONE' CHECK (error_category IN ('NONE', 'CONCEPTUAL', 'APPLICATION', 'CARELESS',
                                                                          'NEEDS_PRACTICE', 'FORGOTTEN', 'UNKNOWN')),
    feedback        jsonb,
    feedback_source text CHECK (feedback_source IN ('RULES', 'AI', 'SELF')),
    ai_estimate     boolean NOT NULL DEFAULT false,
    submitted       boolean NOT NULL DEFAULT false,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    UNIQUE (session_id, question_id)
);
CREATE INDEX attempts_user_question_idx ON attempts (user_id, question_id, created_at);
CREATE INDEX attempts_question_idx ON attempts (question_id);

CREATE TABLE answer_drafts (
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    question_id uuid NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    content     text NOT NULL,
    updated_at  timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, question_id)
);
CREATE INDEX answer_drafts_question_idx ON answer_drafts (question_id);
