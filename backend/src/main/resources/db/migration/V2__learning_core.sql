-- =====================================================================
-- V2 learning core: curricula, subjects, units, skill tracks, goals,
-- concepts, prerequisites, connections, mastery. These tables are shared
-- by both learning sections; rows are separated by the "domain" column.
-- =====================================================================

CREATE TABLE curricula (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id           uuid REFERENCES institutions (id) ON DELETE RESTRICT,
    university_id            uuid REFERENCES institutions (id) ON DELETE RESTRICT,
    programme_id             uuid NOT NULL REFERENCES programmes (id) ON DELETE RESTRICT,
    regulation_id            uuid REFERENCES curriculum_regulations (id) ON DELETE RESTRICT,
    semester_no              int  NOT NULL CHECK (semester_no BETWEEN 1 AND 16),
    academic_year            text NOT NULL,
    version                  int  NOT NULL DEFAULT 1,
    verification_status      text NOT NULL DEFAULT 'STUDENT_UPLOADED'
        CHECK (verification_status IN ('OFFICIAL_VERIFIED', 'STUDENT_UPLOADED', 'AI_EXTRACTED_PENDING', 'OUTDATED')),
    visibility               text NOT NULL DEFAULT 'PRIVATE' CHECK (visibility IN ('PRIVATE', 'SHARED', 'OFFICIAL')),
    owner_user_id            uuid REFERENCES users (id) ON DELETE CASCADE,
    source_document_id       uuid,           -- FK added in V3 when the documents table exists
    confirmations_count      int  NOT NULL DEFAULT 0,
    supersedes_curriculum_id uuid REFERENCES curricula (id) ON DELETE SET NULL,
    version_lock             int  NOT NULL DEFAULT 0,
    is_sample                boolean NOT NULL DEFAULT false,
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX curricula_match_idx ON curricula (university_id, programme_id, regulation_id, semester_no, academic_year);
CREATE INDEX curricula_institution_idx ON curricula (institution_id);
CREATE INDEX curricula_programme_idx ON curricula (programme_id);
CREATE INDEX curricula_regulation_idx ON curricula (regulation_id);
CREATE INDEX curricula_owner_idx ON curricula (owner_user_id);
CREATE INDEX curricula_supersedes_idx ON curricula (supersedes_curriculum_id);

CREATE TABLE subjects (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    curriculum_id    uuid NOT NULL REFERENCES curricula (id) ON DELETE CASCADE,
    code             text,
    name             text NOT NULL,
    credits          numeric(4, 1),
    subject_category text NOT NULL DEFAULT 'GENERAL'
        CHECK (subject_category IN ('PROGRAMMING', 'MATHEMATICS', 'PHYSICS', 'CHEMISTRY', 'ACCOUNTING',
                                    'BUSINESS_THEORY', 'BIOLOGY', 'ECONOMICS', 'LANGUAGE', 'GENERAL')),
    map_mode         text NOT NULL DEFAULT 'PREREQUISITE_GRAPH' CHECK (map_mode IN ('PREREQUISITE_GRAPH', 'COVERAGE')),
    order_index      int  NOT NULL DEFAULT 0,
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX subjects_curriculum_idx ON subjects (curriculum_id, order_index);

CREATE TABLE units (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_id  uuid NOT NULL REFERENCES subjects (id) ON DELETE CASCADE,
    number      int  NOT NULL,
    title       text NOT NULL,
    order_index int  NOT NULL DEFAULT 0,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX units_subject_idx ON units (subject_id, order_index);

CREATE TABLE skill_tracks (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    stable_key          text UNIQUE,
    title               text NOT NULL,
    category            text NOT NULL CHECK (category IN ('PROGRAMMING', 'AI_ML', 'DATA_ANALYTICS', 'EXCEL', 'FINANCE',
                                                          'BUSINESS', 'COMMUNICATION', 'ENTREPRENEURSHIP',
                                                          'TECHNOLOGY', 'CREATIVE', 'OTHER')),
    description         text,
    level               text,
    curated             boolean NOT NULL DEFAULT false,
    has_curated_content boolean NOT NULL DEFAULT false,
    owner_user_id       uuid REFERENCES users (id) ON DELETE CASCADE,
    verification_status text NOT NULL DEFAULT 'STUDENT_UPLOADED'
        CHECK (verification_status IN ('OFFICIAL_VERIFIED', 'STUDENT_UPLOADED', 'AI_EXTRACTED_PENDING', 'OUTDATED')),
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX skill_tracks_owner_idx ON skill_tracks (owner_user_id);

CREATE TABLE learning_goals (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                  uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    domain                   text NOT NULL DEFAULT 'SKILL' CHECK (domain IN ('SKILL')),
    title                    text NOT NULL,
    motivation               text,
    desired_outcome          text,
    current_level            text NOT NULL DEFAULT 'BEGINNER' CHECK (current_level IN ('NONE', 'BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    weekly_minutes           int  NOT NULL DEFAULT 120 CHECK (weekly_minutes BETWEEN 15 AND 3000),
    target_date              date,
    skill_track_id           uuid REFERENCES skill_tracks (id) ON DELETE SET NULL,
    status                   text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PAUSED', 'COMPLETED', 'ARCHIVED')),
    projected_completion_date date,
    projection_reason        text,
    created_at               timestamptz NOT NULL DEFAULT now(),
    updated_at               timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX learning_goals_user_idx ON learning_goals (user_id, status);
CREATE INDEX learning_goals_track_idx ON learning_goals (skill_track_id);

CREATE TABLE concepts (
    id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    domain            text NOT NULL CHECK (domain IN ('ACADEMIC', 'SKILL')),
    unit_id           uuid REFERENCES units (id) ON DELETE CASCADE,
    skill_track_id    uuid REFERENCES skill_tracks (id) ON DELETE CASCADE,
    goal_id           uuid REFERENCES learning_goals (id) ON DELETE CASCADE,
    owner_user_id     uuid REFERENCES users (id) ON DELETE CASCADE,
    title             text NOT NULL,
    summary           text,
    kind              text NOT NULL DEFAULT 'CONCEPTUAL' CHECK (kind IN ('PROCEDURAL', 'CONCEPTUAL', 'THEORY')),
    estimated_minutes int  NOT NULL DEFAULT 30 CHECK (estimated_minutes BETWEEN 1 AND 600),
    difficulty        int  NOT NULL DEFAULT 2 CHECK (difficulty BETWEEN 1 AND 5),
    order_index       int  NOT NULL DEFAULT 0,
    stable_key        text UNIQUE,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now(),
    -- An academic concept belongs to a unit; a skill concept belongs to a track or a custom goal.
    CONSTRAINT concept_parent_matches_domain CHECK (
        (domain = 'ACADEMIC' AND unit_id IS NOT NULL AND skill_track_id IS NULL AND goal_id IS NULL)
     OR (domain = 'SKILL' AND unit_id IS NULL AND (skill_track_id IS NOT NULL OR goal_id IS NOT NULL))
    )
);
CREATE INDEX concepts_unit_idx ON concepts (unit_id, order_index);
CREATE INDEX concepts_track_idx ON concepts (skill_track_id, order_index);
CREATE INDEX concepts_goal_idx ON concepts (goal_id, order_index);
CREATE INDEX concepts_owner_idx ON concepts (owner_user_id);

CREATE TABLE concept_prerequisites (
    concept_id              uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    prerequisite_concept_id uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    strength                text NOT NULL DEFAULT 'REQUIRED' CHECK (strength IN ('REQUIRED', 'HELPFUL')),
    source                  text NOT NULL DEFAULT 'CURATED' CHECK (source IN ('CURATED', 'AI_SUGGESTED', 'STUDENT_ADDED')),
    confirmed               boolean NOT NULL DEFAULT true,
    added_by_user_id        uuid REFERENCES users (id) ON DELETE CASCADE,
    created_at              timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (concept_id, prerequisite_concept_id),
    CONSTRAINT prerequisite_not_self CHECK (concept_id <> prerequisite_concept_id)
);
CREATE INDEX concept_prereq_reverse_idx ON concept_prerequisites (prerequisite_concept_id);
CREATE INDEX concept_prereq_user_idx ON concept_prerequisites (added_by_user_id);

CREATE TABLE concept_connections (
    id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    academic_concept_id      uuid REFERENCES concepts (id) ON DELETE CASCADE,
    academic_subject_category text,
    skill_concept_id         uuid REFERENCES concepts (id) ON DELETE CASCADE,
    skill_track_id           uuid REFERENCES skill_tracks (id) ON DELETE CASCADE,
    relation                 text NOT NULL CHECK (relation IN ('APPLIES', 'RELATED', 'BUILDS_ON')),
    rationale                text NOT NULL,
    source                   text NOT NULL DEFAULT 'CURATED' CHECK (source IN ('CURATED', 'AI_SUGGESTED', 'STUDENT_ADDED')),
    user_id                  uuid REFERENCES users (id) ON DELETE CASCADE,
    stable_key               text UNIQUE,
    created_at               timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT connection_has_academic_side CHECK (academic_concept_id IS NOT NULL OR academic_subject_category IS NOT NULL),
    CONSTRAINT connection_has_skill_side CHECK (skill_concept_id IS NOT NULL OR skill_track_id IS NOT NULL)
);
CREATE INDEX concept_connections_academic_idx ON concept_connections (academic_concept_id);
CREATE INDEX concept_connections_skill_idx ON concept_connections (skill_concept_id);
CREATE INDEX concept_connections_track_idx ON concept_connections (skill_track_id);
CREATE INDEX concept_connections_user_idx ON concept_connections (user_id);

CREATE TABLE concept_mastery (
    user_id                 uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    concept_id              uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    domain                  text NOT NULL CHECK (domain IN ('ACADEMIC', 'SKILL')),
    state                   text NOT NULL DEFAULT 'NOT_STARTED'
        CHECK (state IN ('NOT_STARTED', 'UPCOMING', 'CURRENTLY_LEARNING', 'NEEDS_PRACTICE', 'NEEDS_REVISION',
                         'DEMONSTRATED_UNDERSTANDING', 'MASTERED')),
    mastery_score           numeric(4, 3) NOT NULL DEFAULT 0 CHECK (mastery_score BETWEEN 0 AND 1),
    graded_attempts         int NOT NULL DEFAULT 0,
    distinct_question_types int NOT NULL DEFAULT 0,
    question_types_seen     text[] NOT NULL DEFAULT '{}',
    application_successes   int NOT NULL DEFAULT 0,
    sessions_with_evidence  int NOT NULL DEFAULT 0,
    evidence_days           int NOT NULL DEFAULT 0,
    last_evidence_at        timestamptz,
    demonstrated_at         timestamptz,
    mastered_at             timestamptz,
    next_review_at          timestamptz,
    review_interval_days    int,
    consecutive_correct     int NOT NULL DEFAULT 0,
    consecutive_incorrect   int NOT NULL DEFAULT 0,
    last_error_category     text,
    pace_level              int NOT NULL DEFAULT 0 CHECK (pace_level BETWEEN -2 AND 2),
    student_pace_override   int CHECK (student_pace_override BETWEEN -2 AND 2),
    version                 int NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, concept_id)
);
CREATE INDEX concept_mastery_state_idx ON concept_mastery (user_id, domain, state);
CREATE INDEX concept_mastery_concept_idx ON concept_mastery (concept_id);
CREATE INDEX concept_mastery_review_idx ON concept_mastery (user_id, next_review_at);

CREATE TABLE mastery_events (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    concept_id   uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    event_type   text NOT NULL,
    attempt_id   uuid,               -- FK added when the attempts table exists (V6)
    outcome      numeric(4, 3),
    score_before numeric(4, 3),
    score_after  numeric(4, 3),
    state_before text,
    state_after  text,
    explanation  text NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX mastery_events_user_concept_idx ON mastery_events (user_id, concept_id, created_at);
CREATE INDEX mastery_events_concept_idx ON mastery_events (concept_id);
