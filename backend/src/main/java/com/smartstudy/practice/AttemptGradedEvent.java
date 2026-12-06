package com.smartstudy.practice;

import java.util.List;
import java.util.UUID;

/** Published (synchronously) when an answer has been graded. The mastery engine (Phase 5) listens to this. */
public record AttemptGradedEvent(UUID userId, UUID attemptId, UUID sessionId, String sessionType, UUID questionId, List<UUID> conceptIds,
                                 boolean correct, double score, double maxScore, String errorCategory, int hintsUsed, boolean solutionViewed,
                                 boolean aiEstimate) {}
