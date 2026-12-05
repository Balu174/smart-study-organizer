-- =====================================================================
-- V3: companion settings. Created in Phase 1 because onboarding lets a
-- student name their companion. Conversations/messages come in Phase 3.
-- =====================================================================
CREATE TABLE companion_settings (
    user_id             uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    assistant_name      text NOT NULL DEFAULT 'Nova' CHECK (char_length(assistant_name) BETWEEN 1 AND 30),
    avatar_preset       text NOT NULL DEFAULT 'nova' CHECK (avatar_preset IN ('nova', 'orbit', 'leaf', 'spark',
                                                                              'wave', 'prism', 'compass', 'owl')),
    color_theme         text NOT NULL DEFAULT 'blue' CHECK (color_theme IN ('blue', 'indigo', 'teal', 'sage',
                                                                            'amber', 'rose')),
    personality         text NOT NULL DEFAULT 'FRIENDLY_COMPANION'
        CHECK (personality IN ('FRIENDLY_COMPANION', 'PROFESSIONAL_TUTOR', 'MOTIVATIONAL_COACH',
                               'STRICT_SUPPORTIVE_MENTOR', 'BEGINNER_FRIENDLY_TEACHER', 'CURIOUS_EXPLORER')),
    communication_style jsonb NOT NULL DEFAULT '{"length":"BALANCED","tone":"NEUTRAL","emoji":false}'::jsonb,
    position            text NOT NULL DEFAULT 'BOTTOM_RIGHT' CHECK (position IN ('BOTTOM_RIGHT', 'BOTTOM_LEFT', 'SIDE_PANEL')),
    visible             boolean NOT NULL DEFAULT true,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
