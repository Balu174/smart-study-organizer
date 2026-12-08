-- Phase 6: resources (M.17), streaks / XP / badges / missions (M.18), dashboard item actions (M.19).

-- ---------- Resources ----------
CREATE TABLE resources (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_user_id       uuid REFERENCES users (id) ON DELETE CASCADE,          -- null = curated catalogue entry
    resource_type       text NOT NULL CHECK (resource_type IN ('PDF', 'TEXTBOOK', 'BOOK_CHAPTER', 'NOTES', 'VIDEO', 'WEBSITE',
                            'ONLINE_COURSE', 'PREVIOUS_YEAR_PAPER', 'STUDY_GUIDE', 'EXERCISE', 'INTERACTIVE', 'OTHER')),
    title               text NOT NULL,
    url                 text,
    document_id         uuid REFERENCES documents (id) ON DELETE SET NULL,
    provider_name       text,
    description         text,
    language            text NOT NULL DEFAULT 'en',
    level               text CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    teaching_style      text[] NOT NULL DEFAULT '{}',
    curated             boolean NOT NULL DEFAULT false,
    review_status       text NOT NULL DEFAULT 'UNREVIEWED' CHECK (review_status IN ('UNREVIEWED', 'REVIEWED', 'NEEDS_REVIEW', 'RETIRED')),
    reviewer_notes      text,
    verified_by_author_note text,
    stable_key          text UNIQUE,
    is_sample           boolean NOT NULL DEFAULT false,
    version             int NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT resource_curated_has_no_owner CHECK ((curated AND owner_user_id IS NULL) OR (NOT curated AND owner_user_id IS NOT NULL)),
    CONSTRAINT resource_has_location CHECK (url IS NOT NULL OR document_id IS NOT NULL OR NOT curated)
);
CREATE INDEX resources_owner_idx ON resources (owner_user_id);
CREATE INDEX resources_document_idx ON resources (document_id);

CREATE TABLE resource_links (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    resource_id  uuid NOT NULL REFERENCES resources (id) ON DELETE CASCADE,
    target_type  text NOT NULL CHECK (target_type IN ('SUBJECT', 'UNIT', 'CONCEPT', 'GOAL', 'SKILL_TRACK')),
    target_id    uuid NOT NULL,
    domain       text NOT NULL CHECK (domain IN ('ACADEMIC', 'SKILL')),
    created_at   timestamptz NOT NULL DEFAULT now(),
    UNIQUE (resource_id, target_type, target_id)
);
CREATE INDEX resource_links_target_idx ON resource_links (target_type, target_id);

CREATE TABLE resource_feedback (
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    resource_id uuid NOT NULL REFERENCES resources (id) ON DELETE CASCADE,
    helpful     boolean NOT NULL,
    clarity     int CHECK (clarity BETWEEN 1 AND 5),
    comment     text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, resource_id)
);
CREATE INDEX resource_feedback_resource_idx ON resource_feedback (resource_id);

-- ---------- Motivation ----------
CREATE TABLE xp_ledger (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    amount      int  NOT NULL CHECK (amount > 0),
    reason_code text NOT NULL,
    source_type text NOT NULL,
    source_id   uuid NOT NULL,
    domain      text CHECK (domain IN ('ACADEMIC', 'SKILL')),
    question_id uuid,
    practice    boolean NOT NULL DEFAULT false,      -- counts towards the daily cap
    created_at  timestamptz NOT NULL DEFAULT now(),
    UNIQUE (user_id, reason_code, source_type, source_id)
);
CREATE INDEX xp_ledger_user_time_idx ON xp_ledger (user_id, created_at);

CREATE TABLE daily_activity (
    user_id           uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    activity_date     date NOT NULL,
    meaningful_actions int NOT NULL DEFAULT 0,
    practice_attempts int NOT NULL DEFAULT 0,
    minutes_estimate  int NOT NULL DEFAULT 0,
    items_done        int NOT NULL DEFAULT 0,
    domains           text[] NOT NULL DEFAULT '{}',
    qualified         boolean NOT NULL DEFAULT false,
    PRIMARY KEY (user_id, activity_date)
);

