package com.smartstudy.motivation;

import java.util.UUID;

/**
 * Something a student did that may count as real learning (M.18). Published by the services that own the
 * action; {@link MotivationListener} turns it into streak credit, XP and badges. Opening the app or a lesson
 * never publishes one.
 *
 * @param kind   SESSION_COMPLETED, PLAN_ITEM_DONE, MILESTONE_COMPLETED, GOAL_COMPLETED or GAP_RESOLVED
 * @param detail session type for SESSION_COMPLETED, otherwise null
 */
public record LearningActionEvent(UUID userId, String kind, String domain, UUID sourceId, UUID conceptId, String detail) {}
