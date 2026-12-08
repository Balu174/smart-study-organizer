package com.smartstudy.mastery;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** One concept_mastery row, mutable while the engine applies a piece of evidence to it. */
public final class MasteryRow {
    public UUID userId;
    public UUID conceptId;
    public String domain;
    public MasteryState state = MasteryState.NOT_STARTED;
    public double score;
    public int graded;
    public Set<String> typesSeen = new LinkedHashSet<>();
    public int applicationSuccesses;
    public int applicationMisses;
    public int newQuestionSuccesses;
    public int evidenceDays;
    public Instant lastEvidenceAt;
    public Instant demonstratedAt;
    public Instant masteredAt;
    public Instant nextReviewAt;
    public Instant retentionPassedAt;
    public Integer reviewIntervalDays;
    public int consecutiveCorrect;
    public int consecutiveIncorrect;
    public String lastErrorCategory;
    public int paceLevel;
    public Integer paceOverride;
    public String difficultyPreference;
    public String explanationStyle;
    public int version;
    public boolean exists;

    public static MasteryRow fresh(UUID userId, UUID conceptId, String domain) {
        MasteryRow m = new MasteryRow();
        m.userId = userId;
        m.conceptId = conceptId;
        m.domain = domain;
        return m;
    }

    /** The pace the planner uses: the student's override wins over the system's level. */
    public int effectivePace() {
        return paceOverride != null ? paceOverride : paceLevel;
    }

    public int distinctTypes() {
        return typesSeen.size();
    }
}
