-- =====================================================================
-- V6 small additions for skill roadmaps and projects.
-- Project milestones get an estimate so the weekly roadmap can schedule them.
-- =====================================================================

ALTER TABLE project_milestones
    ADD COLUMN estimated_minutes int NOT NULL DEFAULT 120 CHECK (estimated_minutes BETWEEN 10 AND 600);

CREATE INDEX project_milestones_status_idx ON project_milestones (project_id, status);
