-- =====================================================================
-- V7: companion conversations, messages, AI usage log and daily budget.
-- =====================================================================
CREATE TABLE conversations (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    domain       text NOT NULL DEFAULT 'GENERAL' CHECK (domain IN ('ACADEMIC', 'SKILL', 'GENERAL')),
    context_type text NOT NULL DEFAULT 'GENERAL'
        CHECK (context_type IN ('GENERAL', 'CONCEPT', 'QUESTION', 'EXAM', 'GOAL', 'DOCUMENT')),
    context_id   uuid,
    title        text NOT NULL DEFAULT 'New chat' CHECK (char_length(title) <= 120),
    archived     boolean NOT NULL DEFAULT false,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX conversations_user_idx ON conversations (user_id, archived, updated_at DESC);

CREATE TABLE messages (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id uuid NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    role            text NOT NULL CHECK (role IN ('USER', 'ASSISTANT', 'SYSTEM_NOTE')),
    content         text NOT NULL,
    actions         jsonb,
    input_tokens    int,
    output_tokens   int,
    model           text,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX messages_conversation_idx ON messages (conversation_id, created_at);

CREATE TABLE ai_usage_log (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            uuid REFERENCES users (id) ON DELETE SET NULL,
    feature            text NOT NULL CHECK (feature IN ('TUTOR_CHAT', 'LESSON_GEN', 'QUESTION_GEN', 'EXTRACTION',
                                                        'WRITTEN_FEEDBACK', 'ROADMAP_GEN', 'MAPPING', 'HINT')),
    provider           text NOT NULL,
    model              text,
    input_tokens       int NOT NULL DEFAULT 0,
    output_tokens      int NOT NULL DEFAULT 0,
    estimated_cost_usd numeric(12, 6) NOT NULL DEFAULT 0,
    latency_ms         int NOT NULL DEFAULT 0,
    success            boolean NOT NULL,
    error_code         text,
    created_at         timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ai_usage_log_day_idx ON ai_usage_log (created_at, feature);

-- user_id NULL cannot be part of a primary key, so the global row uses the all-zero UUID as a sentinel.
CREATE TABLE ai_daily_usage (
    user_id     uuid NOT NULL,
    usage_date  date NOT NULL,
    tokens_used bigint NOT NULL DEFAULT 0,
    requests    int NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, usage_date)
);
