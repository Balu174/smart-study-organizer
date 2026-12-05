-- =====================================================================
-- V5 question bank, roadmaps / exam plans with their change history,
-- and practical projects. Shared by both learning sections (domain column).
-- =====================================================================

CREATE TABLE questions (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    origin             text NOT NULL CHECK (origin IN ('PREVIOUS_YEAR', 'AI_GENERATED', 'CURATED', 'STUDENT_ADDED')),
    owner_user_id      uuid REFERENCES users (id) ON DELETE CASCADE,
    visibility         text NOT NULL DEFAULT 'PRIVATE' CHECK (visibility IN ('PRIVATE', 'SHARED', 'PUBLIC_CURATED')),
    domain             text NOT NULL CHECK (domain IN ('ACADEMIC', 'SKILL')),
    subject_id         uuid REFERENCES subjects (id) ON DELETE CASCADE,
    unit_id            uuid REFERENCES units (id) ON DELETE SET NULL,
    skill_track_id     uuid REFERENCES skill_tracks (id) ON DELETE CASCADE,
    primary_concept_id uuid REFERENCES concepts (id) ON DELETE SET NULL,
    question_type      text NOT NULL CHECK (question_type IN ('MCQ', 'MULTI_SELECT', 'TRUE_FALSE', 'FILL_BLANK', 'NUMERICAL',
                                                              'SHORT_ANSWER', 'LONG_ANSWER', 'CODE', 'JOURNAL_ENTRY', 'ORDERING')),
    cognitive_level    text NOT NULL DEFAULT 'UNDERSTAND' CHECK (cognitive_level IN ('RECALL', 'UNDERSTAND', 'APPLY', 'ANALYSE')),
    is_application     boolean NOT NULL DEFAULT false,
    marks              numeric(6, 2) CHECK (marks > 0 AND marks <= 100),
    difficulty         int CHECK (difficulty BETWEEN 1 AND 5),
    exam_year          int CHECK (exam_year BETWEEN 1950 AND 2100),
    exam_session       text,
    source_document_id uuid REFERENCES documents (id) ON DELETE SET NULL,
    stem_md            text NOT NULL,
    options            jsonb,
    answer_key         jsonb,
    rubric             jsonb,
    model_answer_md    text,
    explanation_md     text,
    hints              jsonb,
    code_spec          jsonb,
    language           text NOT NULL DEFAULT 'en',
    verified           boolean NOT NULL DEFAULT false,
    report_count       int NOT NULL DEFAULT 0,
    created_by_model   text,
    is_sample          boolean NOT NULL DEFAULT false,
    stable_key         text UNIQUE,
    version            int NOT NULL DEFAULT 0,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),
    -- A previous-year question must say which exam it came from.
    CONSTRAINT pyq_has_year CHECK (origin <> 'PREVIOUS_YEAR' OR exam_year IS NOT NULL),
    -- Private questions have an owner; curated ones do not.
    CONSTRAINT question_owner_matches_visibility CHECK (
        (visibility = 'PUBLIC_CURATED' AND owner_user_id IS NULL) OR (visibility <> 'PUBLIC_CURATED' AND owner_user_id IS NOT NULL))
);
CREATE INDEX questions_owner_idx ON questions (owner_user_id, created_at DESC);
CREATE INDEX questions_subject_idx ON questions (subject_id);
CREATE INDEX questions_unit_idx ON questions (unit_id);
CREATE INDEX questions_track_idx ON questions (skill_track_id);
CREATE INDEX questions_concept_idx ON questions (primary_concept_id);
CREATE INDEX questions_document_idx ON questions (source_document_id);

CREATE TABLE question_concepts (
    question_id uuid NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    concept_id  uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    confidence  numeric(4, 3) CHECK (confidence BETWEEN 0 AND 1),
    confirmed   boolean NOT NULL DEFAULT true,
    PRIMARY KEY (question_id, concept_id)
);
CREATE INDEX question_concepts_concept_idx ON question_concepts (concept_id);

-- Project templates come from curated seed content (one or more per curated track).
CREATE TABLE project_templates (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    stable_key     text NOT NULL UNIQUE,
    skill_track_id uuid NOT NULL REFERENCES skill_tracks (id) ON DELETE CASCADE,
    title          text NOT NULL,
    description    text NOT NULL,
    milestones     jsonb NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX project_templates_track_idx ON project_templates (skill_track_id);

CREATE TABLE projects (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    goal_id      uuid REFERENCES learning_goals (id) ON DELETE CASCADE,
    template_key text,
    title        text NOT NULL,
    description  text,
    status       text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'COMPLETED', 'ARCHIVED')),
    version      int NOT NULL DEFAULT 0,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX projects_user_idx ON projects (user_id, status);
CREATE INDEX projects_goal_idx ON projects (goal_id);

