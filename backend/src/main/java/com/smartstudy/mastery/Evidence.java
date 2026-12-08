package com.smartstudy.mastery;

import java.time.Instant;

/**
 * One graded answer, as the engine sees it.
 *
 * @param outcome      0..1 value from {@link Outcomes}
 * @param newQuestion  the student had never attempted this question before
 * @param newDay       the first evidence on this concept on this (local) day
 */
public record Evidence(double outcome, boolean correct, String questionType, boolean application, boolean newQuestion,
                       boolean retentionCheck, String errorCategory, boolean newDay, Instant at) {}
