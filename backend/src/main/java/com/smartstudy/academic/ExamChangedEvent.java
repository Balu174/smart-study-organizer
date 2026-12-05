package com.smartstudy.academic;

import java.util.UUID;

/** Published when an exam's date or portions change, so its study plan can be replanned (consumed by the planner). */
public record ExamChangedEvent(UUID userId, UUID examId, boolean dateChanged, boolean portionsChanged) {}
