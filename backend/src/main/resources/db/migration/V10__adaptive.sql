-- Phase 5: adaptive learning engine (M.13), gap diagnosis (M.14) and progress history (M.20).

ALTER TABLE concept_mastery
    ADD COLUMN new_question_successes int NOT NULL DEFAULT 0,
    ADD COLUMN retention_passed_at    timestamptz,
    ADD COLUMN application_misses     int NOT NULL DEFAULT 0,
    ADD COLUMN difficulty_preference  text CHECK (difficulty_preference IN ('EASIER', 'HARDER')),
    ADD COLUMN explanation_style      text CHECK (explanation_style IN ('VISUAL', 'STEP_BY_STEP', 'ANALOGY', 'CONCISE'));

ALTER TABLE mastery_events
    ADD CONSTRAINT mastery_events_attempt_fk FOREIGN KEY (attempt_id) REFERENCES attempts (id) ON DELETE SET NULL;
CREATE INDEX mastery_events_attempt_idx ON mastery_events (attempt_id);

CREATE TABLE adaptation_decisions (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    concept_id         uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    decision           text NOT NULL CHECK (decision IN ('STEP_UP', 'STEP_DOWN', 'ALTERNATIVE_EXPLANATION', 'DIAGNOSE_PREREQUISITE',
                                                         'SHORTEN_REVIEW', 'PACE_SLOWER', 'PACE_FASTER', 'PACE_SYSTEM')),
    reason_code        text NOT NULL,
    reason_text        text NOT NULL,
    applied            boolean NOT NULL DEFAULT true,
    student_overridden boolean NOT NULL DEFAULT false,
    created_at         timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX adaptation_decisions_user_concept_idx ON adaptation_decisions (user_id, concept_id, created_at);
CREATE INDEX adaptation_decisions_concept_idx ON adaptation_decisions (concept_id);

CREATE TABLE gap_diagnoses (
    id                         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                    uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    target_concept_id          uuid NOT NULL REFERENCES concepts (id) ON DELETE CASCADE,
    status                     text NOT NULL DEFAULT 'IN_PROGRESS' CHECK (status IN ('IN_PROGRESS', 'GAP_FOUND', 'NO_GAP', 'RESOLVED')),
    step                       int NOT NULL DEFAULT 1 CHECK (step BETWEEN 1 AND 7),
    trigger_source             text NOT NULL DEFAULT 'STUDENT' CHECK (trigger_source IN ('STUDENT', 'ADAPTIVE_RULE')),
    suspected_prerequisite_ids uuid[] NOT NULL DEFAULT '{}',
    confirmed_gap_concept_id   uuid REFERENCES concepts (id) ON DELETE SET NULL,
    diagnostic_session_id      uuid REFERENCES practice_sessions (id) ON DELETE SET NULL,
    remediation_session_id     uuid REFERENCES practice_sessions (id) ON DELETE SET NULL,
    reassessment_session_id    uuid REFERENCES practice_sessions (id) ON DELETE SET NULL,
    findings                   jsonb,
    created_at                 timestamptz NOT NULL DEFAULT now(),
    updated_at                 timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX gap_diagnoses_user_idx ON gap_diagnoses (user_id, status, created_at);
CREATE INDEX gap_diagnoses_target_idx ON gap_diagnoses (target_concept_id);
CREATE INDEX gap_diagnoses_gap_idx ON gap_diagnoses (confirmed_gap_concept_id);
CREATE INDEX gap_diagnoses_sessions_idx ON gap_diagnoses (diagnostic_session_id);
CREATE INDEX gap_diagnoses_remediation_idx ON gap_diagnoses (remediation_session_id);
CREATE INDEX gap_diagnoses_reassessment_idx ON gap_diagnoses (reassessment_session_id);

-- One readiness value per exam per day, written whenever readiness is computed (M.20 readiness history).
CREATE TABLE exam_readiness_history (
    user_id    uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    exam_id    uuid NOT NULL REFERENCES exams (id) ON DELETE CASCADE,
    day        date NOT NULL,
    readiness  int NOT NULL CHECK (readiness BETWEEN 0 AND 100),
    mastery    int NOT NULL CHECK (mastery BETWEEN 0 AND 100),
    PRIMARY KEY (user_id, exam_id, day)
);
CREATE INDEX exam_readiness_history_exam_idx ON exam_readiness_history (exam_id);
