-- =====================================================================
-- V4 academic data: academic profiles, documents and their extraction,
-- calendar events, exams (with portions), marks distribution, sharing.
-- Every row belongs to one student (user_id / owner_user_id); queries
-- always filter on it. Documents are ALWAYS private.
-- =====================================================================

CREATE TABLE academic_profiles (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id               uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    institution_id        uuid REFERENCES institutions (id) ON DELETE RESTRICT,
    university_id         uuid REFERENCES institutions (id) ON DELETE RESTRICT,
    programme_id          uuid NOT NULL REFERENCES programmes (id) ON DELETE RESTRICT,
    regulation_id         uuid REFERENCES curriculum_regulations (id) ON DELETE RESTRICT,
    regulation_confirmed  boolean NOT NULL DEFAULT false,
    current_year          int  NOT NULL CHECK (current_year BETWEEN 1 AND 8),
    current_semester      int  NOT NULL CHECK (current_semester BETWEEN 1 AND 16),
    academic_year         text NOT NULL CHECK (academic_year ~ '^[0-9]{4}-[0-9]{2}$'),
    exam_pattern_notes    text,
    active                boolean NOT NULL DEFAULT true,
    version               int  NOT NULL DEFAULT 0,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX academic_profiles_one_active ON academic_profiles (user_id) WHERE active;
CREATE INDEX academic_profiles_user_idx ON academic_profiles (user_id);
CREATE INDEX academic_profiles_programme_idx ON academic_profiles (programme_id);

CREATE TABLE academic_profile_curricula (
    academic_profile_id uuid NOT NULL REFERENCES academic_profiles (id) ON DELETE CASCADE,
    curriculum_id       uuid NOT NULL REFERENCES curricula (id) ON DELETE CASCADE,
    created_at          timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (academic_profile_id, curriculum_id)
);
CREATE INDEX apc_curriculum_idx ON academic_profile_curricula (curriculum_id);

CREATE TABLE documents (
    id                     uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_user_id          uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    academic_profile_id    uuid REFERENCES academic_profiles (id) ON DELETE SET NULL,
    doc_type               text NOT NULL CHECK (doc_type IN ('SYLLABUS', 'ACADEMIC_CALENDAR', 'MARKS_DISTRIBUTION',
                                                             'EXAM_GUIDELINES', 'PREVIOUS_YEAR_PAPER', 'NOTES', 'OTHER')),
    original_filename      text NOT NULL,
    storage_key            text NOT NULL,
    mime_type              text NOT NULL,
    size_bytes             bigint NOT NULL CHECK (size_bytes > 0),
    sha256                 text NOT NULL,
    source_description     text,
    institution_id         uuid REFERENCES institutions (id) ON DELETE SET NULL,
    university_id          uuid REFERENCES institutions (id) ON DELETE SET NULL,
    programme_id           uuid REFERENCES programmes (id) ON DELETE SET NULL,
    semester_no            int CHECK (semester_no BETWEEN 1 AND 16),
    regulation_id          uuid REFERENCES curriculum_regulations (id) ON DELETE SET NULL,
    academic_year          text,
    curriculum_id          uuid REFERENCES curricula (id) ON DELETE SET NULL,
    version                int  NOT NULL DEFAULT 1,
    verification_status    text NOT NULL DEFAULT 'STUDENT_UPLOADED'
        CHECK (verification_status IN ('OFFICIAL_VERIFIED', 'STUDENT_UPLOADED', 'AI_EXTRACTED_PENDING', 'OUTDATED')),
    visibility             text NOT NULL DEFAULT 'PRIVATE' CHECK (visibility IN ('PRIVATE')),
    supersedes_document_id uuid REFERENCES documents (id) ON DELETE SET NULL,
    page_count             int,
    text_extractable       boolean,
    created_at             timestamptz NOT NULL DEFAULT now(),
    updated_at             timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX documents_owner_idx ON documents (owner_user_id, created_at DESC);
CREATE INDEX documents_owner_sha_idx ON documents (owner_user_id, sha256);
CREATE INDEX documents_profile_idx ON documents (academic_profile_id);
CREATE INDEX documents_supersedes_idx ON documents (supersedes_document_id);
CREATE INDEX documents_curriculum_idx ON documents (curriculum_id);

ALTER TABLE curricula
    ADD CONSTRAINT curricula_source_document_fk FOREIGN KEY (source_document_id) REFERENCES documents (id) ON DELETE SET NULL;
CREATE INDEX curricula_source_document_idx ON curricula (source_document_id);

CREATE TABLE extraction_jobs (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id             uuid NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    user_id                 uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status                  text NOT NULL DEFAULT 'QUEUED'
        CHECK (status IN ('QUEUED', 'EXTRACTING_TEXT', 'AI_STRUCTURING', 'AWAITING_CONFIRMATION', 'CONFIRMED',
                          'FAILED', 'CANCELLED')),
    method                  text NOT NULL CHECK (method IN ('AI', 'MANUAL')),
    extracted_text_excerpt  text,
    extracted_json          jsonb,
    confidence_notes        jsonb,
    error_code              text,
    error_message           text,
    ai_model                text,
    version                 int NOT NULL DEFAULT 0,
    started_at              timestamptz,
    finished_at             timestamptz,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX extraction_jobs_document_idx ON extraction_jobs (document_id, created_at DESC);
CREATE INDEX extraction_jobs_user_idx ON extraction_jobs (user_id);
CREATE INDEX extraction_jobs_status_idx ON extraction_jobs (status) WHERE status IN ('QUEUED', 'EXTRACTING_TEXT', 'AI_STRUCTURING');

CREATE TABLE academic_events (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    academic_profile_id uuid REFERENCES academic_profiles (id) ON DELETE CASCADE,
    event_type          text NOT NULL CHECK (event_type IN ('INTERNAL_EXAM', 'SEMESTER_EXAM', 'ASSIGNMENT_DUE', 'PRACTICAL_DUE',
                                                             'HOLIDAY', 'TERM_START', 'TERM_END', 'OTHER')),
    title               text NOT NULL,
    start_date          date NOT NULL,
    end_date            date,
    subject_id          uuid REFERENCES subjects (id) ON DELETE SET NULL,
    source_document_id  uuid REFERENCES documents (id) ON DELETE SET NULL,
    exam_id             uuid,            -- set when the event mirrors an exam (FK below)
    verification_status text NOT NULL DEFAULT 'STUDENT_UPLOADED'
        CHECK (verification_status IN ('OFFICIAL_VERIFIED', 'STUDENT_UPLOADED', 'AI_EXTRACTED_PENDING', 'OUTDATED')),
    notes               text,
    is_sample           boolean NOT NULL DEFAULT false,
    version             int NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT academic_event_dates CHECK (end_date IS NULL OR end_date >= start_date)
);
CREATE INDEX academic_events_user_date_idx ON academic_events (user_id, start_date);
CREATE INDEX academic_events_subject_idx ON academic_events (subject_id);
CREATE INDEX academic_events_document_idx ON academic_events (source_document_id);
CREATE INDEX academic_events_profile_idx ON academic_events (academic_profile_id);

CREATE TABLE exams (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    academic_profile_id uuid REFERENCES academic_profiles (id) ON DELETE CASCADE,
    name                text NOT NULL,
    exam_kind           text NOT NULL CHECK (exam_kind IN ('INTERNAL', 'SEMESTER_END', 'PRACTICAL', 'OTHER')),
    subject_id          uuid NOT NULL REFERENCES subjects (id) ON DELETE CASCADE,
    exam_date           date NOT NULL,
    start_time          time,
    duration_minutes    int CHECK (duration_minutes BETWEEN 5 AND 600),
    total_marks         int CHECK (total_marks BETWEEN 1 AND 1000),
    pattern             jsonb,
    source_document_id  uuid REFERENCES documents (id) ON DELETE SET NULL,
    verification_status text NOT NULL DEFAULT 'STUDENT_UPLOADED'
        CHECK (verification_status IN ('OFFICIAL_VERIFIED', 'STUDENT_UPLOADED', 'AI_EXTRACTED_PENDING', 'OUTDATED')),
    status              text NOT NULL DEFAULT 'UPCOMING' CHECK (status IN ('UPCOMING', 'DONE', 'CANCELLED')),
    is_sample           boolean NOT NULL DEFAULT false,
    version             int NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX exams_user_date_idx ON exams (user_id, exam_date);
CREATE INDEX exams_subject_idx ON exams (subject_id);
CREATE INDEX exams_document_idx ON exams (source_document_id);
CREATE INDEX exams_profile_idx ON exams (academic_profile_id);

ALTER TABLE academic_events
    ADD CONSTRAINT academic_events_exam_fk FOREIGN KEY (exam_id) REFERENCES exams (id) ON DELETE CASCADE;
CREATE INDEX academic_events_exam_idx ON academic_events (exam_id);

CREATE TABLE exam_portions (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    exam_id    uuid NOT NULL REFERENCES exams (id) ON DELETE CASCADE,
    unit_id    uuid REFERENCES units (id) ON DELETE CASCADE,
    concept_id uuid REFERENCES concepts (id) ON DELETE CASCADE,
    CONSTRAINT exam_portion_target CHECK (unit_id IS NOT NULL OR concept_id IS NOT NULL)
);
CREATE INDEX exam_portions_exam_idx ON exam_portions (exam_id);
CREATE INDEX exam_portions_unit_idx ON exam_portions (unit_id);
CREATE INDEX exam_portions_concept_idx ON exam_portions (concept_id);

CREATE TABLE marks_components (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    subject_id          uuid NOT NULL REFERENCES subjects (id) ON DELETE CASCADE,
    component           text NOT NULL CHECK (component IN ('INTERNAL_1', 'INTERNAL_2', 'ASSIGNMENT', 'PRACTICAL',
                                                           'SEMESTER_END', 'OTHER')),
    label               text,
    max_marks           int NOT NULL CHECK (max_marks BETWEEN 1 AND 1000),
    weight_percent      numeric(5, 2) CHECK (weight_percent BETWEEN 0 AND 100),
    source_document_id  uuid REFERENCES documents (id) ON DELETE SET NULL,
    verification_status text NOT NULL DEFAULT 'STUDENT_UPLOADED'
        CHECK (verification_status IN ('OFFICIAL_VERIFIED', 'STUDENT_UPLOADED', 'AI_EXTRACTED_PENDING', 'OUTDATED')),
    is_sample           boolean NOT NULL DEFAULT false,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX marks_components_user_subject_idx ON marks_components (user_id, subject_id);
CREATE INDEX marks_components_subject_idx ON marks_components (subject_id);
CREATE INDEX marks_components_document_idx ON marks_components (source_document_id);

CREATE TABLE curriculum_share_requests (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    curriculum_id uuid NOT NULL REFERENCES curricula (id) ON DELETE CASCADE,
    requested_by  uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status        text NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED_SHARED', 'VERIFIED_OFFICIAL', 'REJECTED')),
    reviewer_id   uuid REFERENCES users (id) ON DELETE SET NULL,
    review_notes  text,
    reviewed_at   timestamptz,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX share_requests_curriculum_idx ON curriculum_share_requests (curriculum_id);
CREATE INDEX share_requests_status_idx ON curriculum_share_requests (status, created_at);
CREATE INDEX share_requests_requested_by_idx ON curriculum_share_requests (requested_by);
CREATE INDEX share_requests_reviewer_idx ON curriculum_share_requests (reviewer_id);
-- One open request per curriculum.
CREATE UNIQUE INDEX share_requests_one_pending ON curriculum_share_requests (curriculum_id) WHERE status = 'PENDING';

-- A student who confirms a shared curriculum is counted once.
CREATE TABLE curriculum_confirmations (
    curriculum_id uuid NOT NULL REFERENCES curricula (id) ON DELETE CASCADE,
    user_id       uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (curriculum_id, user_id)
);
CREATE INDEX curriculum_confirmations_user_idx ON curriculum_confirmations (user_id);