CREATE TABLE streaks (
    user_id             uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    current_length      int  NOT NULL DEFAULT 0,
    longest_length      int  NOT NULL DEFAULT 0,
    last_qualified_date date,
    last_processed_date date NOT NULL,
    freezes_available   int  NOT NULL DEFAULT 0 CHECK (freezes_available BETWEEN 0 AND 2),
    qualified_since_freeze int NOT NULL DEFAULT 0,
    last_repair_at      timestamptz,
    broken_length       int  NOT NULL DEFAULT 0,
    repair_until        date,
    reminder_shown_on   date,
    updated_at          timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE badges (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code        text NOT NULL UNIQUE,
    title       text NOT NULL,
    description text NOT NULL,
    icon        text NOT NULL,
    criteria    jsonb NOT NULL
);
CREATE TABLE user_badges (
    user_id    uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    badge_id   uuid NOT NULL REFERENCES badges (id) ON DELETE CASCADE,
    earned_at  timestamptz NOT NULL DEFAULT now(),
    source_ref text,
    PRIMARY KEY (user_id, badge_id)
);
CREATE INDEX user_badges_badge_idx ON user_badges (badge_id);

CREATE TABLE missions (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    mission_date date NOT NULL,
    lane         text NOT NULL CHECK (lane IN ('MUST', 'SHOULD', 'EXPLORE')),
    mission_type text NOT NULL,
    title        text NOT NULL,
    target       int  NOT NULL CHECK (target > 0),
    progress     int  NOT NULL DEFAULT 0,
    status       text NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'DONE')),
    xp_reward    int  NOT NULL DEFAULT 0,
    source_ref   text,
    UNIQUE (user_id, mission_date, mission_type)
);

CREATE TABLE weekly_goals (
    user_id        uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    week_start     date NOT NULL,
    target_minutes int  NOT NULL DEFAULT 0 CHECK (target_minutes BETWEEN 0 AND 6000),
    target_items   int  NOT NULL DEFAULT 0 CHECK (target_items BETWEEN 0 AND 500),
    PRIMARY KEY (user_id, week_start)
);

-- ---------- Dashboard item actions (pin / snooze / skip) ----------
CREATE TABLE dashboard_item_actions (
    user_id     uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    item_ref    text NOT NULL,
    action      text NOT NULL CHECK (action IN ('PIN', 'SNOOZE', 'SKIP')),
    until_date  date,
    created_at  timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, item_ref)
);

-- ---------- Badges (criteria are evaluated by BadgeService on learning events) ----------
INSERT INTO badges (code, title, description, icon, criteria) VALUES
 ('FIRST_STEP', 'First Step', 'Your first graded answer — evidence of learning.', 'footprints', '{"metric":"GRADED_ATTEMPTS","atLeast":1}'),
 ('GAP_CLOSER', 'Gap Closer', 'Found a hidden gap and closed it.', 'puzzle', '{"metric":"GAPS_RESOLVED","atLeast":1}'),
 ('COMEBACK', 'Comeback', 'Restored a streak with a comeback mission.', 'rotate-ccw', '{"metric":"STREAK_REPAIRED","atLeast":1}'),
 ('DEEP_DIVER', 'Deep Diver', 'Showed understanding of 5 concepts.', 'layers', '{"metric":"CONCEPTS_DEMONSTRATED","atLeast":5}'),
 ('EXAM_READY_PLANNER', 'Exam Ready Planner', 'Followed at least 80% of an exam plan (10+ sessions planned).', 'calendar-check', '{"metric":"PLAN_FOLLOWED_PERCENT","atLeast":80}'),
 ('BUILDER', 'Builder', 'Completed your first project milestone.', 'hammer', '{"metric":"MILESTONES_COMPLETED","atLeast":1}'),
 ('CURIOUS_MIND', 'Curious Mind', 'Completed 5 exploration items.', 'compass', '{"metric":"EXPLORE_DONE","atLeast":5}'),
 ('STEADY_LEARNER', 'Steady Learner', 'A 14-day learning streak.', 'flame', '{"metric":"LONGEST_STREAK","atLeast":14}'),
 ('BOTH_WORLDS', 'Both Worlds', 'Learned in College and in Skills in the same week.', 'globe', '{"metric":"BOTH_SECTIONS_WEEK","atLeast":1}'),
 ('RETENTION_PRO', 'Retention Pro', 'Passed 5 retention checks.', 'brain', '{"metric":"RETENTION_PASSED","atLeast":5}'),
 ('WRITTEN_WARRIOR', 'Written Warrior', 'Submitted 10 written answers.', 'pen-line', '{"metric":"WRITTEN_ANSWERS","atLeast":10}'),
 ('DEBUGGER', 'Debugger', 'Fixed a coding solution that failed before.', 'bug', '{"metric":"CODE_FIXED","atLeast":1}');
