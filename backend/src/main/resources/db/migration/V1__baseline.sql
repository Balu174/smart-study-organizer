-- =====================================================================
-- V1 baseline: identity, preferences, sessions, catalogue, system tables.
-- Never edit this file after it has been applied: add a new V<n>__ file.
-- =====================================================================

-- ---------- Identity ----------
CREATE TABLE users (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email                 text NOT NULL,
    password_hash         text NOT NULL,
    display_name          text NOT NULL,
    role                  text NOT NULL DEFAULT 'STUDENT' CHECK (role IN ('STUDENT', 'ADMIN')),
    timezone              text NOT NULL DEFAULT 'Asia/Kolkata',
    age_confirmed_18_plus boolean NOT NULL,
    consent_version       text NOT NULL,
    consent_at            timestamptz NOT NULL,
    status                text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'LOCKED', 'DELETED')),
    must_change_password  boolean NOT NULL DEFAULT false,
    onboarding_completed  boolean NOT NULL DEFAULT false,
    primary_intent        text CHECK (primary_intent IN ('COLLEGE', 'SKILLS', 'BOTH')),
    last_login_at         timestamptz,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_email_lowercase CHECK (email = lower(email))
);
CREATE UNIQUE INDEX users_email_uq ON users (email);

CREATE TABLE user_preferences (
    user_id                     uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    daily_study_minutes         int  NOT NULL DEFAULT 30 CHECK (daily_study_minutes BETWEEN 5 AND 600),
    weekday_minutes             jsonb,
    rest_days                   text[] NOT NULL DEFAULT '{}',
    preferred_explanation_style text NOT NULL DEFAULT 'BALANCED' CHECK (preferred_explanation_style IN ('SIMPLE', 'BALANCED', 'DETAILED')),
    prefers_visuals             boolean NOT NULL DEFAULT true,
    preferred_language          text NOT NULL DEFAULT 'en',
    interests                   text[] NOT NULL DEFAULT '{}',
    reduced_motion              boolean NOT NULL DEFAULT false,
    theme                       text NOT NULL DEFAULT 'SYSTEM' CHECK (theme IN ('LIGHT', 'DARK', 'SYSTEM')),
    serif_lessons               boolean NOT NULL DEFAULT false,
    text_scale                  text NOT NULL DEFAULT 'MD' CHECK (text_scale IN ('SM', 'MD', 'LG')),
    section_balance             int  NOT NULL DEFAULT 60 CHECK (section_balance BETWEEN 0 AND 100),
    skills_paused               boolean NOT NULL DEFAULT false,
    reminders_enabled           boolean NOT NULL DEFAULT true,
    quiet_hours                 jsonb,
    created_at                  timestamptz NOT NULL DEFAULT now(),
    updated_at                  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT rest_days_max_two CHECK (cardinality(rest_days) <= 2)
);

CREATE TABLE login_attempts (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email        text NOT NULL,
    ip           text NOT NULL,
    success      boolean NOT NULL,
    attempted_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX login_attempts_lookup_idx ON login_attempts (email, ip, attempted_at);

-- ---------- Spring Session JDBC (sessions survive backend restarts) ----------
CREATE TABLE spring_session (
    primary_id            char(36) NOT NULL,
    session_id            char(36) NOT NULL,
    creation_time         bigint   NOT NULL,
    last_access_time      bigint   NOT NULL,
    max_inactive_interval int      NOT NULL,
    expiry_time           bigint   NOT NULL,
    principal_name        varchar(100),
    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
);
CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes (
    session_primary_id char(36)     NOT NULL,
    attribute_name     varchar(200) NOT NULL,
    attribute_bytes    bytea        NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);

-- ---------- Shared academic catalogue (reference data) ----------
CREATE TABLE institutions (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name                 text NOT NULL,
    type                 text NOT NULL CHECK (type IN ('UNIVERSITY', 'AFFILIATED_COLLEGE', 'AUTONOMOUS_COLLEGE', 'BOARD')),
    city                 text,
    state                text,
    parent_university_id uuid REFERENCES institutions (id) ON DELETE SET NULL,
    verified             boolean NOT NULL DEFAULT false,
    added_by_user_id     uuid REFERENCES users (id) ON DELETE SET NULL,
    is_sample            boolean NOT NULL DEFAULT false,
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX institutions_parent_idx ON institutions (parent_university_id);
CREATE INDEX institutions_added_by_idx ON institutions (added_by_user_id);
CREATE INDEX institutions_name_idx ON institutions (lower(name));

CREATE TABLE programmes (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    institution_id     uuid NOT NULL REFERENCES institutions (id) ON DELETE RESTRICT,
    name               text NOT NULL,
    level              text NOT NULL CHECK (level IN ('UG', 'PG', 'DIPLOMA')),
    duration_semesters int  NOT NULL CHECK (duration_semesters BETWEEN 1 AND 16),
    verified           boolean NOT NULL DEFAULT false,
    added_by_user_id   uuid REFERENCES users (id) ON DELETE SET NULL,
    is_sample          boolean NOT NULL DEFAULT false,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX programmes_institution_idx ON programmes (institution_id);
CREATE INDEX programmes_added_by_idx ON programmes (added_by_user_id);

CREATE TABLE curriculum_regulations (
    id                            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    programme_id                  uuid NOT NULL REFERENCES programmes (id) ON DELETE RESTRICT,
    code                          text NOT NULL,
    effective_from_academic_year  text,
    description                   text,
    verified                      boolean NOT NULL DEFAULT false,
    added_by_user_id              uuid REFERENCES users (id) ON DELETE SET NULL,
    is_sample                     boolean NOT NULL DEFAULT false,
    created_at                    timestamptz NOT NULL DEFAULT now(),
    updated_at                    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX regulations_programme_idx ON curriculum_regulations (programme_id);
CREATE INDEX regulations_added_by_idx ON curriculum_regulations (added_by_user_id);

-- ---------- System / analytics / admin ----------
CREATE TABLE audit_log (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_user_id uuid,                       -- not a FK: the entry must survive account deletion
    action        text NOT NULL,
    target_type   text,
    target_id     uuid,
    details       jsonb,                      -- never contains personal content
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_log_created_idx ON audit_log (created_at);

CREATE TABLE learning_outcome_events (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    event_type text NOT NULL CHECK (event_type IN ('CONCEPT_STATE_CHANGE', 'RETENTION_CHECK_RESULT', 'GAP_REMEDIATED',
                                                   'EXAM_READINESS_SNAPSHOT', 'RESOURCE_HELPFUL', 'SECTION_ACTIVE')),
    payload    jsonb NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX outcome_events_user_idx ON learning_outcome_events (user_id, created_at);
CREATE INDEX outcome_events_type_idx ON learning_outcome_events (event_type, created_at);

CREATE TABLE content_reports (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    target_type text NOT NULL CHECK (target_type IN ('LESSON', 'QUESTION', 'AI_MESSAGE', 'RESOURCE',
                                                     'CURRICULUM', 'EXAM', 'ACADEMIC_EVENT')),
    target_id   uuid NOT NULL,
    reason      text NOT NULL,
    details     text,
    status      text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED')),
    resolved_by uuid REFERENCES users (id) ON DELETE SET NULL,
    resolved_at timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX content_reports_user_idx ON content_reports (user_id);
CREATE INDEX content_reports_status_idx ON content_reports (status, created_at);
CREATE INDEX content_reports_resolved_by_idx ON content_reports (resolved_by);