CREATE TABLE project_milestones (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id           uuid NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    order_index          int  NOT NULL DEFAULT 0,
    title                text NOT NULL,
    description          text,
    acceptance_checklist jsonb NOT NULL DEFAULT '[]'::jsonb,
    linked_concept_ids   uuid[] NOT NULL DEFAULT '{}',
    status               text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SUBMITTED', 'COMPLETED')),
    submission           jsonb,
    submitted_at         timestamptz,
    completed_at         timestamptz,
    feedback             jsonb,
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX project_milestones_project_idx ON project_milestones (project_id, order_index);

CREATE TABLE roadmaps (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    domain             text NOT NULL CHECK (domain IN ('ACADEMIC', 'SKILL')),
    goal_id            uuid REFERENCES learning_goals (id) ON DELETE CASCADE,
    exam_id            uuid REFERENCES exams (id) ON DELETE CASCADE,
    mode               text NOT NULL CHECK (mode IN ('DEEP_LEARNING', 'EXAM_PREPARATION', 'EXAM_SPRINT', 'SKILL')),
    status             text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUPERSEDED', 'COMPLETED')),
    generated_by       text NOT NULL CHECK (generated_by IN ('RULES', 'AI_ASSISTED', 'MANUAL')),
    plan_version       int  NOT NULL DEFAULT 1,
    last_auto_replan_on date,
    triage_summary     jsonb,
    minutes_overrides  jsonb,
    version            int  NOT NULL DEFAULT 0,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT roadmap_target CHECK ((domain = 'ACADEMIC' AND exam_id IS NOT NULL) OR (domain = 'SKILL' AND goal_id IS NOT NULL))
);
CREATE INDEX roadmaps_user_idx ON roadmaps (user_id, status);
CREATE INDEX roadmaps_goal_idx ON roadmaps (goal_id);
CREATE INDEX roadmaps_exam_idx ON roadmaps (exam_id);
CREATE UNIQUE INDEX roadmaps_one_active_per_exam ON roadmaps (exam_id) WHERE status = 'ACTIVE' AND exam_id IS NOT NULL;
CREATE UNIQUE INDEX roadmaps_one_active_per_goal ON roadmaps (goal_id) WHERE status = 'ACTIVE' AND goal_id IS NOT NULL;

CREATE TABLE roadmap_items (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    roadmap_id           uuid NOT NULL REFERENCES roadmaps (id) ON DELETE CASCADE,
    concept_id           uuid REFERENCES concepts (id) ON DELETE SET NULL,
    project_milestone_id uuid REFERENCES project_milestones (id) ON DELETE SET NULL,
    activity_type        text NOT NULL CHECK (activity_type IN ('CONCEPT_LEARNING', 'PROBLEM_SOLVING', 'WRITTEN_PRACTICE',
                                                                'REVISION', 'ASSESSMENT', 'MOCK_EXAM', 'PRACTICE',
                                                                'PROJECT_WORK', 'EXPLORATION')),
    title                text NOT NULL,
    scheduled_date       date,
    estimated_minutes    int  NOT NULL CHECK (estimated_minutes BETWEEN 1 AND 600),
    order_index          int  NOT NULL DEFAULT 0,
    priority             text NOT NULL DEFAULT 'SHOULD' CHECK (priority IN ('MUST', 'SHOULD', 'OPTIONAL')),
    status               text NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'IN_PROGRESS', 'DONE', 'SKIPPED', 'MISSED', 'DEPRIORITISED')),
    is_foundation        boolean NOT NULL DEFAULT false,
    reason               text,
    completed_at         timestamptz,
    evidence_required    boolean NOT NULL DEFAULT false,
    actual_minutes       int CHECK (actual_minutes BETWEEN 0 AND 1440),
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX roadmap_items_roadmap_idx ON roadmap_items (roadmap_id, scheduled_date, order_index);
CREATE INDEX roadmap_items_concept_idx ON roadmap_items (concept_id);
CREATE INDEX roadmap_items_milestone_idx ON roadmap_items (project_milestone_id);

CREATE TABLE plan_changes (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    roadmap_id          uuid NOT NULL REFERENCES roadmaps (id) ON DELETE CASCADE,
    trigger             text NOT NULL CHECK (trigger IN ('MISSED_SESSIONS', 'TOOK_LONGER', 'LEARNED_FASTER', 'EXAM_DATE_CHANGED',
                                                         'PORTIONS_CHANGED', 'AVAILABILITY_CHANGED', 'STUDENT_REQUEST')),
    summary             text NOT NULL,
    details             jsonb,
    requires_acceptance boolean NOT NULL DEFAULT false,
    accepted            boolean,
    decided_at          timestamptz,
    created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX plan_changes_roadmap_idx ON plan_changes (roadmap_id, created_at DESC);
