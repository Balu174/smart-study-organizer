-- AI connection suggestions belong to one student and one of their subjects.
ALTER TABLE concept_connections ADD COLUMN academic_subject_id uuid REFERENCES subjects (id) ON DELETE CASCADE;
CREATE UNIQUE INDEX concept_connections_ai_unique
    ON concept_connections (user_id, academic_subject_id, skill_track_id) WHERE source = 'AI_SUGGESTED';
